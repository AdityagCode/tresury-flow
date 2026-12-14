import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Link, useParams } from 'react-router-dom';
import { paymentsApi } from '../../api/endpoints';
import type { PaymentStatus } from '../../api/types';
import { useCurrentUser } from '../../auth/AuthContext';
import { RiskCheckList } from '../../components/RiskCheckList';
import { LoadingBlock, Spinner } from '../../components/Spinner';
import { StatusBadge } from '../../components/StatusBadge';
import { StatusTimeline } from '../../components/StatusTimeline';
import { Card, ErrorBanner } from '../../components/ui';
import { errorMessage } from '../../utils/errors';
import { formatDateTime, formatMoney } from '../../utils/format';
import { PaymentActions } from './PaymentActions';

const WITH_THE_BANK: PaymentStatus[] = ['APPROVED', 'PROCESSING'];
const BANK_POLL_MS = 2_000;

export function PaymentDetail() {
  const id = Number(useParams().id);
  const user = useCurrentUser();
  const payment = useQuery({
    queryKey: ['payment', id],
    queryFn: () => paymentsApi.get(id),
    // While the bank works on it, check back every couple of seconds.
    refetchInterval: (query) => (query.state.data && WITH_THE_BANK.includes(query.state.data.status) ? BANK_POLL_MS : false),
  });

  if (payment.isPending) {
    return <LoadingBlock />;
  }
  if (payment.isError) {
    return <ErrorBanner message={errorMessage(payment.error)} />;
  }
  const p = payment.data;
  const failedChecks = p.riskChecks.filter((check) => !check.passed).length;

  return (
    <>
      <Link to="/payments" className="text-sm text-teal-700 hover:underline">
        ← Payments
      </Link>
      <div className="mb-6 mt-2 flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-semibold tracking-tight text-slate-900">{p.referenceNo}</h1>
            <StatusBadge status={p.status} />
            {WITH_THE_BANK.includes(p.status) && (
              <span className="flex items-center gap-1.5 text-xs text-slate-500">
                <Spinner className="h-3.5 w-3.5" /> With the bank
              </span>
            )}
          </div>
          <p className="mt-1 text-3xl font-semibold tabular-nums text-slate-900">{formatMoney(p.amount, p.currency)}</p>
          <p className="mt-1 text-sm text-slate-600">to {p.vendor.name}</p>
        </div>
        <PaymentActions payment={p} user={user} />
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <Card title="Details">
            <dl className="grid gap-x-6 gap-y-4 text-sm sm:grid-cols-2">
              <Item label="Purpose">{p.purpose}</Item>
              <Item label="Pay from">{p.sourceAccount.name}</Item>
              <Item label="Raised by">{p.createdBy.name}</Item>
              <Item label="Raised on">{formatDateTime(p.createdAt)}</Item>
              <Item label="Reviewed by">{p.reviewedBy?.name ?? '—'}</Item>
              <Item label="Approved by">{p.approvedBy?.name ?? '—'}</Item>
              {p.rejectionReason && (
                <div className="sm:col-span-2">
                  <Item label="Rejection reason">
                    <span className="text-rose-700">{p.rejectionReason}</span>
                  </Item>
                </div>
              )}
            </dl>
          </Card>
          <Card title={failedChecks > 0 ? `Risk checks · ${failedChecks} flagged` : 'Risk checks'}>
            <RiskCheckList checks={p.riskChecks} />
          </Card>
          {p.bankTransactions.length > 0 && (
            <Card title="Bank">
              {p.bankTransactions.map((transaction, index) => (
                <dl key={index} className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-3">
                  <Item label="Result">
                    <span className={transaction.status === 'SUCCESS' ? 'font-medium text-emerald-700' : 'font-medium text-rose-700'}>
                      {transaction.status === 'SUCCESS' ? 'Paid' : 'Rejected by bank'}
                    </span>
                  </Item>
                  <Item label="Bank reference">
                    <span className="font-mono text-xs">{transaction.bankRef ?? '—'}</span>
                  </Item>
                  <Item label="Processed">{formatDateTime(transaction.processedAt)}</Item>
                  {transaction.failureReason && (
                    <div className="sm:col-span-3">
                      <Item label="Reason">{transaction.failureReason}</Item>
                    </div>
                  )}
                </dl>
              ))}
            </Card>
          )}
        </div>
        <Card title="Timeline">
          <StatusTimeline history={p.history} />
        </Card>
      </div>
    </>
  );
}

function Item({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt>
      <dd className="mt-0.5 text-slate-900">{children}</dd>
    </div>
  );
}

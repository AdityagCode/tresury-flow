import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { reportsApi } from '../api/endpoints';
import type { PaymentStatus, Role } from '../api/types';
import { useCurrentUser } from '../auth/AuthContext';
import { LoadingBlock } from '../components/Spinner';
import { StatusBadge } from '../components/StatusBadge';
import { Card, Cell, ErrorBanner, PageHeader, Table } from '../components/ui';
import { errorMessage } from '../utils/errors';
import { formatDate, formatMoney } from '../utils/format';

const REFRESH_MS = 15_000;
/** The status each role works through, linked to that role's queue. */
const QUEUE_BY_ROLE: Partial<Record<Role, { status: PaymentStatus; path: string }>> = {
  FINANCE_MANAGER: { status: 'PENDING_REVIEW', path: '/review' },
  APPROVER: { status: 'PENDING_APPROVAL', path: '/approvals' },
};

export function Dashboard() {
  const user = useCurrentUser();
  const summary = useQuery({ queryKey: ['dashboard'], queryFn: reportsApi.dashboard, refetchInterval: REFRESH_MS });

  if (summary.isPending) {
    return <LoadingBlock />;
  }
  if (summary.isError) {
    return <ErrorBanner message={errorMessage(summary.error)} />;
  }
  const s = summary.data;
  const count = (status: PaymentStatus) => s.paymentsByStatus.find((entry) => entry.status === status)?.count ?? 0;

  return (
    <>
      <PageHeader title="Dashboard" subtitle={formatDate(s.businessDate)} />
      <div className="mb-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Stat label="Awaiting review" value={count('PENDING_REVIEW')} />
        <Stat label="Awaiting approval" value={count('PENDING_APPROVAL')} />
        <Stat label="Flagged, awaiting a decision" value={s.flaggedAwaitingDecision} tone={s.flaggedAwaitingDecision > 0 ? 'warn' : undefined} />
        <Stat label="Paid today" value={formatMoney(s.today.amountPaid)} detail={`${s.today.paymentsCompleted} completed · ${s.today.paymentsFailed} failed · ${s.today.paymentsCreated} raised`} />
      </div>

      <div className="grid gap-6 lg:grid-cols-5">
        <Card title="Payments by status" className="lg:col-span-2">
          <ul className="divide-y divide-slate-100">
            {s.paymentsByStatus.map((entry) => {
              const queue = QUEUE_BY_ROLE[user.role];
              const badge = <StatusBadge status={entry.status} />;
              return (
                <li key={entry.status} className="flex items-center justify-between py-2.5 text-sm">
                  {queue?.status === entry.status ? <Link to={queue.path}>{badge}</Link> : badge}
                  <span className="tabular-nums text-slate-600">
                    <span className="font-semibold text-slate-900">{entry.count}</span> · {formatMoney(entry.totalAmount)}
                  </span>
                </li>
              );
            })}
          </ul>
        </Card>

        {s.accounts && (
          <Card title="Accounts" className="lg:col-span-3">
            <Table headers={['Account', 'Available', 'Reserved', 'Daily limit used']}>
              {s.accounts.map((account) => {
                const used = account.dailyLimit > 0 ? Math.min(100, (account.committedToday / account.dailyLimit) * 100) : 0;
                return (
                  <tr key={account.id}>
                    <Cell>
                      <p className="font-medium text-slate-900">{account.accountName}</p>
                      <p className="text-xs text-slate-500">
                        {account.bankName} · balance {formatMoney(account.balance, account.currency)}
                      </p>
                    </Cell>
                    <Cell className="tabular-nums font-medium text-slate-900">{formatMoney(account.availableBalance, account.currency)}</Cell>
                    <Cell className="tabular-nums">{formatMoney(account.reservedAmount, account.currency)}</Cell>
                    <Cell>
                      <div className="w-40">
                        <div className="h-1.5 rounded-full bg-slate-100">
                          <div className={`h-1.5 rounded-full ${used >= 90 ? 'bg-rose-500' : 'bg-teal-600'}`} style={{ width: `${used}%` }} />
                        </div>
                        <p className="mt-1 text-xs text-slate-500">
                          {formatMoney(account.remainingToday, account.currency)} left of {formatMoney(account.dailyLimit, account.currency)}
                        </p>
                      </div>
                    </Cell>
                  </tr>
                );
              })}
            </Table>
          </Card>
        )}
      </div>
    </>
  );
}

function Stat({ label, value, detail, tone }: { label: string; value: string | number; detail?: string; tone?: 'warn' }) {
  return (
    <div className={`rounded-lg bg-white p-5 shadow-sm ring-1 ${tone === 'warn' ? 'ring-orange-300' : 'ring-slate-200'}`}>
      <p className="text-sm text-slate-500">{label}</p>
      <p className={`mt-1 text-2xl font-semibold tabular-nums ${tone === 'warn' ? 'text-orange-700' : 'text-slate-900'}`}>{value}</p>
      {detail && <p className="mt-1 text-xs text-slate-500">{detail}</p>}
    </div>
  );
}

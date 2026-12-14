import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { paymentsApi, referenceApi, type PaymentFilters } from '../../api/endpoints';
import { PAYMENT_STATUSES, type PaymentStatus } from '../../api/types';
import { useCurrentUser } from '../../auth/AuthContext';
import { LoadingBlock } from '../../components/Spinner';
import { FlagBadge, StatusBadge } from '../../components/StatusBadge';
import { Button, Card, Cell, EmptyState, ErrorBanner, Field, Input, PageHeader, Pagination, Select, Table } from '../../components/ui';
import { errorMessage } from '../../utils/errors';
import { formatDateTime, formatMoney, humanize } from '../../utils/format';

interface PaymentListProps {
  title: string;
  subtitle?: string;
  /** Queues fix the status and hide the status filter. */
  fixedStatus?: PaymentStatus;
  emptyMessage?: string;
}

export function PaymentList({ title, subtitle, fixedStatus, emptyMessage = 'No payments match these filters.' }: PaymentListProps) {
  const user = useCurrentUser();
  const [filters, setFilters] = useState<PaymentFilters>({ page: 0, size: 20, sort: fixedStatus ? 'createdAt,asc' : 'createdAt,desc' });
  const query = { ...filters, status: fixedStatus ?? filters.status };

  const payments = useQuery({
    queryKey: ['payments', query],
    queryFn: () => paymentsApi.list(query),
    placeholderData: keepPreviousData,
  });
  const vendors = useQuery({ queryKey: ['vendors'], queryFn: referenceApi.vendors, staleTime: 5 * 60_000 });

  const update = (change: Partial<PaymentFilters>) => setFilters((current) => ({ ...current, ...change, page: 0 }));

  return (
    <>
      <PageHeader
        title={title}
        subtitle={subtitle}
        actions={
          user.role === 'EMPLOYEE' && (
            <Link to="/payments/new">
              <Button>New payment</Button>
            </Link>
          )
        }
      />
      <Card>
        <div className="mb-4 grid gap-3 sm:grid-cols-4">
          {!fixedStatus && (
            <Field label="Status">
              <Select value={filters.status ?? ''} onChange={(event) => update({ status: event.target.value as PaymentStatus | '' })}>
                <option value="">All statuses</option>
                {PAYMENT_STATUSES.map((status) => (
                  <option key={status} value={status}>
                    {humanize(status)}
                  </option>
                ))}
              </Select>
            </Field>
          )}
          <Field label="Vendor">
            <Select value={filters.vendorId ?? ''} onChange={(event) => update({ vendorId: event.target.value ? Number(event.target.value) : '' })}>
              <option value="">All vendors</option>
              {vendors.data?.map((vendor) => (
                <option key={vendor.id} value={vendor.id}>
                  {vendor.name}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="From">
            <Input type="date" value={filters.from ?? ''} onChange={(event) => update({ from: event.target.value })} />
          </Field>
          <Field label="To">
            <Input type="date" value={filters.to ?? ''} onChange={(event) => update({ to: event.target.value })} />
          </Field>
        </div>

        {payments.isPending ? (
          <LoadingBlock />
        ) : payments.isError ? (
          <ErrorBanner message={errorMessage(payments.error)} />
        ) : payments.data.content.length === 0 ? (
          <EmptyState message={emptyMessage} />
        ) : (
          <>
            <Table headers={['Reference', 'Vendor', 'Amount', 'Status', 'From account', 'Raised by', 'Created']}>
              {payments.data.content.map((payment) => (
                <tr key={payment.id} className="hover:bg-slate-50">
                  <Cell>
                    <Link to={`/payments/${payment.id}`} className="font-medium text-teal-700 hover:underline">
                      {payment.referenceNo}
                    </Link>
                  </Cell>
                  <Cell>{payment.vendorName}</Cell>
                  <Cell className="text-right font-medium tabular-nums text-slate-900">{formatMoney(payment.amount, payment.currency)}</Cell>
                  <Cell>
                    <div className="flex items-center gap-1.5">
                      <StatusBadge status={payment.status} />
                      {payment.flagged && <FlagBadge />}
                    </div>
                  </Cell>
                  <Cell>{payment.sourceAccountName}</Cell>
                  <Cell>{payment.createdByName}</Cell>
                  <Cell className="text-slate-500">{formatDateTime(payment.createdAt)}</Cell>
                </tr>
              ))}
            </Table>
            <Pagination page={payments.data.page} totalPages={payments.data.totalPages} onChange={(page) => setFilters((current) => ({ ...current, page }))} />
          </>
        )}
      </Card>
    </>
  );
}

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { referenceApi, reportsApi, type TransactionFilters } from '../api/endpoints';
import { LoadingBlock } from '../components/Spinner';
import { Card, Cell, EmptyState, ErrorBanner, Field, Input, PageHeader, Pagination, Select, Table } from '../components/ui';
import { errorMessage } from '../utils/errors';
import { formatDateTime, formatMoney } from '../utils/format';

export function Transactions() {
  const [filters, setFilters] = useState<TransactionFilters>({ page: 0, size: 20 });
  const transactions = useQuery({
    queryKey: ['transactions', filters],
    queryFn: () => reportsApi.transactions(filters),
    placeholderData: keepPreviousData,
  });
  const accounts = useQuery({ queryKey: ['accounts'], queryFn: referenceApi.accounts, staleTime: 60_000 });
  const update = (change: Partial<TransactionFilters>) => setFilters((current) => ({ ...current, ...change, page: 0 }));

  return (
    <>
      <PageHeader title="Transactions" subtitle="What the bank did with each approved payment." />
      <Card>
        <div className="mb-4 grid gap-3 sm:grid-cols-4">
          <Field label="Account">
            <Select value={filters.accountId ?? ''} onChange={(event) => update({ accountId: event.target.value ? Number(event.target.value) : '' })}>
              <option value="">All accounts</option>
              {accounts.data?.map((account) => (
                <option key={account.id} value={account.id}>
                  {account.accountName}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="Result">
            <Select value={filters.status ?? ''} onChange={(event) => update({ status: event.target.value })}>
              <option value="">All</option>
              <option value="SUCCESS">Paid</option>
              <option value="FAILED">Rejected by bank</option>
            </Select>
          </Field>
          <Field label="From">
            <Input type="date" value={filters.from ?? ''} onChange={(event) => update({ from: event.target.value })} />
          </Field>
          <Field label="To">
            <Input type="date" value={filters.to ?? ''} onChange={(event) => update({ to: event.target.value })} />
          </Field>
        </div>
        {transactions.isPending ? (
          <LoadingBlock />
        ) : transactions.isError ? (
          <ErrorBanner message={errorMessage(transactions.error)} />
        ) : transactions.data.content.length === 0 ? (
          <EmptyState message="No transactions match these filters." />
        ) : (
          <>
            <Table headers={['Processed', 'Payment', 'Vendor', 'Account', 'Amount', 'Result', 'Balance after', 'Bank ref']}>
              {transactions.data.content.map((t) => (
                <tr key={t.id}>
                  <Cell className="text-slate-500">{formatDateTime(t.processedAt)}</Cell>
                  <Cell>
                    <Link to={`/payments/${t.paymentId}`} className="font-medium text-teal-700 hover:underline">
                      {t.paymentReferenceNo}
                    </Link>
                  </Cell>
                  <Cell>{t.vendorName}</Cell>
                  <Cell>{t.account.name}</Cell>
                  <Cell className="text-right tabular-nums font-medium text-slate-900">{formatMoney(t.amount, t.currency)}</Cell>
                  <Cell>
                    {t.status === 'SUCCESS' ? (
                      <span className="font-medium text-emerald-700">Paid</span>
                    ) : (
                      <span className="font-medium text-rose-700" title={t.failureReason ?? undefined}>
                        Rejected · {t.failureReason}
                      </span>
                    )}
                  </Cell>
                  <Cell className="text-right tabular-nums">{formatMoney(t.balanceAfter, t.currency)}</Cell>
                  <Cell className="font-mono text-xs">{t.bankRef}</Cell>
                </tr>
              ))}
            </Table>
            <Pagination page={transactions.data.page} totalPages={transactions.data.totalPages} onChange={(page) => setFilters((current) => ({ ...current, page }))} />
          </>
        )}
      </Card>
    </>
  );
}

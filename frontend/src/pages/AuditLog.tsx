import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { reportsApi, type AuditFilters } from '../api/endpoints';
import { LoadingBlock } from '../components/Spinner';
import { Card, Cell, EmptyState, ErrorBanner, Field, Input, PageHeader, Pagination, Select, Table } from '../components/ui';
import { errorMessage } from '../utils/errors';
import { formatDateTime, humanize } from '../utils/format';

const ACTIONS = [
  'LOGIN_SUCCESS', 'LOGIN_FAILED', 'LOGIN_BLOCKED_LOCKED', 'ACCOUNT_LOCKED', 'LOGOUT', 'REFRESH_TOKEN_REUSED',
  'PAYMENT_CREATED', 'PAYMENT_BLOCKED', 'PAYMENT_CANCELLED', 'PAYMENT_FORWARDED', 'PAYMENT_REJECTED',
  'PAYMENT_APPROVED', 'PAYMENT_COMPLETED', 'PAYMENT_FAILED', 'RISK_RULE_UPDATED',
];

export function AuditLog() {
  const [filters, setFilters] = useState<AuditFilters>({ page: 0, size: 50 });
  const logs = useQuery({
    queryKey: ['audit', filters],
    queryFn: () => reportsApi.auditLogs(filters),
    placeholderData: keepPreviousData,
  });
  const update = (change: Partial<AuditFilters>) => setFilters((current) => ({ ...current, ...change, page: 0 }));

  return (
    <>
      <PageHeader title="Audit log" subtitle="Every sign-in, decision and system action, newest first." />
      <Card>
        <div className="mb-4 grid gap-3 sm:grid-cols-4">
          <Field label="Action">
            <Select value={filters.action ?? ''} onChange={(event) => update({ action: event.target.value })}>
              <option value="">All actions</option>
              {ACTIONS.map((action) => (
                <option key={action} value={action}>
                  {humanize(action)}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="Payment id">
            <Input
              inputMode="numeric"
              placeholder="e.g. 1"
              value={filters.entityId ?? ''}
              onChange={(event) => {
                const id = event.target.value.replace(/\D/g, '');
                update(id ? { entityType: 'PAYMENT', entityId: Number(id) } : { entityType: '', entityId: '' });
              }}
            />
          </Field>
          <Field label="From">
            <Input type="date" value={filters.from ?? ''} onChange={(event) => update({ from: event.target.value })} />
          </Field>
          <Field label="To">
            <Input type="date" value={filters.to ?? ''} onChange={(event) => update({ to: event.target.value })} />
          </Field>
        </div>
        {logs.isPending ? (
          <LoadingBlock />
        ) : logs.isError ? (
          <ErrorBanner message={errorMessage(logs.error)} />
        ) : logs.data.content.length === 0 ? (
          <EmptyState message="No audit entries match these filters." />
        ) : (
          <>
            <Table headers={['When', 'Who', 'Action', 'On', 'Details', 'IP']}>
              {logs.data.content.map((entry) => (
                <tr key={entry.id} className="align-top">
                  <Cell className="text-slate-500">{formatDateTime(entry.createdAt)}</Cell>
                  <Cell>{entry.user?.name ?? <span className="text-slate-400">System</span>}</Cell>
                  <Cell className="font-medium text-slate-900">{humanize(entry.action)}</Cell>
                  <Cell>
                    {entry.entityType === 'PAYMENT' && entry.entityId ? (
                      <Link to={`/payments/${entry.entityId}`} className="text-teal-700 hover:underline">
                        Payment {entry.entityId}
                      </Link>
                    ) : entry.entityType ? (
                      `${humanize(entry.entityType)} ${entry.entityId ?? ''}`
                    ) : (
                      '—'
                    )}
                  </Cell>
                  <Cell className="max-w-sm whitespace-normal text-xs text-slate-500">{describe(entry.details)}</Cell>
                  <Cell className="font-mono text-xs text-slate-500">{entry.ipAddress ?? '—'}</Cell>
                </tr>
              ))}
            </Table>
            <Pagination page={logs.data.page} totalPages={logs.data.totalPages} onChange={(page) => setFilters((current) => ({ ...current, page }))} />
          </>
        )}
      </Card>
    </>
  );
}

function describe(details: Record<string, unknown> | null): string {
  if (!details || Object.keys(details).length === 0) {
    return '—';
  }
  return Object.entries(details)
    .map(([key, value]) => `${key}: ${typeof value === 'object' ? JSON.stringify(value) : String(value)}`)
    .join(' · ');
}

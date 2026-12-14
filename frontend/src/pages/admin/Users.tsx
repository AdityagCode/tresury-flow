import { useQuery } from '@tanstack/react-query';
import { adminApi } from '../../api/endpoints';
import { ROLE_LABELS } from '../../auth/roles';
import { LoadingBlock } from '../../components/Spinner';
import { Card, Cell, ErrorBanner, PageHeader, Table } from '../../components/ui';
import { errorMessage } from '../../utils/errors';
import { formatMoney } from '../../utils/format';

export function Users() {
  const users = useQuery({ queryKey: ['users'], queryFn: () => adminApi.users() });

  return (
    <>
      <PageHeader title="Users" subtitle="Everyone who can sign in, with their role and approval limit." />
      <Card>
        {users.isPending ? (
          <LoadingBlock />
        ) : users.isError ? (
          <ErrorBanner message={errorMessage(users.error)} />
        ) : (
          <Table headers={['Name', 'Email', 'Role', 'Approval limit', 'Status']}>
            {users.data.content.map((user) => (
              <tr key={user.id}>
                <Cell className="font-medium text-slate-900">{user.fullName}</Cell>
                <Cell>{user.email}</Cell>
                <Cell>{ROLE_LABELS[user.role]}</Cell>
                <Cell className="tabular-nums">{user.approvalLimit !== undefined ? formatMoney(user.approvalLimit) : '—'}</Cell>
                <Cell>{user.active ? <span className="text-emerald-700">Active</span> : <span className="text-slate-400">Inactive</span>}</Cell>
              </tr>
            ))}
          </Table>
        )}
      </Card>
    </>
  );
}

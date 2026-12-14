import { NavLink, Outlet } from 'react-router-dom';
import type { Role } from '../api/types';
import { useCurrentUser, useAuth } from '../auth/AuthContext';
import { ROLE_LABELS } from '../auth/roles';
import { formatMoney } from '../utils/format';

interface NavItem {
  to: string;
  label: string | ((role: Role) => string);
  roles: Role[];
}

const NAV: NavItem[] = [
  { to: '/dashboard', label: 'Dashboard', roles: ['ADMIN', 'FINANCE_MANAGER', 'APPROVER'] },
  { to: '/review', label: 'Review queue', roles: ['FINANCE_MANAGER'] },
  { to: '/approvals', label: 'Approval queue', roles: ['APPROVER'] },
  { to: '/payments', label: (role) => (role === 'EMPLOYEE' ? 'My payments' : 'All payments'), roles: ['ADMIN', 'EMPLOYEE', 'FINANCE_MANAGER', 'APPROVER'] },
  { to: '/payments/new', label: 'New payment', roles: ['EMPLOYEE'] },
  { to: '/transactions', label: 'Transactions', roles: ['ADMIN', 'FINANCE_MANAGER'] },
  { to: '/audit-log', label: 'Audit log', roles: ['ADMIN', 'FINANCE_MANAGER'] },
  { to: '/admin/risk-rules', label: 'Risk rules', roles: ['ADMIN'] },
  { to: '/admin/users', label: 'Users', roles: ['ADMIN'] },
];

export function AppLayout() {
  const user = useCurrentUser();
  const { logout } = useAuth();
  const items = NAV.filter((item) => item.roles.includes(user.role));

  return (
    <div className="flex min-h-screen">
      <aside className="flex w-60 flex-none flex-col bg-slate-900 text-slate-300">
        <div className="flex items-center gap-2 px-5 py-5">
          <img src="/favicon.svg" alt="" className="h-7 w-7" />
          <span className="text-lg font-semibold text-white">TreasuryFlow</span>
        </div>
        <nav className="flex-1 space-y-0.5 px-3">
          {items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end
              className={({ isActive }) =>
                `block rounded-md px-3 py-2 text-sm font-medium ${isActive ? 'bg-slate-800 text-white' : 'hover:bg-slate-800/60 hover:text-white'}`
              }
            >
              {typeof item.label === 'function' ? item.label(user.role) : item.label}
            </NavLink>
          ))}
        </nav>
        <div className="border-t border-slate-800 px-5 py-4 text-sm">
          <p className="font-medium text-white">{user.fullName}</p>
          <p className="text-xs text-slate-400">{ROLE_LABELS[user.role]}</p>
          {user.approvalLimit !== undefined && (
            <p className="text-xs text-slate-400">Limit {formatMoney(user.approvalLimit)}</p>
          )}
          <button onClick={() => void logout()} className="mt-3 text-xs font-medium text-teal-300 hover:text-teal-200">
            Sign out
          </button>
        </div>
      </aside>
      <main className="min-w-0 flex-1 px-8 py-8">
        <div className="mx-auto max-w-6xl">
          <Outlet />
        </div>
      </main>
    </div>
  );
}

import type { Role } from '../api/types';

export const ROLE_LABELS: Record<Role, string> = {
  ADMIN: 'Admin',
  EMPLOYEE: 'Employee',
  FINANCE_MANAGER: 'Finance Manager',
  APPROVER: 'Approver',
};

/** Where each role lands after logging in. */
export const HOME_BY_ROLE: Record<Role, string> = {
  ADMIN: '/dashboard',
  EMPLOYEE: '/payments',
  FINANCE_MANAGER: '/review',
  APPROVER: '/approvals',
};

export const ROLES_SEEING_REPORTS: Role[] = ['ADMIN', 'FINANCE_MANAGER'];
export const ROLES_SEEING_DASHBOARD: Role[] = ['ADMIN', 'FINANCE_MANAGER', 'APPROVER'];

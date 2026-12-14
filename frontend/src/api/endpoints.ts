import { api } from './client';
import type {
  Account,
  AuditEntry,
  AuthResponse,
  DashboardSummary,
  Page,
  PaymentDetail,
  PaymentStatus,
  PaymentSummary,
  RiskAction,
  RiskRule,
  Transaction,
  User,
  Vendor,
} from './types';

/** Query parameters with empty values dropped, so the API sees only the filters that were set. */
function params(values: Record<string, string | number | undefined | null>) {
  return Object.fromEntries(Object.entries(values).filter(([, value]) => value !== undefined && value !== null && value !== ''));
}

export interface PageQuery {
  page?: number;
  size?: number;
  sort?: string;
}

export const authApi = {
  login: (email: string, password: string) =>
    api.post<AuthResponse>('/auth/login', { email, password }).then((r) => r.data),
  logout: () => api.post('/auth/logout'),
  me: () => api.get<User>('/auth/me').then((r) => r.data),
};

export interface PaymentFilters extends PageQuery {
  status?: PaymentStatus | '';
  vendorId?: number | '';
  from?: string;
  to?: string;
}

export interface NewPayment {
  vendorId: number;
  sourceAccountId: number;
  amount: number;
  purpose: string;
}

export const paymentsApi = {
  list: (filters: PaymentFilters) =>
    api.get<Page<PaymentSummary>>('/payments', { params: params({ ...filters }) }).then((r) => r.data),
  get: (id: number) => api.get<PaymentDetail>(`/payments/${id}`).then((r) => r.data),
  create: (payment: NewPayment, idempotencyKey: string) =>
    api
      .post<PaymentDetail>('/payments', payment, { headers: { 'Idempotency-Key': idempotencyKey } })
      .then((r) => r.data),
  cancel: (id: number) => api.post<PaymentDetail>(`/payments/${id}/cancel`).then((r) => r.data),
  review: (id: number, decision: 'FORWARD' | 'REJECT', remarks?: string) =>
    api.post<PaymentDetail>(`/payments/${id}/review`, { decision, remarks }).then((r) => r.data),
  approve: (id: number, remarks?: string) =>
    api.post<PaymentDetail>(`/payments/${id}/approve`, { remarks }).then((r) => r.data),
  reject: (id: number, reason: string) =>
    api.post<PaymentDetail>(`/payments/${id}/reject`, { reason }).then((r) => r.data),
};

export const referenceApi = {
  vendors: () => api.get<Vendor[]>('/vendors').then((r) => r.data),
  accounts: () => api.get<Account[]>('/accounts').then((r) => r.data),
};

export interface TransactionFilters extends PageQuery {
  accountId?: number | '';
  status?: string;
  from?: string;
  to?: string;
}

export interface AuditFilters extends PageQuery {
  userId?: number | '';
  action?: string;
  entityType?: string;
  entityId?: number | '';
  from?: string;
  to?: string;
}

export const reportsApi = {
  dashboard: () => api.get<DashboardSummary>('/dashboard/summary').then((r) => r.data),
  transactions: (filters: TransactionFilters) =>
    api.get<Page<Transaction>>('/transactions', { params: params({ ...filters }) }).then((r) => r.data),
  auditLogs: (filters: AuditFilters) =>
    api.get<Page<AuditEntry>>('/audit-logs', { params: params({ ...filters }) }).then((r) => r.data),
};

export interface RiskRuleChange {
  enabled?: boolean;
  action?: RiskAction;
  params?: Record<string, unknown>;
}

export const adminApi = {
  users: (page = 0) => api.get<Page<User>>('/admin/users', { params: { page, size: 50 } }).then((r) => r.data),
  riskRules: () => api.get<RiskRule[]>('/admin/risk-rules').then((r) => r.data),
  updateRiskRule: (id: number, change: RiskRuleChange) =>
    api.patch<RiskRule>(`/admin/risk-rules/${id}`, change).then((r) => r.data),
};

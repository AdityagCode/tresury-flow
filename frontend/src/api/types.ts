// Shapes returned by the TreasuryFlow API. Money arrives as a JSON number with two decimals.

export type Role = 'ADMIN' | 'EMPLOYEE' | 'FINANCE_MANAGER' | 'APPROVER';

export type PaymentStatus =
  | 'PENDING_REVIEW'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'PROCESSING'
  | 'COMPLETED'
  | 'FAILED'
  | 'REJECTED'
  | 'CANCELLED';

export const PAYMENT_STATUSES: PaymentStatus[] = [
  'PENDING_REVIEW',
  'PENDING_APPROVAL',
  'APPROVED',
  'PROCESSING',
  'COMPLETED',
  'FAILED',
  'REJECTED',
  'CANCELLED',
];

export type RiskAction = 'BLOCK' | 'FLAG';
export type TransactionStatus = 'SUCCESS' | 'FAILED';

export interface User {
  id: number;
  fullName: string;
  email: string;
  role: Role;
  approvalLimit?: number;
  active: boolean;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: User;
}

export interface NamedRef {
  id: number;
  name: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface PaymentSummary {
  id: number;
  referenceNo: string;
  vendorName: string;
  sourceAccountName: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  flagged: boolean;
  createdByName: string;
  createdAt: string;
}

export interface RiskCheck {
  ruleCode: string;
  action: RiskAction;
  passed: boolean;
  message: string;
}

export interface BankTransaction {
  status: TransactionStatus;
  bankRef: string | null;
  failureReason: string | null;
  processedAt: string;
}

export interface StatusHistoryEntry {
  fromStatus: PaymentStatus | null;
  toStatus: PaymentStatus;
  changedBy: NamedRef | null;
  remarks: string | null;
  changedAt: string;
}

export interface PaymentDetail {
  id: number;
  referenceNo: string;
  status: PaymentStatus;
  amount: number;
  currency: string;
  purpose: string;
  vendor: NamedRef;
  sourceAccount: NamedRef;
  createdBy: NamedRef;
  reviewedBy: NamedRef | null;
  approvedBy: NamedRef | null;
  rejectionReason: string | null;
  createdAt: string;
  updatedAt: string;
  riskChecks: RiskCheck[];
  bankTransactions: BankTransaction[];
  history: StatusHistoryEntry[];
}

export interface Vendor {
  id: number;
  name: string;
  blocklisted: boolean;
}

export interface Account {
  id: number;
  accountName: string;
  bankName: string;
  maskedAccountNumber: string;
  currency: string;
  balance?: number;
  reservedAmount?: number;
  availableBalance?: number;
  dailyLimit?: number;
}

export interface Transaction {
  id: number;
  paymentId: number;
  paymentReferenceNo: string;
  vendorName: string;
  account: NamedRef;
  amount: number;
  currency: string;
  status: TransactionStatus;
  balanceAfter: number | null;
  bankRef: string | null;
  failureReason: string | null;
  processedAt: string;
}

export interface AuditEntry {
  id: number;
  action: string;
  user: NamedRef | null;
  entityType: string | null;
  entityId: number | null;
  details: Record<string, unknown> | null;
  ipAddress: string | null;
  createdAt: string;
}

export interface RiskRule {
  id: number;
  code: string;
  description: string | null;
  action: RiskAction;
  enabled: boolean;
  params: Record<string, unknown>;
  updatedAt: string;
}

export interface DashboardSummary {
  businessDate: string;
  paymentsByStatus: { status: PaymentStatus; count: number; totalAmount: number }[];
  flaggedAwaitingDecision: number;
  today: { paymentsCreated: number; paymentsCompleted: number; amountPaid: number; paymentsFailed: number };
  accounts?: {
    id: number;
    accountName: string;
    bankName: string;
    currency: string;
    balance: number;
    reservedAmount: number;
    availableBalance: number;
    dailyLimit: number;
    committedToday: number;
    remainingToday: number;
  }[];
}

/** The body of every error response from the API. */
export interface ApiError {
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
  details?: unknown;
}

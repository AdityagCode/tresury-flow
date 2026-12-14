import type { PaymentStatus } from '../api/types';
import { humanize } from '../utils/format';

// Pending amber, in flight blue, done green, stopped red, withdrawn grey.
const STYLES: Record<PaymentStatus, string> = {
  PENDING_REVIEW: 'bg-amber-50 text-amber-800 ring-amber-600/20',
  PENDING_APPROVAL: 'bg-amber-50 text-amber-800 ring-amber-600/20',
  APPROVED: 'bg-sky-50 text-sky-800 ring-sky-600/20',
  PROCESSING: 'bg-sky-50 text-sky-800 ring-sky-600/20',
  COMPLETED: 'bg-emerald-50 text-emerald-800 ring-emerald-600/20',
  FAILED: 'bg-rose-50 text-rose-800 ring-rose-600/20',
  REJECTED: 'bg-rose-50 text-rose-800 ring-rose-600/20',
  CANCELLED: 'bg-slate-100 text-slate-700 ring-slate-500/20',
};

export function StatusBadge({ status }: { status: PaymentStatus }) {
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${STYLES[status]}`}>
      {humanize(status)}
    </span>
  );
}

export function FlagBadge() {
  return (
    <span
      title="A risk check flagged this payment"
      className="inline-flex items-center rounded-full bg-orange-50 px-2 py-0.5 text-xs font-medium text-orange-800 ring-1 ring-inset ring-orange-600/20"
    >
      Flagged
    </span>
  );
}

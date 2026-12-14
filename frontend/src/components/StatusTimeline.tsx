import type { StatusHistoryEntry } from '../api/types';
import { formatDateTime } from '../utils/format';
import { StatusBadge } from './StatusBadge';

export function StatusTimeline({ history }: { history: StatusHistoryEntry[] }) {
  return (
    <ol className="relative space-y-5 border-l border-slate-200 pl-6">
      {history.map((entry, index) => (
        <li key={index} className="relative">
          <span className="absolute -left-[1.85rem] top-1 h-3 w-3 rounded-full bg-white ring-2 ring-teal-600" aria-hidden />
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge status={entry.toStatus} />
            <span className="text-xs text-slate-500">{formatDateTime(entry.changedAt)}</span>
          </div>
          <p className="mt-1 text-sm text-slate-700">
            {entry.changedBy ? entry.changedBy.name : 'System'}
            {entry.remarks && <span className="text-slate-500"> — {entry.remarks}</span>}
          </p>
        </li>
      ))}
    </ol>
  );
}

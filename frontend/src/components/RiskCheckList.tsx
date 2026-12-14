import type { RiskCheck } from '../api/types';
import { humanize } from '../utils/format';

export function RiskCheckList({ checks }: { checks: RiskCheck[] }) {
  if (checks.length === 0) {
    return <p className="text-sm text-slate-500">No risk checks were recorded for this payment.</p>;
  }
  return (
    <ul className="space-y-2">
      {checks.map((check) => (
        <li key={check.ruleCode} className="flex items-start gap-3">
          <span
            aria-hidden
            className={`mt-0.5 flex h-5 w-5 flex-none items-center justify-center rounded-full text-xs font-bold text-white ${check.passed ? 'bg-emerald-600' : check.action === 'BLOCK' ? 'bg-rose-600' : 'bg-orange-500'}`}
          >
            {check.passed ? '✓' : '!'}
          </span>
          <div className="text-sm">
            <p className="font-medium text-slate-900">
              {humanize(check.ruleCode)}
              <span className="ml-2 text-xs font-normal text-slate-500">
                {check.passed ? 'passed' : check.action === 'BLOCK' ? 'failed (blocks)' : 'failed (flag for reviewer)'}
              </span>
            </p>
            <p className="text-slate-600">{check.message}</p>
          </div>
        </li>
      ))}
    </ul>
  );
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { adminApi, type RiskRuleChange } from '../../api/endpoints';
import type { RiskAction, RiskRule } from '../../api/types';
import { LoadingBlock } from '../../components/Spinner';
import { Button, Card, ErrorBanner, Input, PageHeader, Select } from '../../components/ui';
import { errorMessage } from '../../utils/errors';
import { formatDateTime, humanize } from '../../utils/format';

const WINDOW_HOURS = 'windowHours';

export function RiskRules() {
  const rules = useQuery({ queryKey: ['riskRules'], queryFn: adminApi.riskRules });

  return (
    <>
      <PageHeader title="Risk rules" subtitle="Checks run on every new payment. BLOCK refuses the payment; FLAG lets it through for the reviewer to judge." />
      {rules.isPending ? (
        <LoadingBlock />
      ) : rules.isError ? (
        <ErrorBanner message={errorMessage(rules.error)} />
      ) : (
        <div className="space-y-4">
          {rules.data.map((rule) => (
            <RuleCard key={rule.id} rule={rule} />
          ))}
        </div>
      )}
    </>
  );
}

function RuleCard({ rule }: { rule: RiskRule }) {
  const queryClient = useQueryClient();
  const savedWindow = rule.params[WINDOW_HOURS];
  const [windowHours, setWindowHours] = useState(savedWindow === undefined ? '' : String(savedWindow));

  const update = useMutation({
    mutationFn: (change: RiskRuleChange) => adminApi.updateRiskRule(rule.id, change),
    onSuccess: (saved) => {
      queryClient.setQueryData<RiskRule[]>(['riskRules'], (current) => current?.map((r) => (r.id === saved.id ? saved : r)));
      if (saved.params[WINDOW_HOURS] !== undefined) {
        setWindowHours(String(saved.params[WINDOW_HOURS]));
      }
    },
  });

  return (
    <Card>
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="min-w-0">
          <div className="flex items-center gap-2">
            <h2 className="font-semibold text-slate-900">{humanize(rule.code)}</h2>
            <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${rule.enabled ? 'bg-emerald-50 text-emerald-800' : 'bg-slate-100 text-slate-600'}`}>
              {rule.enabled ? 'On' : 'Off'}
            </span>
          </div>
          <p className="mt-1 text-sm text-slate-600">{rule.description}</p>
          <p className="mt-1 text-xs text-slate-400">Last changed {formatDateTime(rule.updatedAt)}</p>
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <label className="text-sm">
            <span className="mb-1 block text-xs font-medium text-slate-500">When it fails</span>
            <Select value={rule.action} disabled={update.isPending} onChange={(event) => update.mutate({ action: event.target.value as RiskAction })}>
              <option value="BLOCK">Block the payment</option>
              <option value="FLAG">Flag for the reviewer</option>
            </Select>
          </label>
          {savedWindow !== undefined && (
            <form
              className="flex items-end gap-2"
              onSubmit={(event) => {
                event.preventDefault();
                update.mutate({ params: { [WINDOW_HOURS]: Number(windowHours) } });
              }}
            >
              <label className="text-sm">
                <span className="mb-1 block text-xs font-medium text-slate-500">Window (hours)</span>
                <Input className="w-24" inputMode="numeric" value={windowHours} onChange={(event) => setWindowHours(event.target.value)} />
              </label>
              <Button type="submit" variant="secondary" disabled={windowHours === String(savedWindow)} busy={update.isPending}>
                Save
              </Button>
            </form>
          )}
          <Button variant={rule.enabled ? 'secondary' : 'primary'} busy={update.isPending} onClick={() => update.mutate({ enabled: !rule.enabled })}>
            {rule.enabled ? 'Turn off' : 'Turn on'}
          </Button>
        </div>
      </div>
      {update.isError && (
        <div className="mt-4">
          <ErrorBanner message={errorMessage(update.error)} />
        </div>
      )}
    </Card>
  );
}

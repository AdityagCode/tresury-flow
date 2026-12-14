import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { paymentsApi } from '../../api/endpoints';
import type { PaymentDetail, User } from '../../api/types';
import { ReasonDialog } from '../../components/ReasonDialog';
import { Button } from '../../components/ui';
import { errorMessage } from '../../utils/errors';
import { formatMoney } from '../../utils/format';

type Action = 'cancel' | 'forward' | 'reviewReject' | 'approve' | 'approverReject';

interface DialogSpec {
  title: string;
  description: string;
  confirmLabel: string;
  variant: 'primary' | 'danger';
  required: boolean;
  label: string;
  run: (id: number, text: string) => Promise<PaymentDetail>;
}

const DIALOGS: Record<Action, DialogSpec> = {
  cancel: {
    title: 'Cancel this payment?',
    description: 'It will not be reviewed or paid. This cannot be undone.',
    confirmLabel: 'Cancel payment',
    variant: 'danger',
    required: false,
    label: 'Note',
    run: (id) => paymentsApi.cancel(id),
  },
  forward: {
    title: 'Forward for approval',
    description: 'An approver with a high enough limit will decide on it next.',
    confirmLabel: 'Forward',
    variant: 'primary',
    required: false,
    label: 'Remarks',
    run: (id, text) => paymentsApi.review(id, 'FORWARD', text || undefined),
  },
  reviewReject: {
    title: 'Reject this payment',
    description: 'The employee will see your remarks.',
    confirmLabel: 'Reject',
    variant: 'danger',
    required: true,
    label: 'Remarks',
    run: (id, text) => paymentsApi.review(id, 'REJECT', text),
  },
  approve: {
    title: 'Approve this payment',
    description: 'The amount is reserved on the account straight away and the payment is sent to the bank.',
    confirmLabel: 'Approve',
    variant: 'primary',
    required: false,
    label: 'Remarks',
    run: (id, text) => paymentsApi.approve(id, text || undefined),
  },
  approverReject: {
    title: 'Reject this payment',
    description: 'Give the reason; the employee and finance manager will see it.',
    confirmLabel: 'Reject',
    variant: 'danger',
    required: true,
    label: 'Reason',
    run: (id, text) => paymentsApi.reject(id, text),
  },
};

const BUTTONS: Record<Action, { label: string; variant: 'primary' | 'secondary' | 'danger' }> = {
  cancel: { label: 'Cancel payment', variant: 'secondary' },
  forward: { label: 'Forward for approval', variant: 'primary' },
  reviewReject: { label: 'Reject', variant: 'danger' },
  approve: { label: 'Approve', variant: 'primary' },
  approverReject: { label: 'Reject', variant: 'danger' },
};

/**
 * The buttons this user may use on this payment right now. Hiding the others is a courtesy:
 * the backend enforces every one of these rules itself.
 */
export function PaymentActions({ payment, user }: { payment: PaymentDetail; user: User }) {
  const queryClient = useQueryClient();
  const [open, setOpen] = useState<Action | null>(null);

  const mutation = useMutation({
    mutationFn: ({ action, text }: { action: Action; text: string }) => DIALOGS[action].run(payment.id, text),
    onSuccess: (updated) => {
      queryClient.setQueryData(['payment', payment.id], updated);
      void queryClient.invalidateQueries({ queryKey: ['payments'] });
      void queryClient.invalidateQueries({ queryKey: ['dashboard'] });
      setOpen(null);
    },
  });

  const isCreator = payment.createdBy.id === user.id;
  const isReviewer = payment.reviewedBy?.id === user.id;
  const withinLimit = user.approvalLimit !== undefined && payment.amount <= user.approvalLimit;

  const available: Action[] = [];
  let note: string | null = null;
  if (user.role === 'EMPLOYEE' && isCreator && payment.status === 'PENDING_REVIEW') {
    available.push('cancel');
  }
  if (user.role === 'FINANCE_MANAGER' && payment.status === 'PENDING_REVIEW') {
    available.push('forward', 'reviewReject');
  }
  if (user.role === 'APPROVER' && payment.status === 'PENDING_APPROVAL') {
    if (isCreator || isReviewer) {
      note = 'You were involved in this request, so another approver must decide on it.';
    } else {
      if (withinLimit) {
        available.push('approve');
      } else {
        note = `This amount is above your approval limit of ${formatMoney(user.approvalLimit)}. An approver with a higher limit must approve it.`;
      }
      available.push('approverReject');
    }
  }

  if (available.length === 0 && !note) {
    return null;
  }

  return (
    <div className="space-y-3">
      {note && <p className="rounded-md bg-amber-50 p-3 text-sm text-amber-900 ring-1 ring-inset ring-amber-200">{note}</p>}
      <div className="flex flex-wrap gap-2">
        {available.map((action) => (
          <Button
            key={action}
            variant={BUTTONS[action].variant}
            onClick={() => {
              mutation.reset();
              setOpen(action);
            }}
          >
            {BUTTONS[action].label}
          </Button>
        ))}
      </div>
      {open && (
        <ReasonDialog
          {...DIALOGS[open]}
          busy={mutation.isPending}
          error={mutation.isError ? errorMessage(mutation.error) : null}
          onConfirm={(text) => mutation.mutate({ action: open, text })}
          onClose={() => setOpen(null)}
        />
      )}
    </div>
  );
}

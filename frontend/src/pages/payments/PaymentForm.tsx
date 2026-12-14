import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRef } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { paymentsApi, referenceApi } from '../../api/endpoints';
import { RiskCheckList } from '../../components/RiskCheckList';
import { Button, Card, ErrorBanner, Field, Input, PageHeader, Select, Textarea } from '../../components/ui';
import { apiError, blockingRiskChecks, errorMessage } from '../../utils/errors';

const AMOUNT_PATTERN = /^\d{1,13}(\.\d{1,2})?$/;

const schema = z.object({
  vendorId: z.string().min(1, 'Choose a vendor'),
  sourceAccountId: z.string().min(1, 'Choose the account to pay from'),
  amount: z
    .string()
    .trim()
    .regex(AMOUNT_PATTERN, 'Enter an amount like 25000 or 25000.50')
    .refine((value) => Number(value) > 0, 'Amount must be more than zero'),
  purpose: z.string().trim().min(1, 'Say what the payment is for').max(255, 'At most 255 characters'),
});
type PaymentFormValues = z.infer<typeof schema>;

export function PaymentForm() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  // One key per form: a double click or a retry after a network error cannot create two payments.
  const idempotencyKey = useRef(crypto.randomUUID());

  const vendors = useQuery({ queryKey: ['vendors'], queryFn: referenceApi.vendors, staleTime: 5 * 60_000 });
  const accounts = useQuery({ queryKey: ['accounts'], queryFn: referenceApi.accounts, staleTime: 60_000 });
  const { register, handleSubmit, formState } = useForm<PaymentFormValues>({ resolver: zodResolver(schema) });

  const create = useMutation({
    mutationFn: (values: PaymentFormValues) =>
      paymentsApi.create(
        {
          vendorId: Number(values.vendorId),
          sourceAccountId: Number(values.sourceAccountId),
          amount: Number(values.amount),
          purpose: values.purpose.trim(),
        },
        idempotencyKey.current,
      ),
    onSuccess: (payment) => {
      void queryClient.invalidateQueries({ queryKey: ['payments'] });
      navigate(`/payments/${payment.id}`, { replace: true });
    },
    onError: (error) => {
      // A refused request did not create anything, so a corrected one may use a fresh key.
      if (apiError(error)) {
        idempotencyKey.current = crypto.randomUUID();
      }
    },
  });

  const blocked = blockingRiskChecks(create.error);
  const serverFieldErrors = apiError(create.error)?.fieldErrors ?? {};

  return (
    <>
      <PageHeader title="New payment" subtitle="Risk checks run as soon as you submit. A finance manager reviews it next." />
      <Card className="max-w-2xl">
        <form onSubmit={handleSubmit((values) => create.mutate(values))} noValidate className="space-y-5">
          {create.isError && (
            <ErrorBanner message={blocked.length > 0 ? 'This payment was blocked by risk checks.' : errorMessage(create.error)}>
              {blocked.length > 0 && (
                <div className="mt-3">
                  <RiskCheckList checks={blocked} />
                </div>
              )}
            </ErrorBanner>
          )}
          <Field label="Vendor" error={formState.errors.vendorId?.message ?? serverFieldErrors.vendorId}>
            <Select defaultValue="" {...register('vendorId')}>
              <option value="" disabled>
                Choose a vendor
              </option>
              {vendors.data?.map((vendor) => (
                <option key={vendor.id} value={vendor.id}>
                  {vendor.name}
                  {vendor.blocklisted ? ' (blocklisted)' : ''}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="Pay from" error={formState.errors.sourceAccountId?.message ?? serverFieldErrors.sourceAccountId}>
            <Select defaultValue="" {...register('sourceAccountId')}>
              <option value="" disabled>
                Choose an account
              </option>
              {accounts.data?.map((account) => (
                <option key={account.id} value={account.id}>
                  {account.accountName} · {account.bankName} {account.maskedAccountNumber}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="Amount (₹)" error={formState.errors.amount?.message ?? serverFieldErrors.amount}>
            <Input inputMode="decimal" placeholder="200000.00" {...register('amount')} />
          </Field>
          <Field label="Purpose" error={formState.errors.purpose?.message ?? serverFieldErrors.purpose}>
            <Textarea maxLength={255} placeholder="Annual software licence, invoice INV-2041" {...register('purpose')} />
          </Field>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => navigate(-1)}>
              Cancel
            </Button>
            <Button type="submit" busy={create.isPending}>
              Submit for review
            </Button>
          </div>
        </form>
      </Card>
    </>
  );
}

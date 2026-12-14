import { useEffect, useRef, useState } from 'react';
import { Button, Field, Textarea } from './ui';

interface ReasonDialogProps {
  title: string;
  description: string;
  confirmLabel: string;
  variant?: 'primary' | 'danger';
  /** When true the text cannot be left empty, as the API requires for rejections. */
  required?: boolean;
  label?: string;
  busy: boolean;
  error?: string | null;
  onConfirm: (text: string) => void;
  onClose: () => void;
}

/** A modal asking for remarks or a reason before an action. Built on the native <dialog> element. */
export function ReasonDialog({ title, description, confirmLabel, variant = 'primary', required = false, label = 'Remarks', busy, error, onConfirm, onClose }: ReasonDialogProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [text, setText] = useState('');
  const [touched, setTouched] = useState(false);

  useEffect(() => {
    dialogRef.current?.showModal();
  }, []);

  const missing = required && text.trim() === '';

  return (
    <dialog
      ref={dialogRef}
      onClose={onClose}
      className="m-auto w-full max-w-md rounded-lg p-0 shadow-xl backdrop:bg-slate-900/40"
    >
      <form
        method="dialog"
        className="space-y-4 p-6"
        onSubmit={(event) => {
          event.preventDefault();
          setTouched(true);
          if (!missing) {
            onConfirm(text.trim());
          }
        }}
      >
        <div>
          <h2 className="text-lg font-semibold text-slate-900">{title}</h2>
          <p className="mt-1 text-sm text-slate-600">{description}</p>
        </div>
        <Field label={required ? label : `${label} (optional)`} error={touched && missing ? `${label} is required` : undefined}>
          <Textarea autoFocus maxLength={255} value={text} onChange={(event) => setText(event.target.value)} />
        </Field>
        {error && <p className="text-sm text-rose-600">{error}</p>}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={() => dialogRef.current?.close()} disabled={busy}>
            Back
          </Button>
          <Button type="submit" variant={variant} busy={busy}>
            {confirmLabel}
          </Button>
        </div>
      </form>
    </dialog>
  );
}

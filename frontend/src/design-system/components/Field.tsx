import { forwardRef, useId, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes, type TextareaHTMLAttributes } from 'react';
import { AlertCircle } from 'lucide-react';

interface FieldShellProps {
  id: string;
  label: ReactNode;
  hint?: ReactNode;
  error?: string;
  children: ReactNode;
}

function FieldShell({ id, label, hint, error, children }: FieldShellProps) {
  return (
    <div className="field">
      <label className="field-label" htmlFor={id}>{label}</label>
      {hint && <span className="field-hint" id={`${id}-hint`}>{hint}</span>}
      {children}
      {error && (
        <span className="field-error" id={`${id}-error`} role="alert">
          <AlertCircle size={16} aria-hidden="true" />
          {error}
        </span>
      )}
    </div>
  );
}

function describedBy(id: string, hint?: ReactNode, error?: string) {
  return [hint ? `${id}-hint` : null, error ? `${id}-error` : null].filter(Boolean).join(' ') || undefined;
}

export interface TextFieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label: ReactNode;
  hint?: ReactNode;
  error?: string;
}

/** Label + input + hint + error message, wired together for screen readers. */
export const TextField = forwardRef<HTMLInputElement, TextFieldProps>(function TextField(
  { label, hint, error, id, ...rest },
  ref,
) {
  const auto = useId();
  const fid = id ?? auto;
  return (
    <FieldShell id={fid} label={label} hint={hint} error={error}>
      <input ref={ref} id={fid} className="input" aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(fid, hint, error)} {...rest} />
    </FieldShell>
  );
});

export interface TextAreaFieldProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label: ReactNode;
  hint?: ReactNode;
  error?: string;
}

export function TextAreaField({ label, hint, error, id, ...rest }: TextAreaFieldProps) {
  const auto = useId();
  const fid = id ?? auto;
  return (
    <FieldShell id={fid} label={label} hint={hint} error={error}>
      <textarea id={fid} className="textarea" aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(fid, hint, error)} {...rest} />
    </FieldShell>
  );
}

export interface SelectFieldProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label: ReactNode;
  hint?: ReactNode;
  error?: string;
  options: { value: string; label: string }[];
}

export function SelectField({ label, hint, error, id, options, ...rest }: SelectFieldProps) {
  const auto = useId();
  const fid = id ?? auto;
  return (
    <FieldShell id={fid} label={label} hint={hint} error={error}>
      <select id={fid} className="select" aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(fid, hint, error)} {...rest}>
        {options.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
      </select>
    </FieldShell>
  );
}

export interface CheckboxProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'type'> {
  label: ReactNode;
  error?: string;
}

export function Checkbox({ label, error, id, ...rest }: CheckboxProps) {
  const auto = useId();
  const fid = id ?? auto;
  return (
    <div className="field">
      <label className="checkbox" htmlFor={fid}>
        <input type="checkbox" id={fid} aria-invalid={error ? true : undefined}
          aria-describedby={error ? `${fid}-error` : undefined} {...rest} />
        <span>{label}</span>
      </label>
      {error && (
        <span className="field-error" id={`${fid}-error`} role="alert">
          <AlertCircle size={16} aria-hidden="true" />
          {error}
        </span>
      )}
    </div>
  );
}

export interface ChoiceOption<T extends string> {
  value: T;
  label: ReactNode;
  description?: ReactNode;
}

/** A group of radio buttons styled as chips or cards. Native radios keep it keyboard accessible. */
export function ChoiceGroup<T extends string>({ legend, name, value, onChange, options, variant = 'chip' }: {
  legend: ReactNode;
  name: string;
  value: T | null | undefined;
  onChange: (value: T) => void;
  options: ChoiceOption<T>[];
  variant?: 'chip' | 'card';
}) {
  return (
    <fieldset className="choice-group">
      <legend>{legend}</legend>
      {options.map((o) => (
        <label key={o.value} className={variant === 'card' ? 'choice choice-card' : 'choice'}>
          <input type="radio" name={name} value={o.value} checked={value === o.value} onChange={() => onChange(o.value)} />
          <span style={{ fontWeight: variant === 'card' ? 600 : undefined }}>{o.label}</span>
          {o.description && <span className="muted text-sm">{o.description}</span>}
        </label>
      ))}
    </fieldset>
  );
}

/** Multi-select chips (checkboxes). */
export function ChipMultiSelect({ legend, values, onChange, options, max }: {
  legend: ReactNode;
  values: string[];
  onChange: (values: string[]) => void;
  options: { value: string; label: string }[];
  max?: number;
}) {
  const toggle = (v: string) => {
    if (values.includes(v)) onChange(values.filter((x) => x !== v));
    else if (!max || values.length < max) onChange([...values, v]);
  };
  return (
    <fieldset className="choice-group">
      <legend>{legend}</legend>
      {options.map((o) => (
        <label key={o.value} className="choice">
          <input type="checkbox" checked={values.includes(o.value)} onChange={() => toggle(o.value)} />
          <span>{o.label}</span>
        </label>
      ))}
    </fieldset>
  );
}

import * as RadixSwitch from '@radix-ui/react-switch';
import { useId, type ReactNode } from 'react';

export function Switch({ label, description, checked, onCheckedChange, disabled }: {
  label: ReactNode;
  description?: ReactNode;
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
  disabled?: boolean;
}) {
  const id = useId();
  return (
    <div className="switch-row">
      <div>
        <label htmlFor={id} style={{ fontWeight: 500 }}>{label}</label>
        {description && <div className="muted text-sm" id={`${id}-desc`}>{description}</div>}
      </div>
      <RadixSwitch.Root id={id} className="switch-root" checked={checked} onCheckedChange={onCheckedChange}
        disabled={disabled} aria-describedby={description ? `${id}-desc` : undefined}>
        <RadixSwitch.Thumb className="switch-thumb" />
      </RadixSwitch.Root>
    </div>
  );
}

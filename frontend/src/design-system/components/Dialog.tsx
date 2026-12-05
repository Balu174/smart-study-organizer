import * as RadixDialog from '@radix-ui/react-dialog';
import { X } from 'lucide-react';
import type { ReactNode } from 'react';
import { IconButton } from './Button';

interface OverlayProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: ReactNode;
  description?: ReactNode;
  children: ReactNode;
}

function Body({ title, description, children, className }: Omit<OverlayProps, 'open' | 'onOpenChange'> & { className: string }) {
  return (
    <RadixDialog.Portal>
      <RadixDialog.Overlay className="dialog-overlay" />
      <RadixDialog.Content className={className} aria-describedby={description ? undefined : undefined}>
        <div className="row-between" style={{ alignItems: 'flex-start' }}>
          <RadixDialog.Title className="dialog-title">{title}</RadixDialog.Title>
          <RadixDialog.Close asChild>
            <IconButton aria-label="Close"><X size={20} aria-hidden="true" /></IconButton>
          </RadixDialog.Close>
        </div>
        {description ? (
          <RadixDialog.Description className="muted">{description}</RadixDialog.Description>
        ) : (
          <RadixDialog.Description className="visually-hidden">Dialog</RadixDialog.Description>
        )}
        {children}
      </RadixDialog.Content>
    </RadixDialog.Portal>
  );
}

/** Centred dialog: focus is trapped inside and Escape closes it. */
export function Dialog({ open, onOpenChange, ...rest }: OverlayProps) {
  return (
    <RadixDialog.Root open={open} onOpenChange={onOpenChange}>
      <Body className="dialog-content" {...rest} />
    </RadixDialog.Root>
  );
}

/** Bottom sheet (used on mobile and for side tasks). */
export function Sheet({ open, onOpenChange, ...rest }: OverlayProps) {
  return (
    <RadixDialog.Root open={open} onOpenChange={onOpenChange}>
      <Body className="sheet-content" {...rest} />
    </RadixDialog.Root>
  );
}

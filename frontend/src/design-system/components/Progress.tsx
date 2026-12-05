export function ProgressBar({ value, label, color }: { value: number; label: string; color?: string }) {
  const pct = Math.max(0, Math.min(100, Math.round(value)));
  return (
    <div className="progress" role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={pct}>
      <div className="progress-fill" style={{ width: `${pct}%`, ['--progress-color' as string]: color }} />
    </div>
  );
}

export function Stepper({ steps, current }: { steps: string[]; current: number }) {
  return (
    <ol className="stepper" aria-label="Progress">
      {steps.map((s, i) => (
        <li key={s} data-state={i < current ? 'done' : i === current ? 'current' : 'todo'}
          aria-current={i === current ? 'step' : undefined}>
          <span>
            <span className="visually-hidden">Step {i + 1} of {steps.length}: </span>
            {s}
          </span>
        </li>
      ))}
    </ol>
  );
}

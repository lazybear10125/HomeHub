import { forwardRef, useId } from 'react';
import { AlertCircle, Inbox, Loader2 } from 'lucide-react';

export function buttonVariants({ variant = 'primary', size = 'md', className = '' } = {}) {
  const variants = {
    primary:
      'bg-ocean-primary text-white hover:bg-ocean-primary-strong active:bg-ocean-border border-transparent',
    secondary:
      'bg-white text-ocean-text hover:bg-ocean-surface active:bg-ocean-surface-muted border-ocean-border/25',
    danger: 'bg-semantic-danger text-white hover:bg-red-700 active:bg-red-800 border-transparent',
    success:
      'bg-semantic-success text-white hover:bg-green-700 active:bg-green-800 border-transparent',
    ghost:
      'bg-transparent text-ocean-primary-strong hover:bg-ocean-surface-muted/70 active:bg-ocean-surface-muted border-transparent',
  };
  const sizes = {
    sm: 'px-3 py-2 sm:px-2.5 sm:py-1.5 min-h-[44px] min-w-[44px] sm:min-h-0 sm:min-w-0 text-xs rounded',
    md: 'px-4 py-2 text-sm rounded-lg min-h-[44px] sm:min-h-[38px]',
    lg: 'px-5 py-2.5 text-base rounded-lg min-h-[44px]',
  };
  return `inline-flex items-center justify-center gap-2 whitespace-nowrap border font-medium transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary focus-visible:ring-offset-1 disabled:opacity-50 disabled:cursor-not-allowed ${variants[variant] || variants.primary} ${sizes[size] || sizes.md} ${className}`;
}

export function Button({
  children,
  variant = 'primary',
  size = 'md',
  loading = false,
  className = '',
  disabled,
  type = 'button',
  ...props
}) {
  return (
    <button
      type={type}
      disabled={disabled || loading}
      className={buttonVariants({ variant, size, className })}
      {...props}
    >
      {loading && <Loader2 className="h-4 w-4 animate-spin" />}
      {children}
    </button>
  );
}

export const Input = forwardRef(({ label, error, className = '', id, ...props }, ref) => {
  const autoId = useId();
  const fieldId = id || autoId;
  return (
    <div className="space-y-2">
      {label && (
        <label htmlFor={fieldId} className="block text-sm font-medium text-ocean-text">
          {label}
        </label>
      )}
      <input
        id={fieldId}
        ref={ref}
        className={`w-full rounded-lg border bg-white px-3 py-2 text-base sm:text-sm text-ocean-text placeholder:text-ocean-text/45 transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 disabled:bg-ocean-surface-muted/50 ${
          error ? 'border-semantic-danger' : 'border-ocean-border/25'
        } ${className}`}
        {...props}
      />
      {error && <p className="text-xs text-semantic-danger">{error}</p>}
    </div>
  );
});

export const Select = forwardRef(
  ({ label, error, children, className = '', id, ...props }, ref) => {
    const autoId = useId();
    const fieldId = id || autoId;
    return (
      <div className="space-y-2">
        {label && (
          <label htmlFor={fieldId} className="block text-sm font-medium text-ocean-text">
            {label}
          </label>
        )}
        <select
          id={fieldId}
          ref={ref}
          className={`w-full rounded-lg border bg-white px-3 py-2 text-base sm:text-sm text-ocean-text transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 disabled:bg-ocean-surface-muted/50 ${
            error ? 'border-semantic-danger' : 'border-ocean-border/25'
          } ${className}`}
          {...props}
        >
          {children}
        </select>
        {error && <p className="text-xs text-semantic-danger">{error}</p>}
      </div>
    );
  },
);

export const Textarea = forwardRef(
  ({ label, error, rows = 3, className = '', id, ...props }, ref) => {
    const autoId = useId();
    const fieldId = id || autoId;
    return (
      <div className="space-y-2">
        {label && (
          <label htmlFor={fieldId} className="block text-sm font-medium text-ocean-text">
            {label}
          </label>
        )}
        <textarea
          id={fieldId}
          ref={ref}
          rows={rows}
          className={`w-full rounded-lg border bg-white px-3 py-2 text-base sm:text-sm text-ocean-text placeholder:text-ocean-text/45 transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 ${
            error ? 'border-semantic-danger' : 'border-ocean-border/25'
          } ${className}`}
          {...props}
        />
        {error && <p className="text-xs text-semantic-danger">{error}</p>}
      </div>
    );
  },
);

export function Checkbox({ label, checked, onChange, ...props }) {
  return (
    <label className="inline-flex items-center gap-2 text-sm text-ocean-text cursor-pointer select-none min-h-[24px]">
      <input
        type="checkbox"
        checked={checked}
        onChange={onChange}
        className="h-4 w-4 rounded border-ocean-border/30 text-ocean-primary focus:ring-ocean-primary"
        {...props}
      />
      <span>{label}</span>
    </label>
  );
}

export function RadioGroup({ label, name, value, onChange, options = [] }) {
  return (
    <div className="space-y-2">
      {label && <span className="block text-sm font-medium text-ocean-text">{label}</span>}
      <div className="flex flex-wrap gap-4">
        {options.map((opt) => (
          <label
            key={opt.value}
            className="inline-flex items-center gap-2 text-sm text-ocean-text cursor-pointer min-h-[24px]"
          >
            <input
              type="radio"
              name={name}
              value={opt.value}
              checked={value === opt.value}
              onChange={(e) => onChange(e.target.value)}
              className="h-4 w-4 border-ocean-border/30 text-ocean-primary focus:ring-ocean-primary"
            />
            <span>{opt.label}</span>
          </label>
        ))}
      </div>
    </div>
  );
}

export function Badge({ children, variant = 'neutral', className = '' }) {
  const variants = {
    neutral: 'bg-ocean-surface text-ocean-text/80 border-ocean-border/20',
    primary: 'bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/30',
    info: 'bg-ocean-surface text-ocean-primary border-ocean-accent/35',
    success: 'bg-green-50 text-green-800 border-semantic-success/30',
    warning: 'bg-amber-50 text-amber-800 border-semantic-warning/30',
    danger: 'bg-red-50 text-red-800 border-semantic-danger/30',
  };
  return (
    <span
      className={`inline-flex items-center rounded border px-2 py-0.5 text-xs font-medium whitespace-nowrap ${
        variants[variant] || variants.neutral
      } ${className}`}
    >
      {children}
    </span>
  );
}

export function Card({ title, subtitle, action, children, className = '' }) {
  return (
    <div className={`rounded-lg border border-ocean-border/15 bg-white ${className}`}>
      {(title || action) && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-ocean-border/10 px-6 py-4">
          <div>
            {title && <h3 className="text-base font-semibold text-ocean-text">{title}</h3>}
            {subtitle && <p className="text-xs text-ocean-text/65 mt-0.5">{subtitle}</p>}
          </div>
          {action && <div>{action}</div>}
        </div>
      )}
      <div className="p-6">{children}</div>
    </div>
  );
}

export function StatCard({ label, value, icon: Icon, tone = 'blue', subtext }) {
  const tones = {
    blue: 'bg-ocean-surface-muted text-ocean-primary-strong border-ocean-primary/20',
    emerald: 'bg-green-50 text-semantic-success border-semantic-success/20',
    amber: 'bg-amber-50 text-semantic-warning border-semantic-warning/20',
    rose: 'bg-red-50 text-semantic-danger border-semantic-danger/20',
    slate: 'bg-ocean-surface text-ocean-border border-ocean-border/15',
  };
  return (
    <div className="rounded-lg border border-ocean-border/15 bg-white p-5 flex items-start justify-between gap-4">
      <div className="min-w-0 flex-1">
        <p className="text-xs font-medium uppercase text-ocean-text/65">{label}</p>
        <p
          className="mt-2 text-lg xl:text-xl font-semibold text-ocean-text leading-snug break-words"
          title={value != null ? String(value) : undefined}
        >
          {value}
        </p>
        {subtext && <p className="mt-1 text-xs text-ocean-text/65">{subtext}</p>}
      </div>
      {Icon && (
        <div className={`rounded-lg border p-2.5 shrink-0 ${tones[tone] || tones.blue}`}>
          <Icon className="h-5 w-5" />
        </div>
      )}
    </div>
  );
}

export function LoadingState({ message = 'Đang tải dữ liệu...' }) {
  return (
    <div className="flex flex-col items-center justify-center py-12 text-ocean-text/70">
      <Loader2 className="h-7 w-7 animate-spin text-ocean-primary mb-2" />
      <p className="text-sm">{message}</p>
    </div>
  );
}

export function EmptyState({
  title = 'Không có dữ liệu',
  description = 'Chưa có bản ghi nào phù hợp.',
}) {
  return (
    <div className="flex flex-col items-center justify-center py-12 text-center text-ocean-text/70">
      <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface p-3 mb-3">
        <Inbox className="h-6 w-6 text-ocean-primary" />
      </div>
      <p className="text-sm font-medium text-ocean-text">{title}</p>
      <p className="text-xs text-ocean-text/65 mt-1">{description}</p>
    </div>
  );
}

export function ErrorState({ message = 'Không thể tải dữ liệu', onRetry }) {
  return (
    <div className="flex flex-col items-center justify-center py-10 text-center">
      <div className="rounded-lg border border-semantic-danger/25 bg-red-50 p-3 mb-3">
        <AlertCircle className="h-6 w-6 text-semantic-danger" />
      </div>
      <p className="text-sm font-medium text-semantic-danger">{message}</p>
      {onRetry && (
        <Button variant="secondary" size="sm" className="mt-3" onClick={onRetry}>
          Thử lại
        </Button>
      )}
    </div>
  );
}

/**
 * index component/module.
 * Props are declared by the component types in this module.
 * API integration: no direct HTTP calls are made in this module.
 */
 import React, { useId, useState } from 'react';

// 1. BUTTON
interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: 'primary' | 'secondary' | 'destructive' | 'invite' | 'accent';
  isLoading?: boolean;
  loadingText?: string;
}

export const Button: React.FC<ButtonProps> = ({
  variant = 'primary',
  isLoading = false,
  loadingText = 'Verifying...',
  disabled,
  children,
  className = '',
  ...props
}) => {
  const base =
    'inline-flex items-center justify-center gap-2 h-[45px] px-5 rounded-input font-medium text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-link focus:ring-offset-1 cursor-pointer';

  const variants = {
    primary: 'bg-primary text-white hover:bg-primaryHover',
    accent: 'bg-accent text-primary hover:bg-accentHover',
    secondary: 'bg-surface text-text border border-border hover:bg-canvas',
    destructive: 'bg-error text-white hover:bg-[#993232]',
    invite: 'bg-activeSurface text-link border border-link/30 hover:bg-link/10',
  };

  const disabledStyle = 'bg-disabled text-muted border-border cursor-not-allowed pointer-events-none';

  return (
    <button
      disabled={disabled || isLoading}
      className={`${base} ${disabled || isLoading ? disabledStyle : variants[variant]} ${className}`}
      {...props}
    >
      {isLoading ? <span>⏳ {loadingText}</span> : children}
    </button>
  );
};

// 2. INPUT
interface InputProps extends React.InputHTMLAttributes<HTMLInputElement> {
  label: string;
  labelClassName?: string;
  helperText?: string;
  error?: string;
}

export const Input = React.forwardRef<HTMLInputElement, InputProps>(({
  label,
  labelClassName = '',
  helperText,
  error,
  disabled,
  className = '',
  type,
  ...props
}, ref) => {
  const id = useId();
  const helperId = `${id}-helper`;
  const errorId = `${id}-error`;
  const [showPassword, setShowPassword] = useState(false);
  const isPassword = type === 'password';

  return (
    <div className="flex flex-col gap-1.5 w-full">
      <label htmlFor={id} className={`text-sm font-medium text-text ${labelClassName}`}>
        {label}
      </label>
      <div className={isPassword ? 'relative w-full' : undefined}>
        <input
          ref={ref}
          id={id}
          type={isPassword ? (showPassword ? 'text' : 'password') : type}
          disabled={disabled}
          aria-invalid={!!error}
          aria-describedby={error ? errorId : helperText ? helperId : undefined}
          className={`h-[45px] w-full px-3.5 rounded-input border text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-link ${
            disabled
              ? 'bg-disabled text-muted border-border cursor-not-allowed'
              : error
              ? 'bg-surface text-text border-error focus:ring-error'
              : 'bg-surface text-text border-border'
          } ${isPassword ? 'pr-10' : ''} ${className}`}
          {...props}
        />
        {isPassword && (
          <button
            type="button"
            onClick={() => setShowPassword((visible) => !visible)}
            aria-label={showPassword ? 'Hide password' : 'Show password'}
            aria-pressed={showPassword}
            className="absolute right-3 top-1/2 -translate-y-1/2 text-[#64748B] hover:text-[#062356] focus:outline-none"
          >
            {showPassword ? (
              <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" className="h-5 w-5">
                <path d="M3 3l18 18" />
                <path d="M10.58 10.58a2 2 0 002.83 2.83" />
                <path d="M9.88 4.24A10.94 10.94 0 0112 4c5.52 0 9.27 4.11 10 6-.29.76-.86 1.7-1.68 2.61" />
                <path d="M6.61 6.61C4.62 7.86 3.18 9.45 2 10c.73 1.89 4.48 6 10 6a9.77 9.77 0 003.39-.61" />
              </svg>
            ) : (
              <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" className="h-5 w-5">
                <path d="M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6S2 12 2 12z" />
                <circle cx="12" cy="12" r="3" />
              </svg>
            )}
          </button>
        )}
      </div>
      {error ? (
        <p id={errorId} role="alert" className="text-xs text-error font-medium">
          ✕ {error}
        </p>
      ) : helperText ? (
        <p id={helperId} className="text-xs text-muted">
          {helperText}
        </p>
      ) : null}
    </div>
  );
});
Input.displayName = 'Input';

// 3. BADGE
interface BadgeProps {
  status: 'success' | 'warning' | 'error' | 'neutral';
  label: string;
}

export const Badge: React.FC<BadgeProps> = ({ status, label }) => {
  const styles = {
    success: 'bg-success-tint text-success border-success/20',
    warning: 'bg-warning-tint text-warning border-warning/20',
    error: 'bg-error-tint text-error border-error/20',
    neutral: 'bg-activeSurface text-primary border-primary/20',
  };

  const icons = {
    success: '✓',
    warning: '⚠',
    error: '✕',
    neutral: 'ℹ',
  };

  return (
    <span className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold border ${styles[status]}`}>
      <span>{icons[status]}</span>
      <span>{label}</span>
    </span>
  );
};

// 4. METRIC CARD
interface MetricCardProps {
  label: string;
  value: string | number;
  context?: string;
}

export const MetricCard: React.FC<MetricCardProps> = ({ label, value, context }) => (
  <div className="bg-surface border border-border border-t-4 border-t-primary rounded-card p-5 flex flex-col gap-1">
    <span className="text-xs font-medium uppercase tracking-wider text-muted">{label}</span>
    <span className="text-2xl font-bold text-text mt-1">{value}</span>
    {context && <span className="text-xs text-muted mt-1">{context}</span>}
  </div>
);

// 5. DATA TABLE
interface DataTableProps {
  headers: string[];
  children: React.ReactNode;
}

export const DataTable: React.FC<DataTableProps> = ({ headers, children }) => (
  <div className="w-full overflow-x-auto bg-surface border border-border rounded-card">
    <table className="w-full text-left border-collapse min-w-[600px]">
      <thead>
        <tr className="border-b border-border bg-canvas/60">
          {headers.map((header, idx) => (
            <th key={idx} className="py-3.5 px-4 text-xs font-semibold text-muted uppercase tracking-wider">
              {header}
            </th>
          ))}
        </tr>
      </thead>
      <tbody className="divide-y divide-border text-sm text-text">{children}</tbody>
    </table>
  </div>
);

// 6. DIALOG
interface DialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: string;
  description?: string;
  children: React.ReactNode;
  className?: string;
}

export const Dialog: React.FC<DialogProps> = ({ open, onOpenChange, title, description, children, className = '' }) => {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="fixed inset-0 bg-sidebar/50" onClick={() => onOpenChange(false)} />
      <div role="dialog" aria-modal="true" className={`relative bg-surface border border-border rounded-card p-6 shadow-xl z-10 overflow-x-hidden ${className || 'w-full max-w-lg'}`}>
        <div className="flex items-start justify-between gap-4">
          <div>
            <h2 className="text-lg font-semibold text-text">{title}</h2>
            {description && <p className="text-sm text-muted mt-1">{description}</p>}
          </div>
          <button
            onClick={() => onOpenChange(false)}
            className="p-1.5 rounded-input text-muted hover:bg-canvas hover:text-text"
            aria-label="Close"
          >
            ✕
          </button>
        </div>
        <div className="mt-5">{children}</div>
      </div>
    </div>
  );
};

// 7. CALLOUT
interface CalloutProps {
  variant?: 'info' | 'warning' | 'error' | 'success';
  title: string;
  children: React.ReactNode;
}

export const Callout: React.FC<CalloutProps> = ({ variant = 'info', title, children }) => {
  const styles = {
    info: 'bg-activeSurface border-link/30 text-text',
    warning: 'bg-warning-tint border-warning/30 text-warning',
    error: 'bg-error-tint border-error/30 text-error',
    success: 'bg-success-tint border-success/30 text-success',
  };

  return (
    <div className={`p-4 rounded-card border flex gap-3 items-start ${styles[variant]}`}>
      <span className="font-bold">ℹ</span>
      <div className="text-sm">
        <p className="font-semibold">{title}</p>
        <div className="mt-1 opacity-90">{children}</div>
      </div>
    </div>
  );
};

// 8. FEEDBACK
interface FeedbackProps {
  type: 'success' | 'error';
  message: string;
}

export const Feedback: React.FC<FeedbackProps> = ({ type, message }) => (
  <div
    role={type === 'error' ? 'alert' : 'status'}
    aria-live="polite"
    className={`p-3.5 rounded-input border flex items-center gap-2.5 text-sm font-medium ${
      type === 'error' ? 'bg-error-tint border-error/30 text-error' : 'bg-success-tint border-success/30 text-success'
    }`}
  >
    <span>{type === 'error' ? '✕' : '✓'}</span>
    <span>{message}</span>
  </div>
);

// 9. EMPTY STATE
interface EmptyStateProps {
  title: string;
  description: string;
  action?: React.ReactNode;
}

export const EmptyState: React.FC<EmptyStateProps> = ({ title, description, action }) => (
  <div className="bg-surface border border-border rounded-card p-10 text-center flex flex-col items-center justify-center">
    <div className="w-12 h-12 rounded-full bg-activeSurface text-primary flex items-center justify-center mb-3 font-bold">
      📄
    </div>
    <h3 className="text-base font-semibold text-text">{title}</h3>
    <p className="text-sm text-muted max-w-sm mt-1">{description}</p>
    {action && <div className="mt-5">{action}</div>}
  </div>
);

// 10. NAV ITEM
interface NavItemProps {
  icon?: React.ReactNode;
  label: string;
  active?: boolean;
  onClick?: () => void;
}

export const NavItem: React.FC<NavItemProps> = ({ icon, label, active, onClick }) => (
  <button
    onClick={onClick}
    className={`w-full flex items-center gap-3 px-3.5 h-[44px] rounded-input text-sm font-medium transition-colors text-left cursor-pointer ${
      active ? 'border-l-4 border-[#FACC15] bg-white/10 text-white font-semibold' : 'text-white/75 hover:bg-white/10 hover:text-white'
    }`}
  >
    {icon && <span className="w-4 h-4 shrink-0">{icon}</span>}
    <span className="truncate">{label}</span>
  </button>
);

// 11. LOGO
export const Logo: React.FC = () => (
  <div className="flex items-center gap-2.5 px-2">
    <img src="/olgax-logo.png" alt="Olgax Logo" className="w-8 h-8 object-contain rounded-input" />
    <div className="flex flex-col">
      <span className="text-white font-bold text-base leading-none tracking-tight">OLGAX</span>
      <span className="text-white/60 text-[11px] font-medium tracking-wider uppercase mt-0.5">Invoice</span>
    </div>
  </div>
);

// 12. SECTION HEADING
interface SectionHeadingProps {
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
}

export const SectionHeading: React.FC<SectionHeadingProps> = ({ title, subtitle, action }) => (
  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-border">
    <div>
      <h1 className="text-xl font-bold text-text">{title}</h1>
      {subtitle && <p className="text-sm text-muted mt-0.5">{subtitle}</p>}
    </div>
    {action && <div>{action}</div>}
  </div>
);

// 13. SKELETON
export const Skeleton: React.FC<{ className?: string }> = ({ className = 'h-6 w-full' }) => (
  <div className={`animate-pulse bg-disabled rounded-input ${className}`} />
);

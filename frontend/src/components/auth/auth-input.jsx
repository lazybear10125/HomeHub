import { forwardRef, useState } from "react";
import { Eye, EyeOff } from "lucide-react";

export const AuthInput = forwardRef(function AuthInput(
  {
    id,
    label,
    required = false,
    icon: Icon,
    error,
    type = "text",
    allowPasswordToggle = false,
    className = "",
    ...props
  },
  ref,
) {
  const [showPassword, setShowPassword] = useState(false);
  const inputType = allowPasswordToggle
    ? showPassword
      ? "text"
      : "password"
    : type;

  return (
    <div className="space-y-2">
      {label && (
        <label
          htmlFor={id}
          className="block text-sm font-medium text-ocean-text"
        >
          {label}
          {required && (
            <span className="text-semantic-danger ml-0.5" aria-hidden="true">
              *
            </span>
          )}
        </label>
      )}
      <div className="relative">
        {Icon && (
          <Icon className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-ocean-text/45" />
        )}
        <input
          ref={ref}
          id={id}
          type={inputType}
          aria-invalid={Boolean(error)}
          className={`w-full rounded-lg border bg-white ${
            Icon ? "pl-10" : "pl-3.5"
          } ${
            allowPasswordToggle ? "pr-11" : "pr-3.5"
          } py-2.5 text-sm text-ocean-text placeholder:text-ocean-text/45 transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 ${
            error
              ? "border-semantic-danger"
              : "border-ocean-border/25 hover:border-ocean-border/45"
          } ${className}`}
          {...props}
        />
        {allowPasswordToggle && (
          <button
            type="button"
            onClick={() => setShowPassword((prev) => !prev)}
            aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
            className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded p-1.5 text-ocean-text/55 hover:bg-ocean-surface hover:text-ocean-primary-strong focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary transition-colors duration-fast"
          >
            {showPassword ? (
              <EyeOff className="h-4 w-4" />
            ) : (
              <Eye className="h-4 w-4" />
            )}
          </button>
        )}
      </div>
      {error && (
        <p role="alert" className="text-xs text-semantic-danger">
          {error}
        </p>
      )}
    </div>
  );
});

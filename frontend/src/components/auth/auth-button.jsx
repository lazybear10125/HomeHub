import { Button } from "../ui";

export function AuthButton({
  icon: Icon,
  loading = false,
  loadingText,
  children,
  className = "",
  ...props
}) {
  return (
    <Button
      type="submit"
      size="md"
      loading={loading}
      className={`w-full h-11 font-semibold shadow-sm ${className}`}
      {...props}
    >
      {!loading && Icon && <Icon className="h-4 w-4" />}
      <span>{loading && loadingText ? loadingText : children}</span>
    </Button>
  );
}

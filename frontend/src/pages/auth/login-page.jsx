import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link, useNavigate } from "react-router-dom";
import { KeyRound, Lock, LogIn, User } from "lucide-react";
import { loginSchema } from "../../schemas/forms";
import { useAuth, getHomePathForUser } from "../../contexts/auth-context";
import { authAlert, authToast, mapAuthApiError } from "../../utils/swal";
import { DEMO_ACCOUNTS } from "../../constants/demo-accounts";
import { Checkbox } from "../../components/ui";
import { AuthLayout } from "../../components/auth/auth-layout";
import { AuthInput } from "../../components/auth/auth-input";
import { AuthButton } from "../../components/auth/auth-button";
import { LoginShowcase } from "../../components/auth/login-showcase";

const REMEMBER_USERNAME_KEY = "bc_remembered_username";

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();

  const savedUsername =
    typeof window !== "undefined"
      ? window.localStorage.getItem(REMEMBER_USERNAME_KEY) || ""
      : "";
  const [rememberMe, setRememberMe] = useState(Boolean(savedUsername));

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: savedUsername, password: "" },
  });

  const handleSelectDemoAccount = (account) => {
    setValue("username", account.username, { shouldValidate: true, shouldDirty: true });
    setValue("password", account.password, { shouldValidate: true, shouldDirty: true });
  };

  const onSubmit = async (values) => {
    try {
      const user = await login(values);
      if (typeof window !== "undefined") {
        if (rememberMe) {
          window.localStorage.setItem(
            REMEMBER_USERNAME_KEY,
            values.username.trim(),
          );
        } else {
          window.localStorage.removeItem(REMEMBER_USERNAME_KEY);
        }
      }
      authToast.success(`Đăng nhập thành công! Chào mừng ${user.fullName}`);
      navigate(getHomePathForUser(user), { replace: true });
    } catch (err) {
      await authAlert.error({
        title: "Đăng nhập thất bại",
        text: mapAuthApiError(err, "Email hoặc mật khẩu không chính xác"),
      });
    }
  };

  return (
    <AuthLayout
      showcase={<LoginShowcase />}
      title="Đăng nhập"
      subtitle="Truy cập cổng quản trị, nghiệp vụ và dịch vụ cư dân."
      footer={
        <div className="border-t border-ocean-border/10 pt-5 space-y-2.5 text-center text-xs text-ocean-text/60">
          <p>Cần hỗ trợ tài khoản? Vui lòng liên hệ Ban quản lý tòa nhà.</p>
          <p>
            Bạn chưa có tài khoản?{" "}
            <Link
              to="/register"
              className="text-ocean-primary font-semibold hover:text-ocean-primary-strong hover:underline transition-colors duration-fast"
            >
              Đăng ký ngay
            </Link>
          </p>
        </div>
      }
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        <AuthInput
          id="login-username"
          label="Email hoặc tên đăng nhập"
          icon={User}
          type="text"
          autoComplete="username"
          placeholder="Nhập email hoặc tên đăng nhập"
          error={errors.username?.message}
          {...register("username")}
        />

        <AuthInput
          id="login-password"
          label="Mật khẩu"
          icon={Lock}
          allowPasswordToggle
          autoComplete="current-password"
          placeholder="Nhập mật khẩu"
          error={errors.password?.message}
          {...register("password")}
        />

        <div className="flex items-center justify-between gap-2 pt-0.5">
          <Checkbox
            label="Ghi nhớ đăng nhập"
            checked={rememberMe}
            onChange={(e) => setRememberMe(e.target.checked)}
          />
          <Link
            to="/forgot-password"
            className="text-xs font-medium text-ocean-primary hover:text-ocean-primary-strong hover:underline transition-colors duration-fast"
          >
            Quên mật khẩu?
          </Link>
        </div>

        <AuthButton
          icon={LogIn}
          loading={isSubmitting}
          loadingText="Đang đăng nhập..."
          className="mt-1"
        >
          Đăng nhập
        </AuthButton>
      </form>

      <div className="mt-5 rounded-xl border border-ocean-border/15 bg-ocean-surface/70 p-3.5">
        <div className="flex items-center justify-between gap-2 mb-2.5">
          <div className="flex items-center gap-1.5 text-xs font-semibold text-ocean-text">
            <KeyRound className="h-3.5 w-3.5 text-ocean-primary" />
            <span>Tài khoản trải nghiệm nhanh</span>
          </div>
          <span className="text-[11px] font-medium text-ocean-text/65">
            Mật khẩu: <code className="rounded bg-white px-1.5 py-0.5 font-semibold text-ocean-primary-strong border border-ocean-border/15">{DEMO_ACCOUNTS[0]?.password}</code>
          </span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-1.5">
          {DEMO_ACCOUNTS.map((account) => (
            <button
              key={account.username}
              type="button"
              onClick={() => handleSelectDemoAccount(account)}
              className="flex items-center justify-between gap-2 rounded-lg border border-ocean-border/15 bg-white px-2.5 py-1.5 text-left text-xs hover:border-ocean-primary/45 hover:bg-ocean-surface-muted/60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary transition-colors duration-fast"
            >
              <span className="font-semibold text-ocean-text truncate">
                {account.username}
              </span>
              <span className="shrink-0 rounded bg-ocean-surface px-1.5 py-0.5 text-[10px] font-medium text-ocean-primary-strong">
                {account.role}
              </span>
            </button>
          ))}
        </div>
      </div>
    </AuthLayout>
  );
}

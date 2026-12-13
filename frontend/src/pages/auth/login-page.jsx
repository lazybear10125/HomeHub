import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link, useNavigate } from "react-router-dom";
import { Lock, LogIn, User } from "lucide-react";
import { loginSchema } from "../../schemas/forms";
import { useAuth, getHomePathForUser } from "../../contexts/auth-context";
import { appPreferences } from "../../platform";
import { authAlert, authToast, mapAuthApiError } from "../../utils/swal";
import { Checkbox } from "../../components/ui";
import { AuthLayout } from "../../components/auth/auth-layout";
import { AuthInput } from "../../components/auth/auth-input";
import { AuthButton } from "../../components/auth/auth-button";
import { LoginShowcase } from "../../components/auth/login-showcase";

const REMEMBER_USERNAME_KEY = "bc_remembered_username";

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();

  const [rememberMe, setRememberMe] = useState(false);

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: "", password: "" },
  });

  useEffect(() => {
    let active = true;
    appPreferences.get(REMEMBER_USERNAME_KEY).then((saved) => {
      if (active && saved) {
        setValue("username", saved);
        setRememberMe(true);
      }
    });
    return () => {
      active = false;
    };
  }, [setValue]);

  const onSubmit = async (values) => {
    try {
      const user = await login(values);
      if (rememberMe) {
        await appPreferences.set(REMEMBER_USERNAME_KEY, values.username.trim());
      } else {
        await appPreferences.remove(REMEMBER_USERNAME_KEY);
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
      // subtitle="Truy cập cổng quản trị, nghiệp vụ và dịch vụ cư dân."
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
    </AuthLayout>
  );
}

import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { AlertCircle, Eye, EyeOff, Lock, LogIn, User } from 'lucide-react';
import { loginSchema } from '../../schemas/forms';
import { useAuth, getHomePathForUser } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';
import { extractApiError } from '../../utils/formatters';
import { Button, Checkbox } from '../../components/ui';
import { HomeHubLogo } from '../../components/HomeHubLogo';
import { LoginShowcase } from '../../components/auth/LoginShowcase';

const REMEMBER_USERNAME_KEY = 'bc_remembered_username';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const [serverError, setServerError] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  const savedUsername =
    typeof window !== 'undefined' ? window.localStorage.getItem(REMEMBER_USERNAME_KEY) || '' : '';
  const [rememberMe, setRememberMe] = useState(Boolean(savedUsername));

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: savedUsername, password: '' },
  });

  const onSubmit = async (values) => {
    setServerError('');
    try {
      const user = await login(values);
      if (typeof window !== 'undefined') {
        if (rememberMe) {
          window.localStorage.setItem(REMEMBER_USERNAME_KEY, values.username.trim());
        } else {
          window.localStorage.removeItem(REMEMBER_USERNAME_KEY);
        }
      }
      toast.success(`Chào mừng ${user.fullName}`);
      navigate(getHomePathForUser(user), { replace: true });
    } catch (err) {
      setServerError(extractApiError(err, 'Đăng nhập thất bại'));
    }
  };

  return (
    <div className="min-h-screen bg-ocean-surface flex items-center justify-center p-4 sm:p-6 lg:p-8">
      <div className="w-full max-w-5xl rounded-2xl bg-white border border-ocean-border/15 shadow-sm overflow-hidden grid grid-cols-1 lg:grid-cols-12">
        <LoginShowcase />

        <section className="lg:col-span-6 p-6 sm:p-10 lg:p-12 flex flex-col justify-center bg-white">
          <div className="w-full max-w-md mx-auto">
            <div className="flex items-center gap-3 mb-8">
              <HomeHubLogo size={44} />
              <div>
                <div className="text-base font-semibold text-ocean-text">HomeHub · BuildingCare</div>
                <div className="text-xs text-ocean-text/65">Hệ thống quản lý chung cư</div>
              </div>
            </div>

            <div className="mb-6">
              <h1 className="text-2xl font-semibold text-ocean-text tracking-tight">Đăng nhập</h1>
              <p className="text-sm text-ocean-text/70 mt-1.5">
                Truy cập cổng quản trị, nghiệp vụ và dịch vụ cư dân.
              </p>
            </div>

            {serverError && (
              <div
                role="alert"
                className="mb-5 flex items-start gap-2.5 rounded-lg border border-semantic-danger/30 bg-red-50 px-3.5 py-3 text-sm text-semantic-danger"
              >
                <AlertCircle className="h-4 w-4 mt-0.5 shrink-0" />
                <span>{serverError}</span>
              </div>
            )}

            <form onSubmit={handleSubmit(onSubmit)} className="space-y-5" noValidate>
              <div className="space-y-2">
                <label htmlFor="login-username" className="block text-sm font-medium text-ocean-text">
                  Email hoặc tên đăng nhập
                </label>
                <div className="relative">
                  <User className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-ocean-text/45" />
                  <input
                    id="login-username"
                    type="text"
                    autoComplete="username"
                    placeholder="Nhập email hoặc tên đăng nhập"
                    aria-invalid={Boolean(errors.username)}
                    className={`w-full rounded-lg border bg-white pl-10 pr-3.5 py-2.5 text-sm text-ocean-text placeholder:text-ocean-text/45 transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 ${
                      errors.username ? 'border-semantic-danger' : 'border-ocean-border/25'
                    }`}
                    {...register('username')}
                  />
                </div>
                {errors.username && (
                  <p className="text-xs text-semantic-danger">{errors.username.message}</p>
                )}
              </div>

              <div className="space-y-2">
                <label htmlFor="login-password" className="block text-sm font-medium text-ocean-text">
                  Mật khẩu
                </label>
                <div className="relative">
                  <Lock className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-ocean-text/45" />
                  <input
                    id="login-password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    placeholder="Nhập mật khẩu"
                    aria-invalid={Boolean(errors.password)}
                    className={`w-full rounded-lg border bg-white pl-10 pr-11 py-2.5 text-sm text-ocean-text placeholder:text-ocean-text/45 transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 ${
                      errors.password ? 'border-semantic-danger' : 'border-ocean-border/25'
                    }`}
                    {...register('password')}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded p-1.5 text-ocean-text/55 hover:bg-ocean-surface hover:text-ocean-primary-strong focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary transition-colors duration-fast"
                  >
                    {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
                {errors.password && (
                  <p className="text-xs text-semantic-danger">{errors.password.message}</p>
                )}
              </div>

              <div className="flex items-center justify-between">
                <Checkbox
                  label="Ghi nhớ đăng nhập"
                  checked={rememberMe}
                  onChange={(e) => setRememberMe(e.target.checked)}
                />
              </div>

              <Button
                type="submit"
                size="md"
                loading={isSubmitting}
                className="w-full h-11 font-semibold shadow-sm"
              >
                {!isSubmitting && <LogIn className="h-4 w-4" />}
                <span>{isSubmitting ? 'Đang đăng nhập...' : 'Đăng nhập'}</span>
              </Button>
            </form>

            <p className="mt-8 border-t border-ocean-border/10 pt-5 text-center text-xs text-ocean-text/60">
              Cần hỗ trợ tài khoản? Vui lòng liên hệ Ban quản lý tòa nhà.
            </p>
          </div>
        </section>
      </div>
    </div>
  );
}

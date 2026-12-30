import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { AlertTriangle, ArrowLeft, CheckCircle2, Lock, ShieldCheck } from 'lucide-react';
import { resetPasswordSchema } from '../../schemas/forms';
import { authApi } from '../../services/endpoints';
import { authAlert, mapAuthApiError } from '../../utils/swal';
import { buttonVariants } from '../../components/ui';
import { AuthLayout } from '../../components/auth/auth-layout';
import { AuthInput } from '../../components/auth/auth-input';
import { AuthButton } from '../../components/auth/auth-button';
import { LoginShowcase } from '../../components/auth/login-showcase';

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const token = searchParams.get('token')?.trim() || '';
  const [tokenError, setTokenError] = useState('');

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { newPassword: '', confirmPassword: '' },
  });

  const onSubmit = async (values) => {
    if (!token) return;

    const confirmed = await authAlert.confirm({
      title: 'Xác nhận đổi mật khẩu?',
      text: 'Sau khi đổi mật khẩu, các phiên đăng nhập hiện tại sẽ được đăng xuất để đảm bảo an toàn.',
      confirmButtonText: 'Đặt lại mật khẩu',
      cancelButtonText: 'Kiểm tra lại',
    });
    if (!confirmed) return;

    try {
      await authApi.resetPassword({
        token,
        newPassword: values.newPassword,
        confirmPassword: values.confirmPassword,
      });
      await authAlert.success({
        title: 'Đổi mật khẩu thành công',
        text: 'Mật khẩu mới của bạn đã được cập nhật. Vui lòng đăng nhập lại.',
        confirmButtonText: 'Đăng nhập ngay',
      });
      navigate('/login', { replace: true });
    } catch (err) {
      const message = mapAuthApiError(err, 'Không thể đặt lại mật khẩu. Vui lòng thử lại.');
      if (err?.response?.status === 400) {
        setTokenError(message);
      }
      await authAlert.error({
        title: 'Đặt lại mật khẩu thất bại',
        text: message,
      });
    }
  };

  return (
    <AuthLayout
      showcase={<LoginShowcase />}
      headerIcon={ShieldCheck}
      title="Đặt lại mật khẩu"
      subtitle="Thiết lập mật khẩu mới để bảo vệ tài khoản BuildingCare của bạn."
      footer={
        <div className="border-t border-ocean-border/10 pt-5 text-center">
          <Link
            to="/login"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ocean-primary hover:text-ocean-primary-strong hover:underline transition-colors duration-fast"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>Quay lại đăng nhập</span>
          </Link>
        </div>
      }
    >
      {!token || tokenError ? (
        <div className="space-y-5">
          <div
            role="alert"
            className="rounded-xl border border-semantic-danger/25 bg-red-50/70 p-4 text-sm text-ocean-text space-y-2"
          >
            <div className="flex items-center gap-2 font-semibold text-semantic-danger">
              <AlertTriangle className="h-4 w-4 shrink-0" />
              <span>Liên kết đặt lại mật khẩu không hợp lệ</span>
            </div>
            <p className="text-xs text-ocean-text/80 leading-relaxed">
              {tokenError ||
                'Liên kết đặt lại mật khẩu bị thiếu, không hợp lệ hoặc đã hết hạn sử dụng. Vui lòng gửi lại yêu cầu mới.'}
            </p>
          </div>

          <div className="flex flex-col sm:flex-row gap-2.5">
            <Link
              to="/forgot-password"
              className={buttonVariants({
                size: 'md',
                className: 'flex-1 w-full h-11 font-semibold',
              })}
            >
              Gửi yêu cầu mới
            </Link>
            <Link
              to="/login"
              className={buttonVariants({
                variant: 'secondary',
                size: 'md',
                className: 'sm:w-auto w-full h-11',
              })}
            >
              Đăng nhập
            </Link>
          </div>
        </div>
      ) : (
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="space-y-1">
            <AuthInput
              id="reset-new-password"
              label="Mật khẩu mới"
              required
              icon={Lock}
              allowPasswordToggle
              autoComplete="new-password"
              placeholder="Nhập mật khẩu mới"
              error={errors.newPassword?.message}
              {...register('newPassword')}
            />
            {!errors.newPassword && (
              <p className="text-[11px] text-ocean-text/55">
                Tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và chữ số.
              </p>
            )}
          </div>

          <AuthInput
            id="reset-confirm-password"
            label="Xác nhận mật khẩu mới"
            required
            icon={Lock}
            allowPasswordToggle
            autoComplete="new-password"
            placeholder="Nhập lại mật khẩu mới"
            error={errors.confirmPassword?.message}
            {...register('confirmPassword')}
          />

          <AuthButton
            icon={CheckCircle2}
            loading={isSubmitting}
            loadingText="Đang cập nhật mật khẩu..."
            className="mt-1"
          >
            Xác nhận đổi mật khẩu
          </AuthButton>
        </form>
      )}
    </AuthLayout>
  );
}

import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { authApi } from '../../services/endpoints';
import { changePasswordSchema } from '../../schemas/forms';
import { extractApiError, ROLE_LABELS } from '../../utils/formatters';
import { Badge, Button, Card, Input } from '../../components/ui';

export function ProfilePage() {
  const { user, logout } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(changePasswordSchema),
  });

  const onChangePassword = async (values) => {
    try {
      await authApi.changePassword({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
      });
      toast.success('Đổi mật khẩu thành công. Vui lòng đăng nhập lại');
      reset();
      await logout();
      navigate('/login', { replace: true });
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6 max-w-3xl">
      <div>
        <h1 className="text-2xl font-semibold text-ocean-text">Hồ sơ cá nhân</h1>
        <p className="text-sm text-ocean-text/65 mt-1">Thông tin tài khoản và bảo mật đăng nhập</p>
      </div>

      <Card title="Thông tin tài khoản">
        <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
          <div>
            <dt className="text-ocean-text/65">Tên đăng nhập</dt>
            <dd className="font-semibold text-ocean-text mt-0.5">{user?.username}</dd>
          </div>
          <div>
            <dt className="text-ocean-text/65">Họ và tên</dt>
            <dd className="font-semibold text-ocean-text mt-0.5">{user?.fullName}</dd>
          </div>
          <div>
            <dt className="text-ocean-text/65">Email</dt>
            <dd className="font-medium text-ocean-text mt-0.5">{user?.email || '—'}</dd>
          </div>
          <div>
            <dt className="text-ocean-text/65">Số điện thoại</dt>
            <dd className="font-medium text-ocean-text mt-0.5">{user?.phone || '—'}</dd>
          </div>
          <div className="sm:col-span-2">
            <dt className="text-ocean-text/65">Vai trò</dt>
            <dd className="mt-1 flex flex-wrap gap-2">
              {(user?.roles || []).map((r) => (
                <Badge key={r} variant="primary">
                  {ROLE_LABELS[r] || r}
                </Badge>
              ))}
            </dd>
          </div>
        </dl>
      </Card>

      <Card title="Đổi mật khẩu">
        <form onSubmit={handleSubmit(onChangePassword)} className="space-y-4 max-w-md">
          <Input
            label="Mật khẩu hiện tại"
            type="password"
            error={errors.currentPassword?.message}
            {...register('currentPassword')}
          />
          <Input
            label="Mật khẩu mới"
            type="password"
            error={errors.newPassword?.message}
            {...register('newPassword')}
          />
          <Input
            label="Xác nhận mật khẩu mới"
            type="password"
            error={errors.confirmPassword?.message}
            {...register('confirmPassword')}
          />
          <Button type="submit" loading={isSubmitting}>
            Cập nhật mật khẩu
          </Button>
        </form>
      </Card>
    </div>
  );
}

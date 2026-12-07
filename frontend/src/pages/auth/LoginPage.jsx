import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { Building2 } from 'lucide-react';
import { loginSchema } from '../../schemas/forms';
import { useAuth, getHomePathForUser } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';
import { extractApiError } from '../../utils/formatters';
import { Button, Input } from '../../components/ui';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const [serverError, setServerError] = useState('');

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: '', password: '' },
  });

  const onSubmit = async (values) => {
    setServerError('');
    try {
      const user = await login(values);
      toast.success(`Chào mừng ${user.fullName}`);
      navigate(getHomePathForUser(user), { replace: true });
    } catch (err) {
      setServerError(extractApiError(err, 'Đăng nhập thất bại'));
    }
  };

  return (
    <div className="min-h-screen bg-slate-100 flex items-center justify-center p-4">
      <div className="w-full max-w-md rounded-2xl bg-white border border-slate-200 shadow-sm p-8">
        <div className="flex flex-col items-center text-center mb-6">
          <div className="h-12 w-12 rounded-xl bg-blue-600 text-white flex items-center justify-center mb-3">
            <Building2 className="h-6 w-6" />
          </div>
          <h1 className="text-xl font-bold text-slate-900">BuildingCare</h1>
          <p className="text-sm text-slate-500 mt-1">
            Hệ thống quản lý chung cư & tiếp nhận phản ánh cư dân
          </p>
        </div>

        {serverError && (
          <div className="mb-4 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <Input
            label="Tên đăng nhập"
            placeholder="Nhập tên đăng nhập"
            error={errors.username?.message}
            {...register('username')}
          />
          <Input
            label="Mật khẩu"
            type="password"
            placeholder="Nhập mật khẩu"
            error={errors.password?.message}
            {...register('password')}
          />
          <Button type="submit" loading={isSubmitting} className="w-full">
            Đăng nhập
          </Button>
        </form>
      </div>
    </div>
  );
}

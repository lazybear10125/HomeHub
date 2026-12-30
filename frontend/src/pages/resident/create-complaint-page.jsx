import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowLeft, Bot } from 'lucide-react';
import { buildingApi, complaintsApi } from '../../services/endpoints';
import { complaintSchema } from '../../schemas/forms';
import { useToast } from '../../contexts/toast-context';
import { extractApiError } from '../../utils/formatters';
import {
  Button,
  buttonVariants,
  Card,
  ErrorState,
  Input,
  LoadingState,
  Select,
  Textarea,
} from '../../components/ui';
import { FileUpload } from '../../components/file-upload';

export function CreateComplaintPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const toast = useToast();
  const prefill = location.state?.prefill || null;
  const [apartments, setApartments] = useState([]);
  const [categories, setCategories] = useState([]);
  const [attachments, setAttachments] = useState(() => prefill?.attachments || []);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(complaintSchema) });

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [apts, cats] = await Promise.all([
        buildingApi.myApartments(),
        complaintsApi.categories(),
      ]);
      setApartments(apts || []);
      setCategories(cats || []);
      reset({
        apartmentId: prefill?.apartmentId || apts?.[0]?.id || '',
        categoryId: prefill?.categoryId || cats?.[0]?.id || '',
        priority: prefill?.priority || 'MEDIUM',
        title: prefill?.title || '',
        description: prefill?.description || '',
        locationDetail: prefill?.locationDetail || '',
      });
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [prefill, reset]);

  useEffect(() => {
    load();
  }, [load]);

  const onSubmit = async (values) => {
    try {
      const created = await complaintsApi.create({ ...values, attachments });
      toast.success('Gửi phản ánh thành công');
      navigate(`/resident/complaints/${created.id}`);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  return (
    <div className="space-y-6 max-w-3xl">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Button variant="secondary" size="sm" onClick={() => navigate(-1)}>
            <ArrowLeft className="h-4 w-4" /> Quay lại
          </Button>
          <div>
            <h1 className="text-2xl font-semibold text-ocean-text">Gửi phản ánh mới</h1>
            <p className="text-sm text-ocean-text/65 mt-0.5">
              Mô tả chi tiết sự cố để ban quản lý tiếp nhận và xử lý nhanh nhất
            </p>
          </div>
        </div>
        <Link
          to="/resident/complaints/ai-assistant"
          className={buttonVariants({ variant: 'secondary', size: 'sm' })}
        >
          <Bot className="h-4 w-4" /> Chat với HomeHub AI
        </Link>
      </div>

      <Card>
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select label="Căn hộ" error={errors.apartmentId?.message} {...register('apartmentId')}>
              <option value="">-- Chọn căn hộ --</option>
              {apartments.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.apartmentCode}
                </option>
              ))}
            </Select>
            <Select
              label="Danh mục sự cố"
              error={errors.categoryId?.message}
              {...register('categoryId')}
            >
              <option value="">-- Chọn danh mục --</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </Select>
            <Select
              label="Mức độ ưu tiên"
              error={errors.priority?.message}
              {...register('priority')}
            >
              <option value="LOW">Thấp</option>
              <option value="MEDIUM">Trung bình</option>
              <option value="HIGH">Cao</option>
              <option value="URGENT">Khẩn cấp</option>
            </Select>
          </div>

          <Input
            label="Tiêu đề phản ánh"
            placeholder="VD: Rò rỉ nước bồn rửa"
            error={errors.title?.message}
            {...register('title')}
          />
          <Input
            label="Vị trí xảy ra sự cố"
            placeholder="VD: Phòng tắm chính / Hành lang tầng 2"
            {...register('locationDetail')}
          />
          <Textarea
            label="Mô tả chi tiết"
            rows={4}
            error={errors.description?.message}
            {...register('description')}
          />

          <FileUpload
            label="Hình ảnh minh họa (tùy chọn, tối đa 5 ảnh)"
            stage="REPORT"
            files={attachments}
            onChange={setAttachments}
          />

          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => navigate(-1)}>
              Hủy
            </Button>
            <Button type="submit" loading={isSubmitting}>
              Gửi phản ánh
            </Button>
          </div>
        </form>
      </Card>
    </div>
  );
}

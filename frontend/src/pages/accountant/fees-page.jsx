import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Edit2, Plus } from 'lucide-react';
import { financeApi } from '../../services/endpoints';
import { feeTypeSchema } from '../../schemas/forms';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import {
  extractApiError,
  FEE_CALC_METHOD_LABELS,
  FEE_CATEGORY_LABELS,
  formatCurrency,
} from '../../utils/formatters';
import { Badge, Button, Card, Checkbox, Input, Select, Textarea } from '../../components/ui';
import { DataTable, paginateItems, Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function FeesPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canManageFees = hasAnyRole(['ADMIN', 'ACCOUNTANT']);
  const [fees, setFees] = useState([]);
  const [feePage, setFeePage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(feeTypeSchema) });

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setFees(await financeApi.fees(false));
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openCreate = () => {
    setEditing(null);
    reset({
      code: '',
      name: '',
      unit: 'căn hộ/tháng',
      calculationMethod: 'FIXED',
      defaultUnitPrice: 0,
      category: 'OTHER',
      active: true,
      description: '',
    });
    setModalOpen(true);
  };

  const openEdit = (f) => {
    setEditing(f);
    reset({
      code: f.code,
      name: f.name,
      unit: f.unit,
      calculationMethod: f.calculationMethod,
      defaultUnitPrice: f.defaultUnitPrice,
      category: f.category,
      active: f.active,
      description: f.description || '',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    try {
      if (editing) {
        await financeApi.updateFee(editing.id, values);
        toast.success('Cập nhật loại phí thành công');
      } else {
        await financeApi.createFee(values);
        toast.success('Thêm loại phí thành công');
      }
      setModalOpen(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Danh mục phí & Đơn giá</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Thiết lập biểu phí dịch vụ (hóa đơn cũ vẫn giữ nguyên đơn giá tại thời điểm lập)
          </p>
        </div>
        {canManageFees && (
          <Button onClick={openCreate}>
            <Plus className="h-4 w-4" /> Thêm loại phí
          </Button>
        )}
      </div>

      <Card>
        {(() => {
          const pagedFees = paginateItems(fees, feePage, 8);
          return (
            <>
              <DataTable
                compact
                data={pagedFees.items}
                loading={loading}
                error={error}
                onRetry={load}
                columns={[
                  {
                    key: 'name',
                    title: 'Loại phí',
                    render: (f) => (
                      <div className="md:min-w-[160px]">
                        <div className="font-semibold text-ocean-text">{f.name}</div>
                        <div className="text-xs text-ocean-text/55 font-mono">{f.code}</div>
                      </div>
                    ),
                  },
                  {
                    key: 'category',
                    title: 'Nhóm phí',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (f) => FEE_CATEGORY_LABELS[f.category] || f.category,
                  },
                  {
                    key: 'calculationMethod',
                    title: 'Cách tính',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (f) =>
                      FEE_CALC_METHOD_LABELS[f.calculationMethod] || f.calculationMethod,
                  },
                  {
                    key: 'unit',
                    title: 'Đơn vị',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                  },
                  {
                    key: 'defaultUnitPrice',
                    title: 'Đơn giá',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (f) => <strong>{formatCurrency(f.defaultUnitPrice)}</strong>,
                  },
                  {
                    key: 'active',
                    title: 'Trạng thái',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (f) => (
                      <Badge variant={f.active ? 'success' : 'neutral'}>
                        {f.active ? 'Đang áp dụng' : 'Ngừng áp dụng'}
                      </Badge>
                    ),
                  },
                  ...(canManageFees
                    ? [
                        {
                          key: 'actions',
                          title: 'Thao tác',
                          className: 'text-right whitespace-nowrap',
                          tdClassName: 'text-right whitespace-nowrap',
                          render: (f) => (
                            <Button
                              size="sm"
                              variant="ghost"
                              className="!px-2"
                              onClick={() => openEdit(f)}
                              title="Chỉnh sửa loại phí"
                            >
                              <Edit2 className="h-4 w-4" />
                            </Button>
                          ),
                        },
                      ]
                    : []),
                ]}
              />
              <Pagination
                page={pagedFees.page}
                totalPages={pagedFees.totalPages}
                totalElements={pagedFees.totalElements}
                onPageChange={setFeePage}
              />
            </>
          );
        })()}
      </Card>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Cập nhật loại phí' : 'Thêm loại phí'}
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <Input label="Mã phí" error={errors.code?.message} {...register('code')} />
            <Input label="Đơn vị tính" error={errors.unit?.message} {...register('unit')} />
          </div>
          <Input label="Tên loại phí" error={errors.name?.message} {...register('name')} />
          <div className="grid grid-cols-2 gap-3">
            <Select label="Nhóm phí" {...register('category')}>
              <option value="MANAGEMENT">Phí quản lý</option>
              <option value="MOTORBIKE_PARKING">Gửi xe máy</option>
              <option value="CAR_PARKING">Gửi ô tô</option>
              <option value="ELECTRICITY">Tiền điện</option>
              <option value="WATER">Tiền nước</option>
              <option value="OTHER">Dịch vụ khác</option>
            </Select>
            <Select label="Phương pháp tính" {...register('calculationMethod')}>
              <option value="FIXED">Cố định (FIXED)</option>
              <option value="PER_SQM">Theo diện tích (PER_SQM)</option>
              <option value="PER_VEHICLE">Theo xe (PER_VEHICLE)</option>
              <option value="USAGE">Theo chỉ số sử dụng (USAGE)</option>
            </Select>
          </div>
          <Input
            label="Đơn giá mặc định (VNĐ)"
            type="number"
            step="100"
            error={errors.defaultUnitPrice?.message}
            {...register('defaultUnitPrice')}
          />
          <Checkbox
            label="Đang áp dụng"
            checked={Boolean(watch('active'))}
            onChange={(e) => setValue('active', e.target.checked)}
          />
          <Textarea label="Mô tả" {...register('description')} />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={isSubmitting}>
              Lưu
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

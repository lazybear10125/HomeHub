import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  ArrowRightLeft,
  Edit2,
  History,
  KeyRound,
  Plus,
  RefreshCw,
  ShieldOff,
  UserPlus,
} from 'lucide-react';
import { buildingApi, residencyApi } from '../../services/endpoints';
import { residentSchema } from '../../schemas/forms';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { extractApiError, formatDate, RELATIONSHIP_LABELS } from '../../utils/formatters';
import { Badge, Button, Card, Checkbox, Input, Select } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function ResidentsPage() {
  const toast = useToast();
  const [residents, setResidents] = useState([]);
  const [apartments, setApartments] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [historyResident, setHistoryResident] = useState(null);

  const [assignModal, setAssignModal] = useState(null);
  const [assignForm, setAssignForm] = useState({
    apartmentId: '',
    relationshipType: 'MEMBER',
    startDate: new Date().toISOString().slice(0, 10),
    primaryResident: false,
    note: '',
  });

  const [moveModal, setMoveModal] = useState(null);
  const [moveForm, setMoveForm] = useState({
    newApartmentId: '',
    relationshipType: 'OWNER',
    moveDate: new Date().toISOString().slice(0, 10),
    primaryResident: true,
    note: '',
  });
  const [renewModal, setRenewModal] = useState(null);
  const [renewForm, setRenewForm] = useState({ newEndDate: '', note: '' });
  const [activationInfo, setActivationInfo] = useState(null);

  const debouncedKeyword = useDebounce(keyword);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(residentSchema) });

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const [resPage, aptPage] = await Promise.all([
          buildingApi.residents({
            keyword: debouncedKeyword || undefined,
            page: targetPage,
            size: 10,
          }),
          buildingApi.apartments({ page: 0, size: 200 }),
        ]);
        setResidents(resPage.content || []);
        setPage(resPage.page);
        setTotalPages(resPage.totalPages);
        setTotalElements(resPage.totalElements);
        setApartments(aptPage.content || []);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    reset({
      fullName: '',
      idCardNumber: '',
      phone: '',
      email: '',
      gender: 'Nam',
      hometown: '',
      dateOfBirth: '',
    });
    setModalOpen(true);
  };

  const openEdit = (r) => {
    setEditing(r);
    reset({
      fullName: r.fullName || '',
      idCardNumber: r.idCardNumber || '',
      phone: r.phone || '',
      email: r.email || '',
      gender: r.gender || 'Nam',
      hometown: r.hometown || '',
      dateOfBirth: r.dateOfBirth || '',
    });
    setModalOpen(true);
  };

  const onSubmit = async (values) => {
    try {
      const payload = {
        ...values,
        dateOfBirth: values.dateOfBirth || null,
        email: values.email || null,
        userId: editing?.userId || null,
      };
      if (editing) {
        await buildingApi.updateResident(editing.id, payload);
        toast.success('Cập nhật cư dân thành công');
      } else {
        await buildingApi.createResident(payload);
        toast.success('Thêm cư dân thành công');
      }
      setModalOpen(false);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleAssign = async (e) => {
    e.preventDefault();
    try {
      await buildingApi.assignResident({
        apartmentId: Number(assignForm.apartmentId),
        residentId: assignModal.id,
        relationshipType: assignForm.relationshipType,
        startDate: assignForm.startDate,
        primaryResident: assignForm.primaryResident,
        note: assignForm.note,
      });
      toast.success('Đã liên kết cư dân với căn hộ');
      setAssignModal(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleEndResidency = async (residencyId) => {
    try {
      await buildingApi.endResidency(residencyId, {
        endDate: new Date().toISOString().slice(0, 10),
        note: 'Kết thúc cư trú',
      });
      toast.success('Đã kết thúc cư trú');
      const updated = await buildingApi.getResident(historyResident.id);
      setHistoryResident(updated);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleMoveApartment = async (e) => {
    e.preventDefault();
    try {
      await buildingApi.moveApartment(moveModal.id, {
        newApartmentId: Number(moveForm.newApartmentId),
        relationshipType: moveForm.relationshipType,
        moveDate: moveForm.moveDate,
        primaryResident: moveForm.primaryResident,
        note: moveForm.note,
      });
      toast.success('Chuyển căn hộ thành công');
      setMoveModal(null);
      if (historyResident) {
        setHistoryResident(await buildingApi.getResident(historyResident.id));
      }
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleRenewTenancy = async (e) => {
    e.preventDefault();
    try {
      await residencyApi.renewTenancy(renewModal.id, renewForm);
      toast.success('Gia hạn hợp đồng thuê thành công');
      setRenewModal(null);
      if (historyResident) {
        setHistoryResident(await buildingApi.getResident(historyResident.id));
      }
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleEndOwnership = async (ownerId) => {
    try {
      await residencyApi.endOwnership(ownerId, {
        endDate: new Date().toISOString().slice(0, 10),
        note: 'Kết thúc quyền sở hữu',
      });
      toast.success('Đã kết thúc quyền sở hữu');
      if (historyResident) {
        setHistoryResident(await buildingApi.getResident(historyResident.id));
      }
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleSendActivation = async (resident) => {
    try {
      const res = await buildingApi.sendResidentActivation(resident.id);
      if (res?.emailSent) {
        toast.success('Đã gửi email kích hoạt tài khoản tới cư dân');
      } else if (res?.activationLink) {
        setActivationInfo({ fullName: resident.fullName, ...res });
      }
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Quản lý cư dân</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Hồ sơ cư dân, liên kết căn hộ và lịch sử thay đổi cư trú
          </p>
        </div>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4" /> Thêm cư dân
        </Button>
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm họ tên, CCCD, SĐT, email..."
        />

        <DataTable
          compact
          data={residents}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'fullName',
              title: 'Họ tên',
              render: (r) => <span className="font-semibold">{r.fullName}</span>,
            },
            { key: 'idCardNumber', title: 'CCCD/CMND' },
            { key: 'phone', title: 'Điện thoại' },
            {
              key: 'residencies',
              title: 'Căn hộ hiện tại',
              render: (r) => {
                const active = (r.residencies || []).filter((x) => x.active);
                if (!active.length)
                  return <span className="text-ocean-text/55">Chưa gắn căn hộ</span>;
                return (
                  <div className="flex flex-wrap gap-1">
                    {active.map((x) => (
                      <Badge key={x.id} variant="success">
                        {x.apartmentCode} ({RELATIONSHIP_LABELS[x.relationshipType]})
                      </Badge>
                    ))}
                  </div>
                );
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (r) => (
                <div className="flex items-center gap-1">
                  <Button
                    size="sm"
                    variant="secondary"
                    className="!px-2 !gap-1"
                    onClick={() => {
                      setAssignModal(r);
                      setAssignForm({ ...assignForm, apartmentId: apartments[0]?.id || '' });
                    }}
                    title="Gán căn hộ"
                  >
                    <UserPlus className="h-3.5 w-3.5 shrink-0" /> Gán căn
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() => handleSendActivation(r)}
                    title="Cấp kích hoạt tài khoản"
                  >
                    <KeyRound className="h-4 w-4" />
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() => setHistoryResident(r)}
                    title="Lịch sử cư trú"
                  >
                    <History className="h-4 w-4" />
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => openEdit(r)} title="Sửa">
                    <Edit2 className="h-4 w-4" />
                  </Button>
                </div>
              ),
            },
          ]}
        />
        <Pagination
          page={page}
          totalPages={totalPages}
          totalElements={totalElements}
          onPageChange={(p) => load(p)}
        />
      </Card>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Cập nhật cư dân' : 'Thêm cư dân'}
      >
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
          <Input label="Họ và tên" error={errors.fullName?.message} {...register('fullName')} />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="CCCD/CMND"
              error={errors.idCardNumber?.message}
              {...register('idCardNumber')}
            />
            <Input label="Số điện thoại" error={errors.phone?.message} {...register('phone')} />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Email"
              type="email"
              error={errors.email?.message}
              {...register('email')}
            />
            <Select label="Giới tính" {...register('gender')}>
              <option value="Nam">Nam</option>
              <option value="Nữ">Nữ</option>
              <option value="Khác">Khác</option>
            </Select>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input label="Ngày sinh" type="date" {...register('dateOfBirth')} />
            <Input label="Quê quán" {...register('hometown')} />
          </div>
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

      <Modal
        open={Boolean(assignModal)}
        onClose={() => setAssignModal(null)}
        title={`Gán căn hộ cho ${assignModal?.fullName || ''}`}
      >
        <form onSubmit={handleAssign} className="space-y-4">
          <Select
            label="Căn hộ"
            required
            value={assignForm.apartmentId}
            onChange={(e) => setAssignForm({ ...assignForm, apartmentId: e.target.value })}
          >
            <option value="">-- Chọn căn hộ --</option>
            {apartments.map((a) => (
              <option key={a.id} value={a.id}>
                {a.apartmentCode} ({a.floorName})
              </option>
            ))}
          </Select>
          <Select
            label="Vai trò cư trú"
            value={assignForm.relationshipType}
            onChange={(e) => setAssignForm({ ...assignForm, relationshipType: e.target.value })}
          >
            <option value="OWNER">Chủ hộ</option>
            <option value="MEMBER">Thành viên</option>
            <option value="TENANT">Người thuê</option>
          </Select>
          <Input
            label="Ngày bắt đầu"
            type="date"
            required
            value={assignForm.startDate}
            onChange={(e) => setAssignForm({ ...assignForm, startDate: e.target.value })}
          />
          <Checkbox
            label="Là đại diện chính của căn hộ"
            checked={assignForm.primaryResident}
            onChange={(e) => setAssignForm({ ...assignForm, primaryResident: e.target.checked })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setAssignModal(null)}>
              Hủy
            </Button>
            <Button type="submit">Xác nhận</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(historyResident)}
        onClose={() => setHistoryResident(null)}
        title={`Lịch sử cư trú — ${historyResident?.fullName || ''}`}
        maxWidth="max-w-3xl"
      >
        <DataTable
          data={historyResident?.residencies || []}
          emptyTitle="Chưa có lịch sử cư trú"
          columns={[
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              render: (x) => <strong>{x.apartmentCode}</strong>,
            },
            {
              key: 'relationshipType',
              title: 'Vai trò',
              render: (x) => RELATIONSHIP_LABELS[x.relationshipType],
            },
            { key: 'startDate', title: 'Bắt đầu', render: (x) => formatDate(x.startDate) },
            { key: 'endDate', title: 'Kết thúc', render: (x) => formatDate(x.endDate) },
            {
              key: 'active',
              title: 'Trạng thái',
              render: (x) => (
                <Badge variant={x.active ? 'success' : 'neutral'}>
                  {x.active ? 'Đang ở' : 'Đã chuyển/kết thúc'}
                </Badge>
              ),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (x) =>
                x.active ? (
                  <div className="flex flex-wrap gap-1.5">
                    {x.relationshipType === 'TENANT' && (
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => {
                          setRenewModal(x);
                          setRenewForm({
                            newEndDate: x.endDate || new Date().toISOString().slice(0, 10),
                            note: '',
                          });
                        }}
                      >
                        <RefreshCw className="h-3.5 w-3.5" /> Gia hạn
                      </Button>
                    )}
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => {
                        setMoveModal(x);
                        setMoveForm({
                          ...moveForm,
                          newApartmentId: apartments.find((a) => a.id !== x.apartmentId)?.id || '',
                        });
                      }}
                    >
                      <ArrowRightLeft className="h-3.5 w-3.5" /> Chuyển căn
                    </Button>
                    <Button size="sm" variant="danger" onClick={() => handleEndResidency(x.id)}>
                      Kết thúc
                    </Button>
                  </div>
                ) : null,
            },
          ]}
        />
        {historyResident?.ownerships?.length > 0 && (
          <div className="mt-5 pt-4 border-t border-ocean-border/15 space-y-2">
            <h4 className="text-sm font-semibold text-ocean-text">Quyền sở hữu căn hộ</h4>
            {historyResident.ownerships.map((own) => (
              <div
                key={own.id}
                className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-ocean-border/15 p-3 text-xs"
              >
                <div>
                  <strong>{own.apartmentCode}</strong> · {own.ownershipType} (
                  {own.ownershipPercentage ?? 100}%)
                  {own.ownershipCertificateNo ? ` · Số sổ: ${own.ownershipCertificateNo}` : ''}
                  <div className="text-ocean-text/60 mt-0.5">
                    Từ {formatDate(own.startDate)}
                    {own.endDate ? ` · Đến ${formatDate(own.endDate)}` : ''}
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <Badge variant={own.active ? 'success' : 'neutral'}>
                    {own.active ? 'Đang sở hữu' : 'Đã kết thúc'}
                  </Badge>
                  {own.active && (
                    <Button size="sm" variant="danger" onClick={() => handleEndOwnership(own.id)}>
                      <ShieldOff className="h-3.5 w-3.5" /> Kết thúc sở hữu
                    </Button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(moveModal)}
        onClose={() => setMoveModal(null)}
        title={`Chuyển từ căn ${moveModal?.apartmentCode || ''}`}
      >
        <form onSubmit={handleMoveApartment} className="space-y-4">
          <Select
            label="Căn hộ mới"
            required
            value={moveForm.newApartmentId}
            onChange={(e) => setMoveForm({ ...moveForm, newApartmentId: e.target.value })}
          >
            {apartments
              .filter((a) => a.id !== moveModal?.apartmentId)
              .map((a) => (
                <option key={a.id} value={a.id}>
                  {a.apartmentCode} ({a.floorName})
                </option>
              ))}
          </Select>
          <Select
            label="Vai trò cư trú"
            value={moveForm.relationshipType}
            onChange={(e) => setMoveForm({ ...moveForm, relationshipType: e.target.value })}
          >
            <option value="OWNER">Chủ hộ</option>
            <option value="MEMBER">Thành viên</option>
            <option value="TENANT">Người thuê</option>
          </Select>
          <Input
            label="Ngày chuyển"
            type="date"
            required
            value={moveForm.moveDate}
            onChange={(e) => setMoveForm({ ...moveForm, moveDate: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setMoveModal(null)}>
              Hủy
            </Button>
            <Button type="submit">Xác nhận chuyển</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(renewModal)}
        onClose={() => setRenewModal(null)}
        title={`Gia hạn hợp đồng thuê — ${renewModal?.apartmentCode || ''}`}
      >
        <form onSubmit={handleRenewTenancy} className="space-y-4">
          <Input
            label="Ngày hết hạn mới"
            type="date"
            required
            value={renewForm.newEndDate}
            onChange={(e) => setRenewForm({ ...renewForm, newEndDate: e.target.value })}
          />
          <Input
            label="Ghi chú"
            value={renewForm.note}
            onChange={(e) => setRenewForm({ ...renewForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setRenewModal(null)}>
              Hủy
            </Button>
            <Button type="submit">Xác nhận gia hạn</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(activationInfo)}
        onClose={() => setActivationInfo(null)}
        title={`Kích hoạt tài khoản — ${activationInfo?.fullName || ''}`}
      >
        <div className="space-y-3 text-sm">
          <p className="text-ocean-text/75">
            Tên đăng nhập: <strong>{activationInfo?.username}</strong>. Gửi liên kết bên dưới cho cư
            dân thiết lập mật khẩu:
          </p>
          <input
            readOnly
            value={activationInfo?.activationLink || ''}
            onClick={(e) => e.target.select()}
            className="w-full rounded-lg border border-ocean-border/25 bg-ocean-surface px-3 py-2 text-xs font-mono"
          />
          <div className="flex justify-end">
            <Button
              size="sm"
              onClick={() => {
                navigator.clipboard?.writeText(activationInfo?.activationLink || '');
                toast.success('Đã sao chép liên kết kích hoạt');
              }}
            >
              Sao chép liên kết
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}

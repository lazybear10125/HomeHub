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
  UserX,
} from 'lucide-react';
import { buildingApi, residencyApi } from '../../services/endpoints';
import { residentSchema } from '../../schemas/forms';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { extractApiError, RELATIONSHIP_LABELS } from '../../utils/formatters';
import { Badge, Button, Card, Checkbox } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { ResidentModals } from './residents/resident-modals';

export function ResidentsPage() {
  const { hasAnyRole } = useAuth();
  const isAdmin = hasAnyRole(['ADMIN']);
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
  const [deactivatePreview, setDeactivatePreview] = useState(null);
  const [deactivating, setDeactivating] = useState(false);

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

  const openDeactivate = async (resident) => {
    try {
      const preview = await buildingApi.previewDeactivateResident(resident.id);
      setDeactivatePreview(preview);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleConfirmDeactivate = async () => {
    if (!deactivatePreview?.residentId) return;
    setDeactivating(true);
    try {
      const res = await buildingApi.deactivateResident(deactivatePreview.residentId);
      toast.success(res?.message || 'Đã vô hiệu hóa hồ sơ cư dân');
      setDeactivatePreview(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setDeactivating(false);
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
              mobilePrimary: true,
              render: (r) => <span className="font-semibold break-words">{r.fullName}</span>,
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
                <div className="flex flex-wrap items-center gap-1.5">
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
                  {isAdmin && (
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-semantic-danger hover:bg-red-50"
                      onClick={() => openDeactivate(r)}
                      title="Vô hiệu hóa"
                      aria-label="Vô hiệu hóa"
                    >
                      <UserX className="h-4 w-4" />
                    </Button>
                  )}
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

      <ResidentModals
        ArrowRightLeft={ArrowRightLeft}
        Checkbox={Checkbox}
        DataTable={DataTable}
        RefreshCw={RefreshCw}
        ShieldOff={ShieldOff}
        activationInfo={activationInfo}
        apartments={apartments}
        assignForm={assignForm}
        assignModal={assignModal}
        deactivatePreview={deactivatePreview}
        deactivating={deactivating}
        editing={editing}
        errors={errors}
        handleAssign={handleAssign}
        handleConfirmDeactivate={handleConfirmDeactivate}
        handleEndOwnership={handleEndOwnership}
        handleEndResidency={handleEndResidency}
        handleMoveApartment={handleMoveApartment}
        handleRenewTenancy={handleRenewTenancy}
        handleSubmit={handleSubmit}
        historyResident={historyResident}
        isSubmitting={isSubmitting}
        modalOpen={modalOpen}
        moveForm={moveForm}
        moveModal={moveModal}
        onSubmit={onSubmit}
        register={register}
        renewForm={renewForm}
        renewModal={renewModal}
        setActivationInfo={setActivationInfo}
        setAssignForm={setAssignForm}
        setAssignModal={setAssignModal}
        setDeactivatePreview={setDeactivatePreview}
        setHistoryResident={setHistoryResident}
        setModalOpen={setModalOpen}
        setMoveForm={setMoveForm}
        setMoveModal={setMoveModal}
        setRenewForm={setRenewForm}
        setRenewModal={setRenewModal}
        toast={toast}
      />
    </div>
  );
}

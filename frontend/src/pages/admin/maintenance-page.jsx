import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { CalendarClock, ClipboardCheck, Copy, Edit2, Plus, QrCode, Wrench } from 'lucide-react';
import { buildingApi, maintenanceApi, usersApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import {
  ASSET_CATEGORY_LABELS,
  COMMON_STATUS_META,
  MAINTENANCE_RESULT_META,
  extractApiError,
  formatCurrency,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import {
  maintenanceAssetSchema,
  maintenanceLogSchema,
  maintenanceScheduleSchema,
} from '../../schemas/forms';
import { isNativePlatform } from '../../platform';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, paginateItems, Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';
import { QrCodeSvg } from '../../components/qr-code-svg';

export function MaintenancePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const selectedAssetIdParam = searchParams.get('assetId');
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isStaffManager = hasAnyRole(['ADMIN', 'MANAGER']);

  const [tab, setTab] = useState(selectedAssetIdParam ? 'ASSETS' : 'SCHEDULES');
  const [schedPage, setSchedPage] = useState(0);
  const [assetPage, setAssetPage] = useState(0);
  const [logPage, setLogPage] = useState(0);
  const [qrAsset, setQrAsset] = useState(null);
  const [assets, setAssets] = useState([]);
  const [schedules, setSchedules] = useState([]);
  const [logs, setLogs] = useState([]);
  const [buildings, setBuildings] = useState([]);
  const [technicians, setTechnicians] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [assetModal, setAssetModal] = useState(false);
  const [editingAsset, setEditingAsset] = useState(null);
  const [schedModal, setSchedModal] = useState(false);
  const [editingSched, setEditingSched] = useState(null);
  const [logModal, setLogModal] = useState(false);
  const [logScheduleTitle, setLogScheduleTitle] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const assetFormHook = useForm({
    resolver: zodResolver(maintenanceAssetSchema),
    defaultValues: {
      code: '',
      name: '',
      category: 'ELEVATOR',
      buildingId: '',
      location: '',
      serialNumber: '',
      status: 'ACTIVE',
      installedDate: '',
      note: '',
    },
  });

  const schedFormHook = useForm({
    resolver: zodResolver(maintenanceScheduleSchema),
    defaultValues: {
      assetId: '',
      title: '',
      description: '',
      frequencyDays: 30,
      nextDueDate: new Date().toISOString().slice(0, 10),
      assignedTechnicianId: '',
      active: true,
    },
  });

  const logFormHook = useForm({
    resolver: zodResolver(maintenanceLogSchema),
    defaultValues: {
      assetId: '',
      scheduleId: '',
      scheduleTitle: '',
      result: 'COMPLETED',
      cost: 0,
      summary: '',
    },
  });

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [assetList, schedList, logList, bList] = await Promise.all([
        maintenanceApi.assets(),
        maintenanceApi.schedules(),
        maintenanceApi.logs(),
        buildingApi.buildings(),
      ]);
      setAssets(assetList || []);
      setSchedules(schedList || []);
      setLogs(logList || []);
      setBuildings(bList || []);
      if (isStaffManager) {
        const techs = await usersApi.technicians().catch(() => []);
        setTechnicians(techs || []);
      }
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [isStaffManager]);

  useEffect(() => {
    load();
  }, [load]);

  const openCreateAsset = () => {
    setEditingAsset(null);
    assetFormHook.reset({
      code: '',
      name: '',
      category: 'ELEVATOR',
      buildingId: buildings[0]?.id ? String(buildings[0].id) : '',
      location: '',
      serialNumber: '',
      status: 'ACTIVE',
      installedDate: '',
      note: '',
    });
    setAssetModal(true);
  };

  const openEditAsset = (a) => {
    setEditingAsset(a);
    assetFormHook.reset({
      code: a.code,
      name: a.name,
      category: a.category,
      buildingId: a.buildingId ? String(a.buildingId) : '',
      location: a.location || '',
      serialNumber: a.serialNumber || '',
      status: a.status || 'ACTIVE',
      installedDate: a.installedDate || '',
      note: a.note || '',
    });
    setAssetModal(true);
  };

  const handleSaveAsset = async (values) => {
    setSubmitting(true);
    try {
      const payload = {
        ...values,
        code: values.code.trim().toUpperCase(),
        name: values.name.trim(),
        location: (values.location || '').trim(),
        serialNumber: (values.serialNumber || '').trim(),
        note: (values.note || '').trim(),
        buildingId: values.buildingId ? Number(values.buildingId) : null,
        installedDate: values.installedDate || null,
      };
      if (editingAsset) {
        await maintenanceApi.updateAsset(editingAsset.id, payload);
        toast.success('Đã cập nhật thiết bị');
      } else {
        await maintenanceApi.createAsset(payload);
        toast.success('Đã thêm thiết bị mới');
      }
      setAssetModal(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const openCreateSched = () => {
    setEditingSched(null);
    schedFormHook.reset({
      assetId: assets[0]?.id ? String(assets[0].id) : '',
      title: '',
      description: '',
      frequencyDays: 30,
      nextDueDate: new Date().toISOString().slice(0, 10),
      assignedTechnicianId: technicians[0]?.id ? String(technicians[0].id) : '',
      active: true,
    });
    setSchedModal(true);
  };

  const openEditSched = (s) => {
    setEditingSched(s);
    schedFormHook.reset({
      assetId: s.assetId ? String(s.assetId) : '',
      title: s.title,
      description: s.description || '',
      frequencyDays: s.frequencyDays,
      nextDueDate: s.nextDueDate,
      assignedTechnicianId: s.assignedTechnicianId ? String(s.assignedTechnicianId) : '',
      active: s.active,
    });
    setSchedModal(true);
  };

  const handleSaveSched = async (values) => {
    setSubmitting(true);
    try {
      const payload = {
        ...values,
        title: values.title.trim(),
        description: (values.description || '').trim(),
        assetId: Number(values.assetId),
        frequencyDays: Number(values.frequencyDays),
        assignedTechnicianId: values.assignedTechnicianId
          ? Number(values.assignedTechnicianId)
          : null,
      };
      if (editingSched) {
        await maintenanceApi.updateSchedule(editingSched.id, payload);
        toast.success('Đã cập nhật lịch bảo trì');
      } else {
        await maintenanceApi.createSchedule(payload);
        toast.success('Đã tạo lịch bảo trì');
      }
      setSchedModal(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const openRecordLog = (sched = null) => {
    const title = sched?.title || '';
    setLogScheduleTitle(title);
    logFormHook.reset({
      assetId: sched ? String(sched.assetId) : assets[0]?.id ? String(assets[0].id) : '',
      scheduleId: sched?.id ? String(sched.id) : '',
      scheduleTitle: title,
      result: 'COMPLETED',
      cost: 0,
      summary: '',
    });
    setLogModal(true);
  };

  const handleRecordLog = async (values) => {
    setSubmitting(true);
    try {
      await maintenanceApi.recordLog({
        assetId: Number(values.assetId),
        scheduleId: values.scheduleId ? Number(values.scheduleId) : null,
        result: values.result,
        cost: Number(values.cost || 0),
        summary: values.summary.trim(),
      });
      toast.success('Đã ghi nhận kết quả bảo trì');
      setLogModal(false);
      if (values.scheduleId) {
        setTab('LOGS');
      }
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const focusedAsset = selectedAssetIdParam
    ? assets.find((a) => String(a.id) === String(selectedAssetIdParam))
    : null;

  const assetQrUrl = (asset) => {
    const publicWebOrigin = import.meta.env.VITE_PUBLIC_WEB_URL?.trim().replace(/\/+$/, '');
    const origin =
      publicWebOrigin ||
      (isNativePlatform()
        ? 'https://home-hub-tiktok-ui.vercel.app'
        : typeof window !== 'undefined'
          ? window.location.origin
          : '');
    return `${origin}/technician/maintenance?assetId=${asset.id}`;
  };

  return (
    <div className="space-y-6">
      {focusedAsset && (
        <Card
          title={`Thiết bị được chọn từ QR: ${focusedAsset.code} - ${focusedAsset.name}`}
          subtitle={focusedAsset.location || focusedAsset.buildingName || 'Thiết bị tòa nhà'}
          action={
            <div className="flex flex-wrap gap-2">
              <Button size="sm" onClick={() => openRecordLog({ assetId: focusedAsset.id, id: '' })}>
                <ClipboardCheck className="h-3.5 w-3.5" /> Ghi nhận bảo trì thiết bị này
              </Button>
              <Button size="sm" variant="secondary" onClick={() => setSearchParams({})}>
                Xem tất cả
              </Button>
            </div>
          }
        >
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm">
            <div>
              Nhóm:{' '}
              <strong>
                {ASSET_CATEGORY_LABELS[focusedAsset.category] || focusedAsset.category}
              </strong>
            </div>
            <div>
              Serial: <strong>{focusedAsset.serialNumber || '—'}</strong>
            </div>
            <div>
              Trạng thái:{' '}
              <Badge
                variant={
                  (COMMON_STATUS_META[focusedAsset.status] || { variant: 'warning' }).variant
                }
              >
                {(COMMON_STATUS_META[focusedAsset.status] || { label: focusedAsset.status }).label}
              </Badge>
            </div>
          </div>
        </Card>
      )}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            Thiết bị tòa nhà & Bảo trì định kỳ
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Quản lý thiết bị kỹ thuật, lập lịch kiểm tra định kỳ và lưu lịch sử sửa chữa
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {isStaffManager && (
            <>
              <Button variant="secondary" onClick={openCreateAsset}>
                <Plus className="h-4 w-4" /> Thêm thiết bị
              </Button>
              <Button variant="secondary" onClick={openCreateSched} disabled={assets.length === 0}>
                <CalendarClock className="h-4 w-4" /> Lập lịch bảo trì
              </Button>
            </>
          )}
          <Button onClick={() => openRecordLog(null)} disabled={assets.length === 0}>
            <ClipboardCheck className="h-4 w-4" /> Ghi nhận bảo trì
          </Button>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        {[
          { key: 'SCHEDULES', label: `Lịch bảo trì (${schedules.length})` },
          { key: 'ASSETS', label: `Danh sách thiết bị (${assets.length})` },
          { key: 'LOGS', label: `Lịch sử thực hiện (${logs.length})` },
        ].map((item) => (
          <Button
            key={item.key}
            size="sm"
            variant={tab === item.key ? 'primary' : 'secondary'}
            onClick={() => setTab(item.key)}
          >
            {item.label}
          </Button>
        ))}
      </div>

      {tab === 'SCHEDULES' &&
        (() => {
          const pagedSchedules = paginateItems(schedules, schedPage, 8);
          return (
            <Card>
              <DataTable
                compact
                data={pagedSchedules.items}
                loading={loading}
                error={error}
                onRetry={load}
                columns={[
                  {
                    key: 'assetCode',
                    title: 'Mã TB',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (s) => <strong>{s.assetCode}</strong>,
                  },
                  { key: 'assetName', title: 'Thiết bị' },
                  { key: 'title', title: 'Nội dung bảo trì' },
                  {
                    key: 'frequencyDays',
                    title: 'Chu kỳ',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (s) => `${s.frequencyDays} ngày`,
                  },
                  {
                    key: 'nextDueDate',
                    title: 'Kế tiếp',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (s) => (
                      <div className="flex items-center gap-1.5">
                        <span>{formatDate(s.nextDueDate)}</span>
                        {!s.lastCompletedAt && s.overdue && <Badge variant="danger">Quá hạn</Badge>}
                      </div>
                    ),
                  },
                  {
                    key: 'assignedTechnicianName',
                    title: 'Phụ trách',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (s) => s.assignedTechnicianName || 'Chưa gán',
                  },
                  {
                    key: 'actions',
                    title: 'Thao tác',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (s) =>
                      s.lastCompletedAt ? (
                        <Badge variant="success">Đã hoàn thành</Badge>
                      ) : (
                        <div className="flex items-center gap-1.5">
                          <Button
                            size="sm"
                            variant="success"
                            className="!px-2.5 !gap-1"
                            onClick={() => openRecordLog(s)}
                          >
                            <Wrench className="h-3.5 w-3.5 shrink-0" /> Hoàn thành
                          </Button>
                          {isStaffManager && (
                            <Button
                              size="sm"
                              variant="secondary"
                              className="!px-2.5 !gap-1"
                              title="Sửa lịch bảo trì"
                              aria-label={`Sửa lịch ${s.assetCode}`}
                              onClick={() => openEditSched(s)}
                            >
                              <Edit2 className="h-3.5 w-3.5 shrink-0" /> Sửa
                            </Button>
                          )}
                        </div>
                      ),
                  },
                ]}
              />
              <Pagination
                page={pagedSchedules.page}
                totalPages={pagedSchedules.totalPages}
                totalElements={pagedSchedules.totalElements}
                onPageChange={setSchedPage}
              />
            </Card>
          );
        })()}

      {tab === 'ASSETS' &&
        (() => {
          const pagedAssets = paginateItems(assets, assetPage, 8);
          return (
            <Card>
              <DataTable
                compact
                data={pagedAssets.items}
                loading={loading}
                error={error}
                onRetry={load}
                columns={[
                  {
                    key: 'code',
                    title: 'Mã TB',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (a) => <strong>{a.code}</strong>,
                  },
                  { key: 'name', title: 'Tên thiết bị' },
                  {
                    key: 'category',
                    title: 'Nhóm',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (a) => ASSET_CATEGORY_LABELS[a.category] || a.category,
                  },
                  {
                    key: 'location',
                    title: 'Vị trí',
                    render: (a) => a.location || a.buildingName || '—',
                  },
                  {
                    key: 'status',
                    title: 'Trạng thái',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (a) => {
                      const m = COMMON_STATUS_META[a.status] || {
                        label: a.status,
                        variant: 'neutral',
                      };
                      return <Badge variant={m.variant}>{m.label}</Badge>;
                    },
                  },
                  {
                    key: 'actions',
                    title: 'Thao tác',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (a) => (
                      <div className="flex items-center gap-1.5">
                        <Button
                          size="sm"
                          variant="secondary"
                          className="!px-2.5 !gap-1"
                          title="Mã QR thiết bị"
                          aria-label={`QR ${a.code}`}
                          onClick={() => setQrAsset(a)}
                        >
                          <QrCode className="h-3.5 w-3.5 text-ocean-primary shrink-0" /> QR
                        </Button>
                        {isStaffManager && (
                          <Button
                            size="sm"
                            variant="secondary"
                            className="!px-2.5 !gap-1"
                            title="Chỉnh sửa thiết bị"
                            aria-label={`Sửa ${a.code}`}
                            onClick={() => openEditAsset(a)}
                          >
                            <Edit2 className="h-3.5 w-3.5 shrink-0" /> Sửa
                          </Button>
                        )}
                      </div>
                    ),
                  },
                ]}
              />
              <Pagination
                page={pagedAssets.page}
                totalPages={pagedAssets.totalPages}
                totalElements={pagedAssets.totalElements}
                onPageChange={setAssetPage}
              />
            </Card>
          );
        })()}

      {tab === 'LOGS' &&
        (() => {
          const pagedLogs = paginateItems(logs, logPage, 8);
          return (
            <Card>
              <DataTable
                compact
                data={pagedLogs.items}
                loading={loading}
                error={error}
                onRetry={load}
                columns={[
                  {
                    key: 'assetCode',
                    title: 'Mã TB',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (l) => <strong>{l.assetCode}</strong>,
                  },
                  { key: 'assetName', title: 'Thiết bị' },
                  {
                    key: 'result',
                    title: 'Kết quả',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (l) => {
                      const m = MAINTENANCE_RESULT_META[l.result] || {
                        label: l.result,
                        variant: 'neutral',
                      };
                      return <Badge variant={m.variant}>{m.label}</Badge>;
                    },
                  },
                  {
                    key: 'cost',
                    title: 'Chi phí',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                    render: (l) => formatCurrency(l.cost),
                  },
                  { key: 'summary', title: 'Nội dung thực hiện' },
                  {
                    key: 'performedByName',
                    title: 'Người thực hiện',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap',
                  },
                  {
                    key: 'performedAt',
                    title: 'Thời gian',
                    className: 'whitespace-nowrap',
                    tdClassName: 'whitespace-nowrap text-xs',
                    render: (l) => formatDateTime(l.performedAt),
                  },
                ]}
              />
              <Pagination
                page={pagedLogs.page}
                totalPages={pagedLogs.totalPages}
                totalElements={pagedLogs.totalElements}
                onPageChange={setLogPage}
              />
            </Card>
          );
        })()}

      <Modal
        open={assetModal}
        onClose={() => setAssetModal(false)}
        title={editingAsset ? 'Cập nhật thiết bị' : 'Thêm thiết bị mới'}
      >
        <form
          noValidate
          onSubmit={assetFormHook.handleSubmit(handleSaveAsset)}
          className="space-y-4"
        >
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Mã thiết bị *"
              error={assetFormHook.formState.errors.code?.message}
              {...assetFormHook.register('code')}
            />
            <Select
              label="Nhóm thiết bị"
              error={assetFormHook.formState.errors.category?.message}
              {...assetFormHook.register('category')}
            >
              {Object.entries(ASSET_CATEGORY_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
          </div>
          <Input
            label="Tên thiết bị *"
            error={assetFormHook.formState.errors.name?.message}
            {...assetFormHook.register('name')}
          />
          <div className="grid grid-cols-2 gap-3">
            <Select label="Tòa nhà" {...assetFormHook.register('buildingId')}>
              <option value="">-- Chung tòa nhà --</option>
              {buildings.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name}
                </option>
              ))}
            </Select>
            <Input label="Vị trí đặt" {...assetFormHook.register('location')} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Số serial" {...assetFormHook.register('serialNumber')} />
            <Select label="Trạng thái" {...assetFormHook.register('status')}>
              <option value="ACTIVE">Đang vận hành</option>
              <option value="MAINTENANCE">Đang bảo trì</option>
              <option value="RETIRED">Ngừng sử dụng</option>
            </Select>
          </div>
          <Textarea label="Ghi chú" {...assetFormHook.register('note')} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setAssetModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={schedModal}
        onClose={() => setSchedModal(false)}
        title={editingSched ? 'Cập nhật lịch bảo trì' : 'Tạo lịch bảo trì'}
      >
        <form
          noValidate
          onSubmit={schedFormHook.handleSubmit(handleSaveSched)}
          className="space-y-4"
        >
          <Select
            label="Thiết bị *"
            error={schedFormHook.formState.errors.assetId?.message}
            {...schedFormHook.register('assetId')}
          >
            <option value="">-- Chọn thiết bị --</option>
            {assets.map((a) => (
              <option key={a.id} value={a.id}>
                {a.code} - {a.name}
              </option>
            ))}
          </Select>
          <Input
            label="Tiêu đề lịch bảo trì *"
            error={schedFormHook.formState.errors.title?.message}
            {...schedFormHook.register('title')}
          />
          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Chu kỳ (ngày) *"
              type="number"
              min={1}
              error={schedFormHook.formState.errors.frequencyDays?.message}
              {...schedFormHook.register('frequencyDays')}
            />
            <Input
              label="Ngày kế tiếp *"
              type="date"
              error={schedFormHook.formState.errors.nextDueDate?.message}
              {...schedFormHook.register('nextDueDate')}
            />
          </div>
          <Select
            label="Kỹ thuật viên phụ trách"
            {...schedFormHook.register('assignedTechnicianId')}
          >
            <option value="">-- Chưa chỉ định --</option>
            {technicians.map((t) => (
              <option key={t.id} value={t.id}>
                {t.fullName} ({t.username})
              </option>
            ))}
          </Select>
          <Textarea label="Mô tả công việc" {...schedFormHook.register('description')} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setSchedModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu lịch
            </Button>
          </div>
        </form>
      </Modal>

      <Modal open={logModal} onClose={() => setLogModal(false)} title="Ghi nhận kết quả bảo trì">
        <form noValidate onSubmit={logFormHook.handleSubmit(handleRecordLog)} className="space-y-4">
          {logScheduleTitle && (
            <div className="rounded-lg border border-ocean-primary/25 bg-ocean-surface/50 px-3 py-2 text-xs text-ocean-text">
              Đang hoàn thành lịch bảo trì: <strong>{logScheduleTitle}</strong>
            </div>
          )}
          <Select
            label="Thiết bị *"
            error={logFormHook.formState.errors.assetId?.message}
            {...logFormHook.register('assetId')}
          >
            <option value="">-- Chọn thiết bị --</option>
            {assets.map((a) => (
              <option key={a.id} value={a.id}>
                {a.code} - {a.name}
              </option>
            ))}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Select label="Kết quả" {...logFormHook.register('result')}>
              <option value="COMPLETED">Hoàn thành tốt</option>
              <option value="ISSUE_FOUND">Phát hiện sự cố</option>
            </Select>
            <Input
              label="Chi phí (VNĐ)"
              type="number"
              min={0}
              error={logFormHook.formState.errors.cost?.message}
              {...logFormHook.register('cost')}
            />
          </div>
          <Textarea
            label="Nội dung thực hiện & ghi chú kỹ thuật *"
            rows={4}
            error={logFormHook.formState.errors.summary?.message}
            {...logFormHook.register('summary')}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setLogModal(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Ghi nhận
            </Button>
          </div>
        </form>
      </Modal>
      <Modal
        open={Boolean(qrAsset)}
        onClose={() => setQrAsset(null)}
        title={qrAsset ? `Mã QR thiết bị: ${qrAsset.code}` : 'Mã QR thiết bị'}
      >
        {qrAsset && (
          <div className="space-y-4 flex flex-col items-center text-center">
            <QrCodeSvg value={assetQrUrl(qrAsset)} size={210} label={`Mã QR ${qrAsset.code}`} />
            <div className="text-sm space-y-1">
              <div className="font-semibold text-ocean-text">
                {qrAsset.code} · {qrAsset.name}
              </div>
              <div className="text-xs text-ocean-text/65">
                {qrAsset.location || qrAsset.buildingName || 'Thiết bị chung tòa nhà'}
              </div>
              <div className="text-xs font-mono text-ocean-text/60 break-all">
                {assetQrUrl(qrAsset)}
              </div>
            </div>
            <div className="flex gap-2 pt-2">
              <Button
                size="sm"
                variant="secondary"
                onClick={() => {
                  navigator.clipboard?.writeText(assetQrUrl(qrAsset));
                  toast.success('Đã sao chép đường dẫn thiết bị');
                }}
              >
                <Copy className="h-3.5 w-3.5" /> Sao chép link
              </Button>
              {!isNativePlatform() && (
                <Button size="sm" onClick={() => window.print()}>
                  In tem QR
                </Button>
              )}
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}

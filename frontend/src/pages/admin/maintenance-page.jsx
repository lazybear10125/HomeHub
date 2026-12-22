import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CalendarClock, ClipboardCheck, Copy, Edit2, Plus, QrCode, Wrench } from 'lucide-react';
import { buildingApi, maintenanceApi, usersApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { COMMON_STATUS_META, extractApiError, formatCurrency, formatDate, formatDateTime } from '../../utils/formatters';
import { isNativePlatform } from '../../platform';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, paginateItems, Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';
import { QrCodeSvg } from '../../components/qr-code-svg';

const CATEGORY_LABELS = {
  ELEVATOR: 'Thang máy',
  FIRE_SAFETY: 'Phòng cháy chữa cháy',
  GENERATOR: 'Máy phát điện',
  WATER_PUMP: 'Hệ thống bơm nước',
  HVAC: 'Điều hòa / Thông gió',
  OTHER: 'Thiết bị khác',
};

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
  const [assetForm, setAssetForm] = useState({
    code: '',
    name: '',
    category: 'ELEVATOR',
    buildingId: '',
    location: '',
    serialNumber: '',
    status: 'ACTIVE',
    installedDate: '',
    note: '',
  });

  const [schedModal, setSchedModal] = useState(false);
  const [editingSched, setEditingSched] = useState(null);
  const [schedForm, setSchedForm] = useState({
    assetId: '',
    title: '',
    description: '',
    frequencyDays: 30,
    nextDueDate: new Date().toISOString().slice(0, 10),
    assignedTechnicianId: '',
    active: true,
  });

  const [logModal, setLogModal] = useState(false);
  const [logForm, setLogForm] = useState({
    assetId: '',
    scheduleId: '',
    scheduleTitle: '',
    result: 'COMPLETED',
    cost: 0,
    summary: '',
  });
  const [submitting, setSubmitting] = useState(false);

  const load = async () => {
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
  };

  useEffect(() => {
    load();
  }, []);

  const openCreateAsset = () => {
    setEditingAsset(null);
    setAssetForm({
      code: '',
      name: '',
      category: 'ELEVATOR',
      buildingId: buildings[0]?.id || '',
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
    setAssetForm({
      code: a.code,
      name: a.name,
      category: a.category,
      buildingId: a.buildingId || '',
      location: a.location || '',
      serialNumber: a.serialNumber || '',
      status: a.status || 'ACTIVE',
      installedDate: a.installedDate || '',
      note: a.note || '',
    });
    setAssetModal(true);
  };

  const handleSaveAsset = async (e) => {
    e.preventDefault();
    const code = assetForm.code.trim();
    const name = assetForm.name.trim();
    if (!code || !name) {
      toast.error('Vui lòng nhập đầy đủ Mã thiết bị và Tên thiết bị');
      return;
    }
    setSubmitting(true);
    try {
      const payload = {
        ...assetForm,
        code,
        name,
        location: assetForm.location.trim(),
        serialNumber: assetForm.serialNumber.trim(),
        note: assetForm.note.trim(),
        buildingId: assetForm.buildingId ? Number(assetForm.buildingId) : null,
        installedDate: assetForm.installedDate || null,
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
    setSchedForm({
      assetId: assets[0]?.id || '',
      title: '',
      description: '',
      frequencyDays: 30,
      nextDueDate: new Date().toISOString().slice(0, 10),
      assignedTechnicianId: technicians[0]?.id || '',
      active: true,
    });
    setSchedModal(true);
  };

  const handleSaveSched = async (e) => {
    e.preventDefault();
    const title = schedForm.title.trim();
    const freq = Number(schedForm.frequencyDays);
    if (!schedForm.assetId) {
      toast.error('Vui lòng chọn thiết bị');
      return;
    }
    if (!title) {
      toast.error('Vui lòng nhập Tiêu đề lịch bảo trì');
      return;
    }
    if (!Number.isFinite(freq) || freq < 1) {
      toast.error('Chu kỳ bảo trì phải lớn hơn hoặc bằng 1 ngày');
      return;
    }
    if (!schedForm.nextDueDate) {
      toast.error('Vui lòng chọn Ngày kế tiếp');
      return;
    }
    setSubmitting(true);
    try {
      const payload = {
        ...schedForm,
        title,
        description: schedForm.description.trim(),
        assetId: Number(schedForm.assetId),
        frequencyDays: freq,
        assignedTechnicianId: schedForm.assignedTechnicianId ? Number(schedForm.assignedTechnicianId) : null,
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
    setLogForm({
      assetId: sched ? sched.assetId : (assets[0]?.id || ''),
      scheduleId: sched ? sched.id : '',
      scheduleTitle: sched?.title || '',
      result: 'COMPLETED',
      cost: 0,
      summary: '',
    });
    setLogModal(true);
  };

  const handleRecordLog = async (e) => {
    e.preventDefault();
    const summary = logForm.summary.trim();
    const cost = Number(logForm.cost || 0);
    if (!logForm.assetId) {
      toast.error('Vui lòng chọn thiết bị');
      return;
    }
    if (cost < 0) {
      toast.error('Chi phí không được âm');
      return;
    }
    if (!summary) {
      toast.error('Vui lòng nhập Nội dung thực hiện & ghi chú kỹ thuật');
      return;
    }
    setSubmitting(true);
    try {
      await maintenanceApi.recordLog({
        assetId: Number(logForm.assetId),
        scheduleId: logForm.scheduleId ? Number(logForm.scheduleId) : null,
        result: logForm.result,
        cost,
        summary,
      });
      toast.success('Đã ghi nhận kết quả bảo trì');
      setLogModal(false);
      if (logForm.scheduleId) {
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
            <div>Nhóm: <strong>{CATEGORY_LABELS[focusedAsset.category] || focusedAsset.category}</strong></div>
            <div>Serial: <strong>{focusedAsset.serialNumber || '—'}</strong></div>
            <div>
              Trạng thái:{' '}
              <Badge variant={(COMMON_STATUS_META[focusedAsset.status] || { variant: 'warning' }).variant}>
                {(COMMON_STATUS_META[focusedAsset.status] || { label: focusedAsset.status }).label}
              </Badge>
            </div>
          </div>
        </Card>
      )}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Thiết bị tòa nhà & Bảo trì định kỳ</h1>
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

      {tab === 'SCHEDULES' && (() => {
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
              { key: 'assetCode', title: 'Mã TB', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (s) => <strong>{s.assetCode}</strong> },
              { key: 'assetName', title: 'Thiết bị' },
              { key: 'title', title: 'Nội dung bảo trì' },
              { key: 'frequencyDays', title: 'Chu kỳ', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (s) => `${s.frequencyDays} ngày` },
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
              { key: 'assignedTechnicianName', title: 'Phụ trách', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (s) => s.assignedTechnicianName || 'Chưa gán' },
              {
                key: 'actions',
                title: 'Thao tác',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (s) => (
                  s.lastCompletedAt ? (
                    <Badge variant="success">Đã hoàn thành</Badge>
                  ) : (
                    <div className="flex items-center gap-1.5">
                      <Button size="sm" variant="success" className="!px-2.5 !gap-1" onClick={() => openRecordLog(s)}>
                        <Wrench className="h-3.5 w-3.5 shrink-0" /> Hoàn thành
                      </Button>
                      {isStaffManager && (
                        <Button
                          size="sm"
                          variant="secondary"
                          className="!px-2.5 !gap-1"
                          title="Sửa lịch bảo trì"
                          aria-label={`Sửa lịch ${s.assetCode}`}
                          onClick={() => {
                            setEditingSched(s);
                            setSchedForm({
                              assetId: s.assetId,
                              title: s.title,
                              description: s.description || '',
                              frequencyDays: s.frequencyDays,
                              nextDueDate: s.nextDueDate,
                              assignedTechnicianId: s.assignedTechnicianId || '',
                              active: s.active,
                            });
                            setSchedModal(true);
                          }}
                        >
                          <Edit2 className="h-3.5 w-3.5 shrink-0" /> Sửa
                        </Button>
                      )}
                    </div>
                  )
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

      {tab === 'ASSETS' && (() => {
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
              { key: 'code', title: 'Mã TB', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (a) => <strong>{a.code}</strong> },
              { key: 'name', title: 'Tên thiết bị' },
              { key: 'category', title: 'Nhóm', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (a) => CATEGORY_LABELS[a.category] || a.category },
              { key: 'location', title: 'Vị trí', render: (a) => a.location || a.buildingName || '—' },
              {
                key: 'status',
                title: 'Trạng thái',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (a) => {
                  const m = COMMON_STATUS_META[a.status] || { label: a.status, variant: 'neutral' };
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
                    <Button size="sm" variant="secondary" className="!px-2.5 !gap-1" title="Mã QR thiết bị" aria-label={`QR ${a.code}`} onClick={() => setQrAsset(a)}>
                      <QrCode className="h-3.5 w-3.5 text-ocean-primary shrink-0" /> QR
                    </Button>
                    {isStaffManager && (
                      <Button size="sm" variant="secondary" className="!px-2.5 !gap-1" title="Chỉnh sửa thiết bị" aria-label={`Sửa ${a.code}`} onClick={() => openEditAsset(a)}>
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

      {tab === 'LOGS' && (() => {
        const pagedLogs = paginateItems(logs, logPage, 8);
        const RESULT_LABELS = {
          COMPLETED: { label: 'Hoàn thành', variant: 'success' },
          ISSUE_FOUND: { label: 'Phát hiện sự cố', variant: 'warning' },
          NEED_FOLLOW_UP: { label: 'Cần theo dõi', variant: 'warning' },
          FAILED: { label: 'Chưa đạt', variant: 'danger' },
        };
        return (
        <Card>
          <DataTable
            compact
            data={pagedLogs.items}
            loading={loading}
            error={error}
            onRetry={load}
            columns={[
              { key: 'assetCode', title: 'Mã TB', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (l) => <strong>{l.assetCode}</strong> },
              { key: 'assetName', title: 'Thiết bị' },
              {
                key: 'result',
                title: 'Kết quả',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (l) => {
                  const m = RESULT_LABELS[l.result] || { label: l.result, variant: 'neutral' };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
              { key: 'cost', title: 'Chi phí', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap', render: (l) => formatCurrency(l.cost) },
              { key: 'summary', title: 'Nội dung thực hiện' },
              { key: 'performedByName', title: 'Người thực hiện', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap' },
              { key: 'performedAt', title: 'Thời gian', className: 'whitespace-nowrap', tdClassName: 'whitespace-nowrap text-xs', render: (l) => formatDateTime(l.performedAt) },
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

      <Modal open={assetModal} onClose={() => setAssetModal(false)} title={editingAsset ? 'Cập nhật thiết bị' : 'Thêm thiết bị mới'}>
        <form noValidate onSubmit={handleSaveAsset} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <Input label="Mã thiết bị *" required value={assetForm.code} onChange={(e) => setAssetForm({ ...assetForm, code: e.target.value.toUpperCase() })} />
            <Select label="Nhóm thiết bị" value={assetForm.category} onChange={(e) => setAssetForm({ ...assetForm, category: e.target.value })}>
              {Object.entries(CATEGORY_LABELS).map(([k, v]) => (
                <option key={k} value={k}>{v}</option>
              ))}
            </Select>
          </div>
          <Input label="Tên thiết bị *" required value={assetForm.name} onChange={(e) => setAssetForm({ ...assetForm, name: e.target.value })} />
          <div className="grid grid-cols-2 gap-3">
            <Select label="Tòa nhà" value={assetForm.buildingId} onChange={(e) => setAssetForm({ ...assetForm, buildingId: e.target.value })}>
              <option value="">-- Chung tòa nhà --</option>
              {buildings.map((b) => (
                <option key={b.id} value={b.id}>{b.name}</option>
              ))}
            </Select>
            <Input label="Vị trí đặt" value={assetForm.location} onChange={(e) => setAssetForm({ ...assetForm, location: e.target.value })} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Số serial" value={assetForm.serialNumber} onChange={(e) => setAssetForm({ ...assetForm, serialNumber: e.target.value })} />
            <Select label="Trạng thái" value={assetForm.status} onChange={(e) => setAssetForm({ ...assetForm, status: e.target.value })}>
              <option value="ACTIVE">Đang vận hành</option>
              <option value="MAINTENANCE">Đang bảo trì</option>
              <option value="RETIRED">Ngừng sử dụng</option>
            </Select>
          </div>
          <Textarea label="Ghi chú" value={assetForm.note} onChange={(e) => setAssetForm({ ...assetForm, note: e.target.value })} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setAssetModal(false)}>Hủy</Button>
            <Button type="submit" loading={submitting}>Lưu</Button>
          </div>
        </form>
      </Modal>

      <Modal open={schedModal} onClose={() => setSchedModal(false)} title={editingSched ? 'Cập nhật lịch bảo trì' : 'Tạo lịch bảo trì'}>
        <form noValidate onSubmit={handleSaveSched} className="space-y-4">
          <Select label="Thiết bị *" required value={schedForm.assetId} onChange={(e) => setSchedForm({ ...schedForm, assetId: e.target.value })}>
            <option value="">-- Chọn thiết bị --</option>
            {assets.map((a) => (
              <option key={a.id} value={a.id}>{a.code} - {a.name}</option>
            ))}
          </Select>
          <Input label="Tiêu đề lịch bảo trì *" required value={schedForm.title} onChange={(e) => setSchedForm({ ...schedForm, title: e.target.value })} />
          <div className="grid grid-cols-2 gap-3">
            <Input label="Chu kỳ (ngày) *" type="number" min={1} required value={schedForm.frequencyDays} onChange={(e) => setSchedForm({ ...schedForm, frequencyDays: e.target.value })} />
            <Input label="Ngày kế tiếp *" type="date" required value={schedForm.nextDueDate} onChange={(e) => setSchedForm({ ...schedForm, nextDueDate: e.target.value })} />
          </div>
          <Select label="Kỹ thuật viên phụ trách" value={schedForm.assignedTechnicianId} onChange={(e) => setSchedForm({ ...schedForm, assignedTechnicianId: e.target.value })}>
            <option value="">-- Chưa chỉ định --</option>
            {technicians.map((t) => (
              <option key={t.id} value={t.id}>{t.fullName} ({t.username})</option>
            ))}
          </Select>
          <Textarea label="Mô tả công việc" value={schedForm.description} onChange={(e) => setSchedForm({ ...schedForm, description: e.target.value })} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setSchedModal(false)}>Hủy</Button>
            <Button type="submit" loading={submitting}>Lưu lịch</Button>
          </div>
        </form>
      </Modal>

      <Modal open={logModal} onClose={() => setLogModal(false)} title="Ghi nhận kết quả bảo trì">
        <form noValidate onSubmit={handleRecordLog} className="space-y-4">
          {logForm.scheduleTitle && (
            <div className="rounded-lg border border-ocean-primary/25 bg-ocean-surface/50 px-3 py-2 text-xs text-ocean-text">
              Đang hoàn thành lịch bảo trì: <strong>{logForm.scheduleTitle}</strong>
            </div>
          )}
          <Select label="Thiết bị *" required value={logForm.assetId} onChange={(e) => setLogForm({ ...logForm, assetId: e.target.value })}>
            <option value="">-- Chọn thiết bị --</option>
            {assets.map((a) => (
              <option key={a.id} value={a.id}>{a.code} - {a.name}</option>
            ))}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Select label="Kết quả" value={logForm.result} onChange={(e) => setLogForm({ ...logForm, result: e.target.value })}>
              <option value="COMPLETED">Hoàn thành tốt</option>
              <option value="ISSUE_FOUND">Phát hiện sự cố</option>
            </Select>
            <Input label="Chi phí (VNĐ)" type="number" min={0} value={logForm.cost} onChange={(e) => setLogForm({ ...logForm, cost: e.target.value })} />
          </div>
          <Textarea label="Nội dung thực hiện & ghi chú kỹ thuật *" rows={4} required value={logForm.summary} onChange={(e) => setLogForm({ ...logForm, summary: e.target.value })} />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setLogModal(false)}>Hủy</Button>
            <Button type="submit" loading={submitting}>Ghi nhận</Button>
          </div>
        </form>
      </Modal>
      <Modal open={Boolean(qrAsset)} onClose={() => setQrAsset(null)} title={qrAsset ? `Mã QR thiết bị: ${qrAsset.code}` : 'Mã QR thiết bị'}>
        {qrAsset && (
          <div className="space-y-4 flex flex-col items-center text-center">
            <QrCodeSvg value={assetQrUrl(qrAsset)} size={210} label={`Mã QR ${qrAsset.code}`} />
            <div className="text-sm space-y-1">
              <div className="font-semibold text-ocean-text">{qrAsset.code} · {qrAsset.name}</div>
              <div className="text-xs text-ocean-text/65">{qrAsset.location || qrAsset.buildingName || 'Thiết bị chung tòa nhà'}</div>
              <div className="text-xs font-mono text-ocean-text/60 break-all">{assetQrUrl(qrAsset)}</div>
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

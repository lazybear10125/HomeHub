import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ClipboardCheck, Eye, Plus, Sparkles } from 'lucide-react';
import { buildingApi, inspectionApi, maintenanceApi, usersApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { extractApiError, formatDateTime } from '../../utils/formatters';
import { Badge, Button, Card, Checkbox, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';
import { FileUpload } from '../../components/file-upload';

export const INSPECTION_WORK_TYPE_LABELS = {
  LIGHTING_REPAIR: 'Sửa chữa chiếu sáng',
  ELECTRICAL_MAINTENANCE: 'Bảo trì hệ thống điện',
  VENTILATION_REPAIR: 'Sửa chữa thông gió',
  PLUMBING_MAINTENANCE: 'Bảo trì cấp thoát nước',
  HVAC_REPAIR: 'Sửa chữa HVAC',
  ELEVATOR_MAINTENANCE: 'Bảo trì thang máy',
  FIRE_SAFETY_CHECK: 'Kiểm tra PCCC',
  GENERAL_REPAIR: 'Sửa chữa chung',
};

export const INSPECTION_STATUS_META = {
  DRAFT: { label: 'Bản nháp', variant: 'neutral' },
  INSPECTION_IN_PROGRESS: { label: 'Đang kiểm tra', variant: 'info' },
  AI_ANALYZING: { label: 'AI đang phân tích', variant: 'primary' },
  PENDING_APPROVAL: { label: 'Chờ phê duyệt', variant: 'warning' },
  APPROVED: { label: 'Đã nghiệm thu', variant: 'success' },
  REJECTED: { label: 'Từ chối', variant: 'danger' },
  NEEDS_REWORK: { label: 'Cần khắc phục', variant: 'danger' },
};

export function InspectionsPage({ technicianMode = false }) {
  const toast = useToast();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const canCreate = hasAnyRole(['ADMIN', 'MANAGER', 'TECHNICIAN']);
  const isManagerOrAdmin = hasAnyRole(['ADMIN', 'MANAGER']);

  const [items, setItems] = useState([]);
  const [stats, setStats] = useState(null);
  const [assets, setAssets] = useState([]);
  const [floors, setFloors] = useState([]);
  const [technicians, setTechnicians] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [workTypeFilter, setWorkTypeFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [createOpen, setCreateOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({
    title: '',
    workType: 'LIGHTING_REPAIR',
    assetId: '',
    floorId: '',
    locationDetail: '',
    assignedTechnicianId: '',
    executionSummary: '',
    evidenceImages: [],
    autoGenerateChecklist: true,
  });

  const debouncedKeyword = useDebounce(keyword);
  const basePath = technicianMode ? '/technician/inspections' : '/admin/inspections';

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const [listRes, statsRes, assetList, bldList] = await Promise.all([
        inspectionApi.list({
          keyword: debouncedKeyword || undefined,
          status: statusFilter || undefined,
          workType: workTypeFilter || undefined,
          page: targetPage,
          size: 10,
        }),
        inspectionApi.statistics(),
        maintenanceApi.assets().catch(() => []),
        buildingApi.buildings().catch(() => []),
      ]);
      setItems(listRes.content || []);
      setPage(listRes.page || 0);
      setTotalPages(listRes.totalPages || 0);
      setTotalElements(listRes.totalElements || 0);
      setStats(statsRes);
      setAssets(assetList || []);

      if (bldList?.length) {
        const floorList = await buildingApi.floors(bldList[0].id).catch(() => []);
        setFloors(floorList || []);
      }
      if (isManagerOrAdmin) {
        const techList = await usersApi.technicians().catch(() => []);
        setTechnicians(techList || []);
      }
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(0);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debouncedKeyword, statusFilter, workTypeFilter, technicianMode]);

  const handleCreate = async (e) => {
    e.preventDefault();
    if (!form.title.trim()) {
      toast.error('Vui lòng nhập tên công việc nghiệm thu');
      return;
    }
    if (!form.executionSummary.trim()) {
      toast.error('Vui lòng nhập mô tả kết quả thực hiện');
      return;
    }
    setSubmitting(true);
    try {
      const created = await inspectionApi.create({
        title: form.title.trim(),
        workType: form.workType,
        assetId: form.assetId ? Number(form.assetId) : undefined,
        floorId: form.floorId ? Number(form.floorId) : undefined,
        locationDetail: form.locationDetail.trim() || undefined,
        assignedTechnicianId: form.assignedTechnicianId
          ? Number(form.assignedTechnicianId)
          : undefined,
        executionSummary: form.executionSummary.trim(),
        evidenceImages: (form.evidenceImages || [])
          .map((f) => (typeof f === 'string' ? f : f.url))
          .filter(Boolean),
        autoGenerateChecklist: form.autoGenerateChecklist,
      });
      toast.success('Đã tạo yêu cầu kiểm tra & nghiệm thu');
      setCreateOpen(false);
      navigate(`${basePath}/${created.id}`);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text flex items-center gap-2">
            <ClipboardCheck className="h-6 w-6 text-ocean-primary" />
            Kiểm tra & Nghiệm thu công việc (AI)
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            AI tự động đề xuất checklist kiểm tra, phân tích kết quả thực hiện và lập dự thảo biên
            bản nghiệm thu
          </p>
        </div>
        {canCreate && (
          <Button
            onClick={() => {
              setForm({
                title: '',
                workType: 'LIGHTING_REPAIR',
                assetId: '',
                floorId: '',
                locationDetail: '',
                assignedTechnicianId: technicians[0]?.id || '',
                executionSummary: '',
                evidenceImages: [],
                autoGenerateChecklist: true,
              });
              setCreateOpen(true);
            }}
          >
            <Plus className="h-4 w-4" /> Tạo yêu cầu nghiệm thu
          </Button>
        )}
      </div>

      {stats && (
        <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
          <Card className="p-4">
            <div className="text-xs text-ocean-text/60">Tổng yêu cầu</div>
            <div className="text-2xl font-semibold text-ocean-text mt-1">{stats.totalRequests}</div>
          </Card>
          <Card className="p-4">
            <div className="text-xs text-ocean-text/60">Đang kiểm tra</div>
            <div className="text-2xl font-semibold text-sky-600 mt-1">{stats.inProgressCount}</div>
          </Card>
          <Card className="p-4">
            <div className="text-xs text-ocean-text/60">Chờ phê duyệt</div>
            <div className="text-2xl font-semibold text-amber-600 mt-1">
              {stats.pendingApprovalCount}
            </div>
          </Card>
          <Card className="p-4">
            <div className="text-xs text-ocean-text/60">Đã nghiệm thu</div>
            <div className="text-2xl font-semibold text-emerald-600 mt-1">
              {stats.approvedCount}
            </div>
          </Card>
          <Card className="p-4">
            <div className="text-xs text-ocean-text/60">Cần khắc phục</div>
            <div className="text-2xl font-semibold text-red-600 mt-1">{stats.needsReworkCount}</div>
          </Card>
        </div>
      )}

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã yêu cầu, tên công việc, vị trí..."
        >
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Mọi trạng thái</option>
            {Object.entries(INSPECTION_STATUS_META).map(([k, v]) => (
              <option key={k} value={k}>
                {v.label}
              </option>
            ))}
          </Select>
          <Select
            value={workTypeFilter}
            onChange={(e) => setWorkTypeFilter(e.target.value)}
            className="w-48"
          >
            <option value="">Mọi loại công việc</option>
            {Object.entries(INSPECTION_WORK_TYPE_LABELS).map(([k, label]) => (
              <option key={k} value={k}>
                {label}
              </option>
            ))}
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          emptyTitle="Chưa có yêu cầu nghiệm thu nào"
          columns={[
            {
              key: 'requestCode',
              title: 'Yêu cầu',
              render: (r) => (
                <div>
                  <div className="font-semibold text-ocean-primary-strong">{r.requestCode}</div>
                  <div className="text-xs text-ocean-text/80 font-medium">{r.title}</div>
                  <div className="text-xs text-ocean-text/55">
                    {INSPECTION_WORK_TYPE_LABELS[r.workType] || r.workType} · Lần {r.reworkRound}
                  </div>
                </div>
              ),
            },
            {
              key: 'location',
              title: 'Thiết bị / Vị trí',
              render: (r) => (
                <div className="text-xs">
                  {r.assetCode && (
                    <div className="font-medium text-ocean-text">
                      {r.assetCode} - {r.assetName}
                    </div>
                  )}
                  {r.floorNumber && <div className="text-ocean-text/70">Tầng {r.floorNumber}</div>}
                  {r.locationDetail && <div className="text-ocean-text/60">{r.locationDetail}</div>}
                </div>
              ),
            },
            {
              key: 'technician',
              title: 'Kỹ thuật viên',
              tdClassName: 'text-xs whitespace-nowrap',
              render: (r) => r.assignedTechnicianName || '—',
            },
            {
              key: 'progress',
              title: 'Checklist',
              tdClassName: 'text-xs whitespace-nowrap',
              render: (r) => (
                <span>
                  {r.completedChecklistItems}/{r.totalChecklistItems} tiêu chí
                  {r.failedChecklistItems > 0 && (
                    <span className="text-red-600 font-semibold ml-1">
                      ({r.failedChecklistItems} lỗi)
                    </span>
                  )}
                </span>
              ),
            },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (r) => {
                const meta = INSPECTION_STATUS_META[r.status] || {
                  label: r.status,
                  variant: 'neutral',
                };
                return <Badge variant={meta.variant}>{meta.label}</Badge>;
              },
            },
            {
              key: 'createdAt',
              title: 'Ngày yêu cầu',
              tdClassName: 'text-xs text-ocean-text/70 whitespace-nowrap',
              render: (r) => formatDateTime(r.requestedAt || r.createdAt),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (r) => (
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={() => navigate(`${basePath}/${r.id}`)}
                >
                  <Eye className="h-3.5 w-3.5" /> Chi tiết
                </Button>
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
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Tạo yêu cầu kiểm tra & nghiệm thu"
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <Input
            label="Tên công việc cần nghiệm thu"
            required
            value={form.title}
            onChange={(e) => setForm({ ...form, title: e.target.value })}
            placeholder="VD: Sửa chữa hệ thống đèn chiếu sáng hành lang Tầng 2"
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Loại công việc"
              value={form.workType}
              onChange={(e) => setForm({ ...form, workType: e.target.value })}
            >
              {Object.entries(INSPECTION_WORK_TYPE_LABELS).map(([k, label]) => (
                <option key={k} value={k}>
                  {label}
                </option>
              ))}
            </Select>

            <Select
              label="Thiết bị liên quan (nếu có)"
              value={form.assetId}
              onChange={(e) => setForm({ ...form, assetId: e.target.value })}
            >
              <option value="">Không gắn thiết bị cụ thể</option>
              {assets.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.code} - {a.name}
                </option>
              ))}
            </Select>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Tầng"
              value={form.floorId}
              onChange={(e) => setForm({ ...form, floorId: e.target.value })}
            >
              <option value="">Chọn tầng (tùy chọn)</option>
              {floors.map((f) => (
                <option key={f.id} value={f.id}>
                  Tầng {f.floorNumber} ({f.zoneType === 'COMMERCIAL' ? 'Thương mại' : 'Cư dân'})
                </option>
              ))}
            </Select>

            <Input
              label="Vị trí chi tiết"
              value={form.locationDetail}
              onChange={(e) => setForm({ ...form, locationDetail: e.target.value })}
              placeholder="VD: Hành lang Đông / Phòng máy B1"
            />
          </div>

          {isManagerOrAdmin && technicians.length > 0 && (
            <Select
              label="Kỹ thuật viên thực hiện"
              value={form.assignedTechnicianId}
              onChange={(e) => setForm({ ...form, assignedTechnicianId: e.target.value })}
            >
              {technicians.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.fullName} ({t.username})
                </option>
              ))}
            </Select>
          )}

          <Textarea
            label="Mô tả kết quả thực hiện"
            required
            rows={3}
            value={form.executionSummary}
            onChange={(e) => setForm({ ...form, executionSummary: e.target.value })}
            placeholder="Mô tả chi tiết công việc đã sửa chữa/bảo trì..."
          />

          <FileUpload
            label="Hình ảnh minh chứng sau hoàn thành"
            multiple
            value={form.evidenceImages}
            onChange={(files) => setForm({ ...form, evidenceImages: files })}
          />

          <Checkbox
            label="Để AI tự động tạo checklist kiểm tra phù hợp ngay khi khởi tạo"
            checked={form.autoGenerateChecklist}
            onChange={(checked) => setForm({ ...form, autoGenerateChecklist: checked })}
          />

          <div className="flex justify-end gap-2 pt-2 border-t border-ocean-border/15">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={submitting}>
              <Sparkles className="h-4 w-4" /> {submitting ? 'Đang khởi tạo...' : 'Tạo yêu cầu'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

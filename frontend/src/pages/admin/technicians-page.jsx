import { useEffect, useState } from 'react';
import { AlertTriangle, Edit2, Eye, Sparkles, UserCheck, Users } from 'lucide-react';
import { complaintsApi, workforceApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime, PRIORITY_META } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';

const SPECIALTY_LABELS = {
  ELECTRICAL: 'Điện',
  PLUMBING: 'Nước & Cấp thoát nước',
  HVAC: 'Điều hòa & Thông gió',
  EQUIPMENT: 'Thiết bị kỹ thuật',
  GENERAL_MAINTENANCE: 'Bảo trì tổng hợp',
};

const WORK_STATUS_META = {
  AVAILABLE: { label: 'Đang làm việc', variant: 'success' },
  BUSY: { label: 'Đang bận', variant: 'warning' },
  ON_LEAVE: { label: 'Nghỉ phép', variant: 'neutral' },
  SUSPENDED: { label: 'Tạm ngừng nhận việc', variant: 'danger' },
};

const SHIFT_LABELS = {
  MORNING: 'Ca sáng',
  AFTERNOON: 'Ca chiều',
  NIGHT: 'Ca đêm',
  FULL_DAY: 'Hành chính',
};

const STAGE_LABELS = {
  PENDING_ACCEPTANCE: 'Chờ tiếp nhận',
  IN_PROGRESS: 'Đang xử lý',
  PENDING_INSPECTION: 'Chờ nghiệm thu',
  COMPLETED: 'Hoàn thành',
};

export function TechniciansPage() {
  const toast = useToast();
  const [overview, setOverview] = useState(null);
  const [complaints, setComplaints] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [keyword, setKeyword] = useState('');
  const [specialtyFilter, setSpecialtyFilter] = useState('');
  const [teamFilter, setTeamFilter] = useState('');

  const [profileModal, setProfileModal] = useState({ open: false, tech: null });
  const [profileForm, setProfileForm] = useState({
    primarySpecialty: 'GENERAL_MAINTENANCE',
    teamId: '',
    skillsText: '',
    workStatus: 'AVAILABLE',
    shift: 'FULL_DAY',
    maxConcurrentTasks: 5,
    note: '',
  });

  const [workloadModal, setWorkloadModal] = useState({
    open: false,
    tech: null,
    kanban: null,
    loading: false,
  });

  const [assignModalOpen, setAssignModalOpen] = useState(false);
  const [assignForm, setAssignForm] = useState({
    complaintId: '',
    requiredSpecialty: '',
    teamId: '',
    primaryTechnicianId: '',
    supportTechnicianIds: [],
    priority: 'MEDIUM',
    dueDate: '',
    note: '',
  });
  const [recommendations, setRecommendations] = useState(null);
  const [recommending, setRecommending] = useState(false);
  const [assigning, setAssigning] = useState(false);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [ov, compRes] = await Promise.all([
        workforceApi.teamOverview(),
        complaintsApi.list({ page: 0, size: 50 }).catch(() => ({ content: [] })),
      ]);
      setOverview(ov);
      setComplaints(
        (compRes?.content || []).filter(
          (c) => !['CLOSED', 'REJECTED', 'RESOLVED'].includes(c.status),
        ),
      );
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openEditProfile = (tech) => {
    setProfileModal({ open: true, tech });
    setProfileForm({
      primarySpecialty: tech.primarySpecialty || 'GENERAL_MAINTENANCE',
      teamId: tech.teamId ? String(tech.teamId) : '',
      skillsText: (tech.skills || []).join(', '),
      workStatus: tech.workStatus || 'AVAILABLE',
      shift: tech.shift || 'FULL_DAY',
      maxConcurrentTasks: tech.maxConcurrentTasks || 5,
      note: '',
    });
  };

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    try {
      await workforceApi.updateProfile(profileModal.tech.userId, {
        primarySpecialty: profileForm.primarySpecialty,
        teamId: profileForm.teamId ? Number(profileForm.teamId) : null,
        skills: profileForm.skillsText
          .split(',')
          .map((s) => s.trim())
          .filter(Boolean),
        workStatus: profileForm.workStatus,
        shift: profileForm.shift,
        maxConcurrentTasks: Number(profileForm.maxConcurrentTasks) || 5,
        note: profileForm.note.trim() || undefined,
      });
      toast.success('Đã cập nhật hồ sơ kỹ thuật viên');
      setProfileModal({ open: false, tech: null });
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const openWorkload = async (tech) => {
    setWorkloadModal({ open: true, tech, kanban: null, loading: true });
    try {
      const kb = await workforceApi.kanban(tech.userId);
      setWorkloadModal({ open: true, tech, kanban: kb, loading: false });
    } catch (err) {
      toast.error(extractApiError(err));
      setWorkloadModal({ open: false, tech: null, kanban: null, loading: false });
    }
  };

  const runRecommend = async (override = {}) => {
    setRecommending(true);
    try {
      const res = await workforceApi.recommend({
        requiredSpecialty:
          (override.requiredSpecialty ?? assignForm.requiredSpecialty) || undefined,
        priority: override.priority ?? assignForm.priority,
        teamId:
          (override.teamId ?? assignForm.teamId)
            ? Number(override.teamId ?? assignForm.teamId)
            : undefined,
      });
      setRecommendations(res);
      if (res?.candidates?.length && !assignForm.primaryTechnicianId) {
        const best = res.candidates.find((c) => c.recommended) || res.candidates[0];
        if (best) {
          setAssignForm((prev) => ({ ...prev, primaryTechnicianId: String(best.userId) }));
        }
      }
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setRecommending(false);
    }
  };

  const handleAssignSubmit = async (e) => {
    e.preventDefault();
    if (!assignForm.complaintId || !assignForm.primaryTechnicianId) {
      toast.error('Vui lòng chọn công việc và kỹ thuật viên phụ trách chính');
      return;
    }
    setAssigning(true);
    try {
      await workforceApi.assignWorkOrder({
        complaintId: Number(assignForm.complaintId),
        primaryTechnicianId: Number(assignForm.primaryTechnicianId),
        supportTechnicianIds: assignForm.supportTechnicianIds
          .filter((id) => String(id) !== String(assignForm.primaryTechnicianId))
          .map(Number),
        teamId: assignForm.teamId ? Number(assignForm.teamId) : undefined,
        priority: assignForm.priority,
        dueDate: assignForm.dueDate ? `${assignForm.dueDate}:00` : undefined,
        note: assignForm.note.trim() || undefined,
      });
      toast.success('Đã phân công công việc thành công');
      setAssignModalOpen(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setAssigning(false);
    }
  };

  const techs = (overview?.technicians || []).filter((t) => {
    const kw = keyword.trim().toLowerCase();
    const matchKw =
      !kw ||
      t.fullName?.toLowerCase().includes(kw) ||
      t.employeeCode?.toLowerCase().includes(kw) ||
      (t.skills || []).some((s) => s.toLowerCase().includes(kw));
    const matchSpec = !specialtyFilter || t.primarySpecialty === specialtyFilter;
    const matchTeam = !teamFilter || String(t.teamId) === teamFilter;
    return matchKw && matchSpec && matchTeam;
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text flex items-center gap-2">
            <Users className="h-6 w-6 text-ocean-primary" /> Quản lý Đội ngũ Kỹ thuật & Phân công
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Theo dõi chuyên môn, ca làm việc, tải công việc thực tế và đề xuất phân công tối ưu
          </p>
        </div>
        <Button
          onClick={() => {
            setAssignForm({
              complaintId: complaints[0]?.id ? String(complaints[0].id) : '',
              requiredSpecialty: '',
              teamId: '',
              primaryTechnicianId: '',
              supportTechnicianIds: [],
              priority: 'MEDIUM',
              dueDate: '',
              note: '',
            });
            setRecommendations(null);
            setAssignModalOpen(true);
            runRecommend({ requiredSpecialty: '', priority: 'MEDIUM', teamId: '' });
          }}
        >
          <Sparkles className="h-4 w-4" /> Giao việc & Đề xuất KTV
        </Button>
      </div>

      {overview && (
        <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-3">
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Tổng KTV</div>
            <div className="text-xl font-bold text-ocean-text mt-1">
              {overview.totalTechnicians}
            </div>
          </Card>
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Đang làm việc</div>
            <div className="text-xl font-bold text-emerald-600 mt-1">{overview.availableCount}</div>
          </Card>
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Nghỉ / Tạm ngừng</div>
            <div className="text-xl font-bold text-slate-600 mt-1">{overview.unavailableCount}</div>
          </Card>
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Việc đang xử lý</div>
            <div className="text-xl font-bold text-sky-600 mt-1">{overview.totalActiveTasks}</div>
          </Card>
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Chưa phân công</div>
            <div className="text-xl font-bold text-amber-600 mt-1">
              {overview.unassignedComplaintsCount}
            </div>
          </Card>
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Việc quá hạn</div>
            <div className="text-xl font-bold text-red-600 mt-1">{overview.overdueTasksCount}</div>
          </Card>
          <Card className="p-3">
            <div className="text-xs text-ocean-text/60">Chờ nghiệm thu</div>
            <div className="text-xl font-bold text-ocean-primary mt-1">
              {overview.pendingInspectionCount}
            </div>
          </Card>
        </div>
      )}

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã NV, họ tên, kỹ năng..."
        >
          <Select
            value={specialtyFilter}
            onChange={(e) => setSpecialtyFilter(e.target.value)}
            className="w-48"
          >
            <option value="">Tất cả chuyên môn</option>
            {Object.entries(SPECIALTY_LABELS).map(([k, label]) => (
              <option key={k} value={k}>
                {label}
              </option>
            ))}
          </Select>
          <Select
            value={teamFilter}
            onChange={(e) => setTeamFilter(e.target.value)}
            className="w-48"
          >
            <option value="">Tất cả nhóm kỹ thuật</option>
            {(overview?.teams || []).map((tm) => (
              <option key={tm.id} value={tm.id}>
                {tm.name} ({tm.memberCount})
              </option>
            ))}
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={techs}
          loading={loading}
          error={error}
          onRetry={load}
          columns={[
            {
              key: 'fullName',
              title: 'Nhân viên',
              render: (t) => (
                <div>
                  <div className="font-semibold text-ocean-text">{t.fullName}</div>
                  <div className="text-xs text-ocean-text/60">
                    {t.employeeCode} · {t.username} · {t.phone || '—'}
                  </div>
                </div>
              ),
            },
            {
              key: 'specialty',
              title: 'Chuyên môn & Kỹ năng',
              render: (t) => (
                <div className="space-y-1">
                  <div className="text-xs font-semibold text-ocean-primary-strong">
                    {SPECIALTY_LABELS[t.primarySpecialty] || t.primarySpecialty}
                    {t.teamName && (
                      <span className="text-ocean-text/60 font-normal"> · {t.teamName}</span>
                    )}
                  </div>
                  <div className="flex flex-wrap gap-1">
                    {(t.skills || []).slice(0, 3).map((sk, idx) => (
                      <Badge key={idx} variant="neutral">
                        {sk}
                      </Badge>
                    ))}
                  </div>
                </div>
              ),
            },
            {
              key: 'shift',
              title: 'Ca làm',
              tdClassName: 'text-xs whitespace-nowrap',
              render: (t) => SHIFT_LABELS[t.shift] || t.shift,
            },
            {
              key: 'activeTaskCount',
              title: 'Đang xử lý',
              tdClassName: 'text-sm font-semibold whitespace-nowrap',
              render: (t) => (
                <span className={t.overloaded ? 'text-red-600' : 'text-ocean-text'}>
                  {t.activeTaskCount}/{t.maxConcurrentTasks}
                </span>
              ),
            },
            {
              key: 'overdueCount',
              title: 'Quá hạn',
              tdClassName: 'text-sm font-semibold whitespace-nowrap',
              render: (t) => (
                <span className={t.overdueCount > 0 ? 'text-red-600' : 'text-ocean-text/60'}>
                  {t.overdueCount}
                </span>
              ),
            },
            {
              key: 'status',
              title: 'Trạng thái & Cảnh báo',
              render: (t) => {
                const m = WORK_STATUS_META[t.workStatus] || {
                  label: t.workStatus,
                  variant: 'neutral',
                };
                return (
                  <div className="space-y-1">
                    <Badge variant={m.variant}>{m.label}</Badge>
                    {t.workloadWarning && (
                      <div className="text-[11px] text-amber-700 flex items-center gap-1">
                        <AlertTriangle className="h-3 w-3 shrink-0" /> {t.workloadWarning}
                      </div>
                    )}
                  </div>
                );
              },
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (t) => (
                <div className="flex items-center gap-1.5">
                  <Button size="sm" variant="secondary" onClick={() => openWorkload(t)}>
                    <Eye className="h-3.5 w-3.5" /> Việc
                  </Button>
                  <Button size="sm" variant="secondary" onClick={() => openEditProfile(t)}>
                    <Edit2 className="h-3.5 w-3.5" /> Sửa
                  </Button>
                </div>
              ),
            },
          ]}
        />
      </Card>

      {/* Edit Technician Profile Modal */}
      <Modal
        open={profileModal.open}
        onClose={() => setProfileModal({ open: false, tech: null })}
        title={`Cập nhật chuyên môn & trạng thái: ${profileModal.tech?.fullName || ''}`}
      >
        <form onSubmit={handleSaveProfile} className="space-y-3">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Chuyên môn chính"
              value={profileForm.primarySpecialty}
              onChange={(e) => setProfileForm({ ...profileForm, primarySpecialty: e.target.value })}
            >
              {Object.entries(SPECIALTY_LABELS).map(([k, label]) => (
                <option key={k} value={k}>
                  {label}
                </option>
              ))}
            </Select>
            <Select
              label="Nhóm kỹ thuật"
              value={profileForm.teamId}
              onChange={(e) => setProfileForm({ ...profileForm, teamId: e.target.value })}
            >
              <option value="">Chưa gắn nhóm</option>
              {(overview?.teams || []).map((tm) => (
                <option key={tm.id} value={tm.id}>
                  {tm.name}
                </option>
              ))}
            </Select>
          </div>

          <Input
            label="Kỹ năng (cách nhau bằng dấu phẩy)"
            value={profileForm.skillsText}
            onChange={(e) => setProfileForm({ ...profileForm, skillsText: e.target.value })}
            placeholder="VD: Điện công nghiệp, Chiếu sáng LED, An toàn điện"
          />

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Trạng thái làm việc"
              value={profileForm.workStatus}
              onChange={(e) => setProfileForm({ ...profileForm, workStatus: e.target.value })}
            >
              {Object.entries(WORK_STATUS_META).map(([k, m]) => (
                <option key={k} value={k}>
                  {m.label}
                </option>
              ))}
            </Select>
            <Select
              label="Ca làm việc"
              value={profileForm.shift}
              onChange={(e) => setProfileForm({ ...profileForm, shift: e.target.value })}
            >
              {Object.entries(SHIFT_LABELS).map(([k, label]) => (
                <option key={k} value={k}>
                  {label}
                </option>
              ))}
            </Select>
            <Input
              label="Số việc tối đa"
              type="number"
              min={1}
              max={20}
              value={profileForm.maxConcurrentTasks}
              onChange={(e) =>
                setProfileForm({ ...profileForm, maxConcurrentTasks: e.target.value })
              }
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => setProfileModal({ open: false, tech: null })}
            >
              Hủy
            </Button>
            <Button type="submit">Lưu thay đổi</Button>
          </div>
        </form>
      </Modal>

      {/* Technician Workload Detail Modal */}
      <Modal
        open={workloadModal.open}
        onClose={() => setWorkloadModal({ open: false, tech: null, kanban: null, loading: false })}
        title={`Công việc đang phụ trách: ${workloadModal.tech?.fullName || ''}`}
        maxWidth="max-w-2xl"
      >
        {workloadModal.loading ? (
          <div className="text-sm text-ocean-text/60 py-6 text-center">
            Đang tải danh sách công việc...
          </div>
        ) : workloadModal.kanban ? (
          <div className="space-y-3 text-sm">
            <div className="flex flex-wrap gap-2 text-xs">
              <Badge variant="info">
                Chờ tiếp nhận: {workloadModal.kanban.pendingAcceptanceCount}
              </Badge>
              <Badge variant="warning">Đang xử lý: {workloadModal.kanban.inProgressCount}</Badge>
              <Badge variant="primary">
                Chờ nghiệm thu: {workloadModal.kanban.pendingInspectionCount}
              </Badge>
              <Badge variant="success">Hoàn thành: {workloadModal.kanban.completedCount}</Badge>
              <Badge variant="danger">Quá hạn: {workloadModal.kanban.overdueCount}</Badge>
            </div>
            {(workloadModal.kanban.items || []).length === 0 ? (
              <div className="text-ocean-text/60 py-4">Nhân viên chưa có công việc nào.</div>
            ) : (
              <div className="space-y-2 max-h-80 overflow-y-auto">
                {workloadModal.kanban.items.map((it) => (
                  <div
                    key={`${it.sourceType}-${it.sourceId}`}
                    className="rounded-lg border border-ocean-border/15 p-2.5 flex items-center justify-between gap-3"
                  >
                    <div>
                      <div className="font-semibold text-ocean-text">
                        {it.code} · {it.title}
                      </div>
                      <div className="text-xs text-ocean-text/65">
                        {it.areaFloorLabel} ·{' '}
                        {it.dueDate ? `Hạn: ${formatDateTime(it.dueDate)}` : 'Không có hạn'}
                      </div>
                    </div>
                    <Badge variant={it.overdue ? 'danger' : 'neutral'}>
                      {STAGE_LABELS[it.stage] || it.stage}
                    </Badge>
                  </div>
                ))}
              </div>
            )}
          </div>
        ) : null}
      </Modal>

      {/* Smart Assignment Modal */}
      <Modal
        open={assignModalOpen}
        onClose={() => setAssignModalOpen(false)}
        title="Phân công công việc & Đề xuất kỹ thuật viên"
        maxWidth="max-w-3xl"
      >
        <form onSubmit={handleAssignSubmit} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Chọn công việc / phản ánh"
              value={assignForm.complaintId}
              onChange={(e) => setAssignForm({ ...assignForm, complaintId: e.target.value })}
            >
              <option value="">-- Chọn công việc --</option>
              {complaints.map((c) => (
                <option key={c.id} value={c.id}>
                  #{c.id} · {c.title} ({c.apartmentCode || 'Chung'})
                </option>
              ))}
            </Select>
            <Select
              label="Chuyên môn yêu cầu"
              value={assignForm.requiredSpecialty}
              onChange={(e) => {
                const next = e.target.value;
                setAssignForm({ ...assignForm, requiredSpecialty: next });
                runRecommend({ requiredSpecialty: next });
              }}
            >
              <option value="">Tất cả chuyên môn</option>
              {Object.entries(SPECIALTY_LABELS).map(([k, label]) => (
                <option key={k} value={k}>
                  {label}
                </option>
              ))}
            </Select>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Mức độ ưu tiên"
              value={assignForm.priority}
              onChange={(e) => {
                const next = e.target.value;
                setAssignForm({ ...assignForm, priority: next });
                runRecommend({ priority: next });
              }}
            >
              {Object.entries(PRIORITY_META).map(([k, v]) => (
                <option key={k} value={k}>
                  {v.label}
                </option>
              ))}
            </Select>
            <Input
              label="Hạn hoàn thành"
              type="datetime-local"
              value={assignForm.dueDate}
              onChange={(e) => setAssignForm({ ...assignForm, dueDate: e.target.value })}
            />
            <Select
              label="Nhóm kỹ thuật"
              value={assignForm.teamId}
              onChange={(e) => {
                const next = e.target.value;
                setAssignForm({ ...assignForm, teamId: next });
                runRecommend({ teamId: next });
              }}
            >
              <option value="">Tất cả nhóm</option>
              {(overview?.teams || []).map((tm) => (
                <option key={tm.id} value={tm.id}>
                  {tm.name}
                </option>
              ))}
            </Select>
          </div>

          {recommendations?.globalWarnings?.length > 0 && (
            <div className="rounded-lg border border-amber-300 bg-amber-50 p-2.5 text-xs text-amber-800">
              {recommendations.globalWarnings.join(' ')}
            </div>
          )}

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-ocean-text flex items-center gap-1">
                <UserCheck className="h-4 w-4 text-ocean-primary" /> Đề xuất kỹ thuật viên (chọn 1
                phụ trách chính)
              </span>
              {recommending && (
                <span className="text-xs text-ocean-text/60">Đang tính điểm phù hợp...</span>
              )}
            </div>
            <div className="max-h-56 overflow-y-auto space-y-2 border border-ocean-border/15 rounded-lg p-2">
              {(recommendations?.candidates || []).map((cand) => {
                const isPrimary = String(assignForm.primaryTechnicianId) === String(cand.userId);
                const isSupport = assignForm.supportTechnicianIds.includes(cand.userId);
                return (
                  <div
                    key={cand.userId}
                    className={`rounded-lg border p-2.5 flex flex-wrap items-center justify-between gap-2 text-xs ${
                      isPrimary
                        ? 'border-ocean-primary bg-ocean-primary/5'
                        : 'border-ocean-border/15 bg-white'
                    }`}
                  >
                    <div className="space-y-0.5">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span className="font-semibold text-ocean-text">{cand.fullName}</span>
                        <Badge variant={cand.recommended ? 'success' : 'neutral'}>
                          {cand.totalScore}/100 điểm
                        </Badge>
                        <Badge variant="info">{SPECIALTY_LABELS[cand.primarySpecialty]}</Badge>
                        <span>
                          ({cand.activeTaskCount} việc · {cand.overdueCount} quá hạn)
                        </span>
                      </div>
                      {cand.warnings?.length > 0 && (
                        <div className="text-amber-700">{cand.warnings.join(' · ')}</div>
                      )}
                    </div>
                    <div className="flex items-center gap-2">
                      <Button
                        type="button"
                        size="sm"
                        variant={isPrimary ? 'primary' : 'secondary'}
                        onClick={() =>
                          setAssignForm({ ...assignForm, primaryTechnicianId: String(cand.userId) })
                        }
                      >
                        {isPrimary ? 'Phụ trách chính' : 'Chọn chính'}
                      </Button>
                      {!isPrimary && (
                        <Button
                          type="button"
                          size="sm"
                          variant={isSupport ? 'primary' : 'secondary'}
                          onClick={() =>
                            setAssignForm((prev) => ({
                              ...prev,
                              supportTechnicianIds: isSupport
                                ? prev.supportTechnicianIds.filter((id) => id !== cand.userId)
                                : [...prev.supportTechnicianIds, cand.userId],
                            }))
                          }
                        >
                          {isSupport ? 'Đang hỗ trợ' : '+ Hỗ trợ'}
                        </Button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          <Textarea
            label="Ghi chú yêu cầu công việc"
            rows={2}
            value={assignForm.note}
            onChange={(e) => setAssignForm({ ...assignForm, note: e.target.value })}
          />

          <div className="flex justify-end gap-2 pt-2 border-t border-ocean-border/15">
            <Button type="button" variant="secondary" onClick={() => setAssignModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" disabled={assigning}>
              {assigning ? 'Đang phân công...' : 'Xác nhận phân công'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

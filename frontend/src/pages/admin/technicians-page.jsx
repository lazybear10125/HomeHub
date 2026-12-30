import { useEffect, useState } from 'react';
import { AlertTriangle, Edit2, Eye, Sparkles, UserCheck, Users } from 'lucide-react';
import { complaintsApi, workforceApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime, PRIORITY_META } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, SearchFilterBar } from '../../components/data-table';
import { TechnicianModals } from './technicians/technician-modals';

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
      <TechnicianModals
        PRIORITY_META={PRIORITY_META}
        SHIFT_LABELS={SHIFT_LABELS}
        SPECIALTY_LABELS={SPECIALTY_LABELS}
        STAGE_LABELS={STAGE_LABELS}
        UserCheck={UserCheck}
        WORK_STATUS_META={WORK_STATUS_META}
        assignForm={assignForm}
        assignModalOpen={assignModalOpen}
        assigning={assigning}
        complaints={complaints}
        formatDateTime={formatDateTime}
        handleAssignSubmit={handleAssignSubmit}
        handleSaveProfile={handleSaveProfile}
        overview={overview}
        profileForm={profileForm}
        profileModal={profileModal}
        recommendations={recommendations}
        recommending={recommending}
        runRecommend={runRecommend}
        setAssignForm={setAssignForm}
        setAssignModalOpen={setAssignModalOpen}
        setProfileForm={setProfileForm}
        setProfileModal={setProfileModal}
        setWorkloadModal={setWorkloadModal}
        workloadModal={workloadModal}
      />
    </div>
  );
}

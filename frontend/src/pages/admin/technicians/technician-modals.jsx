import { Badge, Button, Input, Select, Textarea } from '../../../components/ui';
import { Modal } from '../../../components/modal';

export function TechnicianModals({
  PRIORITY_META,
  SHIFT_LABELS,
  SPECIALTY_LABELS,
  STAGE_LABELS,
  UserCheck,
  WORK_STATUS_META,
  assignForm,
  assignModalOpen,
  assigning,
  complaints,
  formatDateTime,
  handleAssignSubmit,
  handleSaveProfile,
  overview,
  profileForm,
  profileModal,
  recommendations,
  recommending,
  runRecommend,
  setAssignForm,
  setAssignModalOpen,
  setProfileForm,
  setProfileModal,
  setWorkloadModal,
  workloadModal,
}) {
  return (
    <>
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
    </>
  );
}

import { HVAC_MAINTENANCE_TYPE_LABELS } from '../../utils/hvac-helpers';
import { Button, Input, Select, Textarea } from '../ui';
import { Modal } from '../modal';

export function HvacMaintenanceModals({
  editingPlan,
  equipmentList,
  handleSavePlan,
  handleSaveRecord,
  planForm,
  planModalOpen,
  recordForm,
  recordModalOpen,
  setPlanForm,
  setPlanModalOpen,
  setRecordForm,
  setRecordModalOpen,
  submitting,
  technicians,
}) {
  return (
    <>
      <Modal
        open={planModalOpen}
        onClose={() => setPlanModalOpen(false)}
        title={editingPlan ? 'Cập nhật kế hoạch bảo trì' : 'Tạo kế hoạch bảo trì HVAC'}
      >
        <form onSubmit={handleSavePlan} className="space-y-4">
          <Select
            label="Thiết bị HVAC *"
            value={planForm.equipmentId}
            onChange={(e) => setPlanForm({ ...planForm, equipmentId: e.target.value })}
          >
            {equipmentList.map((eq) => (
              <option key={eq.id} value={eq.id}>
                {eq.equipmentCode} — {eq.name}
              </option>
            ))}
          </Select>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Loại bảo trì"
              value={planForm.maintenanceType}
              onChange={(e) => setPlanForm({ ...planForm, maintenanceType: e.target.value })}
            >
              {Object.entries(HVAC_MAINTENANCE_TYPE_LABELS).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </Select>
            <Input
              label="Ngày dự kiến"
              type="date"
              required
              value={planForm.scheduledDate}
              onChange={(e) => setPlanForm({ ...planForm, scheduledDate: e.target.value })}
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Kỹ thuật viên"
              value={planForm.assignedTechnicianId}
              onChange={(e) => setPlanForm({ ...planForm, assignedTechnicianId: e.target.value })}
            >
              <option value="">-- Chưa phân công --</option>
              {technicians.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.fullName}
                </option>
              ))}
            </Select>
            <Select
              label="Độ ưu tiên"
              value={planForm.priority}
              onChange={(e) => setPlanForm({ ...planForm, priority: e.target.value })}
            >
              <option value="LOW">Thấp</option>
              <option value="MEDIUM">Trung bình</option>
              <option value="HIGH">Cao</option>
              <option value="URGENT">Khẩn cấp</option>
            </Select>
          </div>
          <Textarea
            label="Mô tả công việc *"
            required
            value={planForm.description}
            onChange={(e) => setPlanForm({ ...planForm, description: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setPlanModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu kế hoạch
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={recordModalOpen}
        onClose={() => setRecordModalOpen(false)}
        title="Ghi nhận kết quả bảo trì HVAC"
      >
        <form onSubmit={handleSaveRecord} className="space-y-4">
          <Select
            label="Thiết bị HVAC *"
            value={recordForm.equipmentId}
            onChange={(e) => setRecordForm({ ...recordForm, equipmentId: e.target.value })}
          >
            {equipmentList.map((eq) => (
              <option key={eq.id} value={eq.id}>
                {eq.equipmentCode} — {eq.name}
              </option>
            ))}
          </Select>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Kết quả"
              value={recordForm.result}
              onChange={(e) => setRecordForm({ ...recordForm, result: e.target.value })}
            >
              <option value="COMPLETED">Hoàn thành tốt</option>
              <option value="PARTIAL">Hoàn thành một phần</option>
              <option value="ISSUE_FOUND">Phát hiện sự cố</option>
            </Select>
            <Input
              label="Chi phí mô phỏng (VNĐ)"
              type="number"
              min={0}
              value={recordForm.cost}
              onChange={(e) => setRecordForm({ ...recordForm, cost: e.target.value })}
            />
            <Input
              label="Thời lượng (phút)"
              type="number"
              min={1}
              value={recordForm.duration}
              onChange={(e) => setRecordForm({ ...recordForm, duration: e.target.value })}
            />
          </div>
          <Textarea
            label="Nội dung thực hiện *"
            required
            value={recordForm.description}
            onChange={(e) => setRecordForm({ ...recordForm, description: e.target.value })}
          />
          <Textarea
            label="Ghi chú kỹ thuật"
            rows={2}
            value={recordForm.notes}
            onChange={(e) => setRecordForm({ ...recordForm, notes: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setRecordModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu kết quả
            </Button>
          </div>
        </form>
      </Modal>
    </>
  );
}

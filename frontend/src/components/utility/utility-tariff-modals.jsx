import { Plus, Trash2 } from 'lucide-react';
import { formatDateTime } from '../../utils/formatters';
import { Badge, Button, EmptyState, Input, Select, Textarea } from '../ui';
import { Modal } from '../modal';

export function UtilityTariffModals({
  addTier,
  editing,
  form,
  handleSubmit,
  histories,
  historyOpen,
  modalOpen,
  removeTier,
  saving,
  setForm,
  setHistoryOpen,
  setModalOpen,
  updateTier,
}) {
  return (
    <>
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        maxWidth="max-w-2xl"
        title={editing ? `Cập nhật biểu giá ${editing.code}` : 'Thêm biểu giá điện/nước'}
      >
        <form onSubmit={handleSubmit} className="space-y-4 text-sm">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Mã biểu giá *"
              required
              value={form.code}
              onChange={(e) => setForm({ ...form, code: e.target.value })}
              placeholder="VD: ELEC-2026"
            />
            <Input
              label="Tên biểu giá *"
              required
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
              placeholder="VD: Biểu giá điện sinh hoạt"
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Loại dịch vụ"
              value={form.utilityType}
              onChange={(e) => setForm({ ...form, utilityType: e.target.value })}
            >
              <option value="ELECTRICITY">Điện sinh hoạt (kWh)</option>
              <option value="WATER">Nước sinh hoạt (m³)</option>
            </Select>
            <Select
              label="Phương pháp tính"
              value={form.pricingMethod}
              onChange={(e) => setForm({ ...form, pricingMethod: e.target.value })}
            >
              <option value="TIERED">Theo bậc thang</option>
              <option value="FLAT">Đơn giá cố định</option>
            </Select>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Input
              label="VAT (%)"
              type="number"
              step="0.01"
              min="0"
              max="100"
              value={form.vatPercent}
              onChange={(e) => setForm({ ...form, vatPercent: e.target.value })}
            />
            <Input
              label="Phụ phí (%)"
              type="number"
              step="0.01"
              min="0"
              max="100"
              value={form.surchargePercent}
              onChange={(e) => setForm({ ...form, surchargePercent: e.target.value })}
            />
            <Input
              label="Phụ thu cố định (đ)"
              type="number"
              step="100"
              min="0"
              value={form.surchargeFixed}
              onChange={(e) => setForm({ ...form, surchargeFixed: e.target.value })}
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Hiệu lực từ ngày *"
              type="date"
              required
              value={form.effectiveFrom}
              onChange={(e) => setForm({ ...form, effectiveFrom: e.target.value })}
            />
            <Input
              label="Đến ngày (bỏ trống nếu vô thời hạn)"
              type="date"
              value={form.effectiveTo}
              onChange={(e) => setForm({ ...form, effectiveTo: e.target.value })}
            />
          </div>

          {form.pricingMethod === 'FLAT' ? (
            <Input
              label="Đơn giá cố định (VNĐ) *"
              type="number"
              step="1"
              min="0"
              required
              value={form.fixedUnitPrice}
              onChange={(e) => setForm({ ...form, fixedUnitPrice: e.target.value })}
            />
          ) : (
            <div className="space-y-2 rounded-lg border border-ocean-border/20 p-3 bg-ocean-surface/40">
              <div className="flex items-center justify-between">
                <span className="font-semibold text-ocean-text">Các bậc tiêu thụ</span>
                <Button type="button" size="sm" variant="secondary" onClick={addTier}>
                  <Plus className="h-3.5 w-3.5" /> Thêm bậc
                </Button>
              </div>
              {form.tiers.map((tier, idx) => (
                <div key={idx} className="grid grid-cols-12 gap-2 items-end">
                  <div className="col-span-4">
                    <Input
                      label={idx === 0 ? 'Tên bậc' : ''}
                      value={tier.label}
                      onChange={(e) => updateTier(idx, 'label', e.target.value)}
                      required
                    />
                  </div>
                  <div className="col-span-2">
                    <Input
                      label={idx === 0 ? 'Từ' : ''}
                      type="number"
                      step="0.01"
                      min="0"
                      value={tier.minUnits}
                      onChange={(e) => updateTier(idx, 'minUnits', e.target.value)}
                      required
                    />
                  </div>
                  <div className="col-span-2">
                    <Input
                      label={idx === 0 ? 'Đến (trống=∞)' : ''}
                      type="number"
                      step="0.01"
                      min="0"
                      value={tier.maxUnits}
                      onChange={(e) => updateTier(idx, 'maxUnits', e.target.value)}
                    />
                  </div>
                  <div className="col-span-3">
                    <Input
                      label={idx === 0 ? 'Đơn giá (đ)' : ''}
                      type="number"
                      step="1"
                      min="0"
                      value={tier.unitPrice}
                      onChange={(e) => updateTier(idx, 'unitPrice', e.target.value)}
                      required
                    />
                  </div>
                  <div className="col-span-1">
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      onClick={() => removeTier(idx)}
                      disabled={form.tiers.length <= 1}
                    >
                      <Trash2 className="h-3.5 w-3.5 text-semantic-danger" />
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <Textarea
            label="Mô tả / Ghi chú thay đổi"
            rows={2}
            value={editing ? form.changeNote : form.description}
            onChange={(e) =>
              setForm({ ...form, [editing ? 'changeNote' : 'description']: e.target.value })
            }
          />

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={saving}>
              Lưu biểu giá
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={historyOpen}
        onClose={() => setHistoryOpen(false)}
        maxWidth="max-w-2xl"
        title="Lịch sử thay đổi biểu giá"
      >
        {histories.length === 0 ? (
          <EmptyState title="Chưa có lịch sử thay đổi" />
        ) : (
          <div className="space-y-2.5 max-h-96 overflow-y-auto text-xs">
            {histories.map((h) => (
              <div
                key={h.id}
                className="rounded-lg border border-ocean-border/15 p-3 bg-ocean-surface/40"
              >
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Badge variant="info">{h.action}</Badge>
                    <strong className="text-ocean-text">{h.tariffCode}</strong>
                  </div>
                  <span className="text-ocean-text/60">{formatDateTime(h.createdAt)}</span>
                </div>
                <div className="mt-1 text-ocean-text/80">
                  Người thực hiện: <strong>{h.changedByName || 'Hệ thống'}</strong>
                  {h.note && ` — ${h.note}`}
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </>
  );
}

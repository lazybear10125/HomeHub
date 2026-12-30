import { useCallback, useEffect, useState } from 'react';
import { Edit2, History, Plus, Power, Trash2 } from 'lucide-react';
import { utilityApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { confirmAction } from '../../utils/swal';
import {
  extractApiError,
  formatCurrency,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import { Badge, Button, Card, EmptyState, Input, Select, Textarea } from '../ui';
import { Modal } from '../modal';

const emptyTier = (order = 1, minUnits = 0) => ({
  tierOrder: order,
  label: `Bậc ${order}`,
  minUnits: String(minUnits),
  maxUnits: '',
  unitPrice: '',
});

export function UtilityTariffPanel({ onTariffChanged }) {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canEditTariff = hasAnyRole(['ADMIN', 'ACCOUNTANT']);

  const [tariffs, setTariffs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [saving, setSaving] = useState(false);

  const [historyOpen, setHistoryOpen] = useState(false);
  const [histories, setHistories] = useState([]);

  const [form, setForm] = useState({
    code: '',
    name: '',
    utilityType: 'ELECTRICITY',
    pricingMethod: 'TIERED',
    fixedUnitPrice: '',
    vatPercent: '8',
    surchargePercent: '0',
    surchargeFixed: '0',
    effectiveFrom: new Date().toISOString().slice(0, 10),
    effectiveTo: '',
    active: true,
    description: '',
    changeNote: '',
    tiers: [emptyTier(1, 0)],
  });

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setTariffs((await utilityApi.tariffs()) || []);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [toast]);

  useEffect(() => {
    load();
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    setForm({
      code: '',
      name: '',
      utilityType: 'ELECTRICITY',
      pricingMethod: 'TIERED',
      fixedUnitPrice: '',
      vatPercent: '8',
      surchargePercent: '0',
      surchargeFixed: '0',
      effectiveFrom: new Date().toISOString().slice(0, 10),
      effectiveTo: '',
      active: true,
      description: '',
      changeNote: '',
      tiers: [
        { tierOrder: 1, label: 'Bậc 1 (0 - 50)', minUnits: '0', maxUnits: '50', unitPrice: '' },
        { tierOrder: 2, label: 'Bậc 2 (50 - 100)', minUnits: '50', maxUnits: '100', unitPrice: '' },
        {
          tierOrder: 3,
          label: 'Bậc 3 (100 trở lên)',
          minUnits: '100',
          maxUnits: '',
          unitPrice: '',
        },
      ],
    });
    setModalOpen(true);
  };

  const openEdit = (t) => {
    setEditing(t);
    setForm({
      code: t.code,
      name: t.name,
      utilityType: t.utilityType,
      pricingMethod: t.pricingMethod,
      fixedUnitPrice: t.fixedUnitPrice != null ? String(t.fixedUnitPrice) : '',
      vatPercent: String(t.vatPercent ?? 0),
      surchargePercent: String(t.surchargePercent ?? 0),
      surchargeFixed: String(t.surchargeFixed ?? 0),
      effectiveFrom: t.effectiveFrom || '',
      effectiveTo: t.effectiveTo || '',
      active: Boolean(t.active),
      description: t.description || '',
      changeNote: '',
      tiers: t.tiers?.length
        ? t.tiers.map((tr) => ({
            tierOrder: tr.tierOrder,
            label: tr.label || `Bậc ${tr.tierOrder}`,
            minUnits: String(tr.minUnits),
            maxUnits: tr.maxUnits != null ? String(tr.maxUnits) : '',
            unitPrice: String(tr.unitPrice),
          }))
        : [emptyTier(1, 0)],
    });
    setModalOpen(true);
  };

  const openHistory = async (tariffId = null) => {
    try {
      setHistories((await utilityApi.tariffHistory(tariffId)) || []);
      setHistoryOpen(true);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const addTier = () => {
    setForm((prev) => {
      const last = prev.tiers[prev.tiers.length - 1];
      const nextMin = last?.maxUnits ? Number(last.maxUnits) : 0;
      const nextOrder = prev.tiers.length + 1;
      return {
        ...prev,
        tiers: [...prev.tiers, emptyTier(nextOrder, nextMin)],
      };
    });
  };

  const removeTier = (idx) => {
    setForm((prev) => {
      if (prev.tiers.length <= 1) return prev;
      const updated = prev.tiers
        .filter((_, i) => i !== idx)
        .map((t, i) => ({ ...t, tierOrder: i + 1 }));
      return { ...prev, tiers: updated };
    });
  };

  const updateTier = (idx, field, val) => {
    setForm((prev) => ({
      ...prev,
      tiers: prev.tiers.map((t, i) => (i === idx ? { ...t, [field]: val } : t)),
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload = {
        code: form.code.trim(),
        name: form.name.trim(),
        utilityType: form.utilityType,
        pricingMethod: form.pricingMethod,
        fixedUnitPrice: form.pricingMethod === 'FLAT' ? Number(form.fixedUnitPrice) : null,
        vatPercent: Number(form.vatPercent || 0),
        surchargePercent: Number(form.surchargePercent || 0),
        surchargeFixed: Number(form.surchargeFixed || 0),
        effectiveFrom: form.effectiveFrom,
        effectiveTo: form.effectiveTo || null,
        active: form.active,
        description: form.description || null,
        changeNote: form.changeNote || null,
        tiers:
          form.pricingMethod === 'TIERED'
            ? form.tiers.map((t, idx) => ({
                tierOrder: idx + 1,
                label: t.label || `Bậc ${idx + 1}`,
                minUnits: Number(t.minUnits),
                maxUnits: t.maxUnits !== '' && t.maxUnits != null ? Number(t.maxUnits) : null,
                unitPrice: Number(t.unitPrice),
              }))
            : [],
      };
      if (editing) {
        await utilityApi.updateTariff(editing.id, payload);
        toast.success('Đã cập nhật biểu giá (hóa đơn đã phát hành vẫn giữ nguyên)');
      } else {
        await utilityApi.createTariff(payload);
        toast.success('Đã tạo biểu giá mới');
      }
      setModalOpen(false);
      await load();
      onTariffChanged?.();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSaving(false);
    }
  };

  const handleToggle = async (t) => {
    const ok = await confirmAction({
      title: `${t.active ? 'Ngừng áp dụng' : 'Kích hoạt'} biểu giá ${t.code}?`,
      text: 'Thay đổi trạng thái chỉ áp dụng cho các kỳ chưa lập hóa đơn; hóa đơn đã phát hành không bị thay đổi.',
      confirmText: 'Xác nhận',
    });
    if (!ok) return;
    try {
      await utilityApi.toggleTariff(t.id, !t.active);
      toast.success(t.active ? 'Đã ngừng áp dụng biểu giá' : 'Đã kích hoạt biểu giá');
      await load();
      onTariffChanged?.();
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-lg font-semibold text-ocean-text">Biểu giá Điện – Nước chính thức</h3>
          <p className="text-xs text-ocean-text/65">
            Thiết lập đơn giá cố định hoặc bậc thang, VAT, phụ phí và hiệu lực áp dụng. Không tự sửa
            ngược hóa đơn đã phát hành.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" size="sm" onClick={() => openHistory(null)}>
            <History className="h-4 w-4" /> Lịch sử thay đổi giá
          </Button>
          {canEditTariff && (
            <Button size="sm" onClick={openCreate}>
              <Plus className="h-4 w-4" /> Thêm biểu giá
            </Button>
          )}
        </div>
      </div>

      {loading ? (
        <div className="text-sm text-ocean-text/60 py-6 text-center">Đang tải biểu giá...</div>
      ) : tariffs.length === 0 ? (
        <Card>
          <EmptyState
            title="Chưa có biểu giá chính thức"
            description="Quản trị viên hoặc Kế toán cần nhập biểu giá điện/nước chính thức trước khi tính tiền tự động theo biểu giá."
          />
        </Card>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {tariffs.map((t) => (
            <Card key={t.id}>
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-semibold text-ocean-text">{t.name}</span>
                    <Badge variant="info">{t.code}</Badge>
                    <Badge variant={t.utilityType === 'ELECTRICITY' ? 'warning' : 'primary'}>
                      {t.utilityType === 'ELECTRICITY' ? 'Điện' : 'Nước'}
                    </Badge>
                    <Badge variant={t.active ? 'success' : 'neutral'}>
                      {t.active ? 'Đang áp dụng' : 'Ngừng áp dụng'}
                    </Badge>
                  </div>
                  <div className="text-xs text-ocean-text/65 mt-1">
                    Hiệu lực: <strong>{formatDate(t.effectiveFrom)}</strong>
                    {t.effectiveTo ? ` → ${formatDate(t.effectiveTo)}` : ' → Không thời hạn'}
                    {' · '}VAT: <strong>{t.vatPercent}%</strong>
                    {Number(t.surchargePercent) > 0 && ` · Phụ phí: ${t.surchargePercent}%`}
                    {Number(t.surchargeFixed) > 0 &&
                      ` · Phụ thu cố định: ${formatCurrency(t.surchargeFixed)}`}
                  </div>
                </div>
                <div className="flex items-center gap-1">
                  <Button
                    size="sm"
                    variant="ghost"
                    onClick={() => openHistory(t.id)}
                    title="Lịch sử"
                  >
                    <History className="h-3.5 w-3.5" />
                  </Button>
                  {canEditTariff && (
                    <>
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => openEdit(t)}
                        title="Chỉnh sửa"
                      >
                        <Edit2 className="h-3.5 w-3.5" />
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => handleToggle(t)}
                        title={t.active ? 'Ngừng' : 'Kích hoạt'}
                      >
                        <Power
                          className={`h-3.5 w-3.5 ${t.active ? 'text-semantic-danger' : 'text-semantic-success'}`}
                        />
                      </Button>
                    </>
                  )}
                </div>
              </div>

              <div className="mt-3 pt-3 border-t border-ocean-border/10 text-xs">
                {t.pricingMethod === 'FLAT' ? (
                  <div>
                    Đơn giá cố định:{' '}
                    <strong className="text-ocean-primary-strong">
                      {formatCurrency(t.fixedUnitPrice)}
                    </strong>{' '}
                    / {t.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}
                  </div>
                ) : (
                  <div className="space-y-1">
                    {(t.tiers || []).map((tier) => (
                      <div key={tier.tierOrder} className="flex justify-between text-ocean-text/80">
                        <span>
                          {tier.label || `Bậc ${tier.tierOrder}`}: {tier.minUnits} →{' '}
                          {tier.maxUnits != null ? tier.maxUnits : 'trở lên'}
                        </span>
                        <strong>{formatCurrency(tier.unitPrice)}</strong>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </Card>
          ))}
        </div>
      )}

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
    </div>
  );
}

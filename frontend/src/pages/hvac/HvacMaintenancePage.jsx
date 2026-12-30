import { useCallback, useEffect, useState } from 'react';
import { AlertTriangle, ClipboardCheck, Edit2, Plus, Trash2 } from 'lucide-react';
import { hvacApi, usersApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import {
  extractApiError,
  formatCurrency,
  formatDate,
  formatDateTime,
  MAINTENANCE_RESULT_META,
  PRIORITY_META,
} from '../../utils/formatters';
import {
  HVAC_MAINTENANCE_STATUS_META,
  HVAC_MAINTENANCE_TYPE_LABELS,
} from '../../utils/hvac-helpers';
import { Badge, Button, Card, Select } from '../../components/ui';
import { DataTable, Pagination } from '../../components/data-table';
import { HvacMaintenanceModals } from '../../components/hvac/HvacMaintenanceModals';

export function HvacMaintenancePage() {
  const { hasAnyRole } = useAuth();
  const canManage = hasAnyRole(['ADMIN', 'MANAGER']);
  const canRecord = hasAnyRole(['ADMIN', 'MANAGER', 'TECHNICIAN']);

  const [tab, setTab] = useState('PLANS');
  const [plans, setPlans] = useState([]);
  const [planPage, setPlanPage] = useState(0);
  const [planTotalPages, setPlanTotalPages] = useState(0);
  const [planTotalElements, setPlanTotalElements] = useState(0);

  const [history, setHistory] = useState([]);
  const [histPage, setHistPage] = useState(0);
  const [histTotalPages, setHistTotalPages] = useState(0);
  const [histTotalElements, setHistTotalElements] = useState(0);

  const [alerts, setAlerts] = useState([]);
  const [equipmentList, setEquipmentList] = useState([]);
  const [technicians, setTechnicians] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [planModalOpen, setPlanModalOpen] = useState(false);
  const [editingPlan, setEditingPlan] = useState(null);
  const [planForm, setPlanForm] = useState({
    equipmentId: '',
    assignedTechnicianId: '',
    maintenanceType: 'PREVENTIVE',
    scheduledDate: new Date().toISOString().slice(0, 10),
    priority: 'MEDIUM',
    status: 'PLANNED',
    description: '',
  });

  const [recordModalOpen, setRecordModalOpen] = useState(false);
  const [recordForm, setRecordForm] = useState({
    equipmentId: '',
    planId: '',
    description: '',
    result: 'COMPLETED',
    cost: '0',
    duration: '60',
    notes: '',
  });

  const [submitting, setSubmitting] = useState(false);

  const loadPlans = async (p = planPage) => {
    const res = await hvacApi.maintenancePlans({
      status: statusFilter || undefined,
      page: p,
      size: 8,
    });
    setPlans(res.content || []);
    setPlanPage(res.page || 0);
    setPlanTotalPages(res.totalPages || 0);
    setPlanTotalElements(res.totalElements || 0);
  };

  const loadHistory = async (p = histPage) => {
    const res = await hvacApi.maintenanceHistory({ page: p, size: 8 });
    setHistory(res.content || []);
    setHistPage(res.page || 0);
    setHistTotalPages(res.totalPages || 0);
    setHistTotalElements(res.totalElements || 0);
  };

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      await Promise.all([
        hvacApi
          .maintenancePlans({ status: statusFilter || undefined, page: 0, size: 8 })
          .then((res) => {
            setPlans(res.content || []);
            setPlanPage(res.page || 0);
            setPlanTotalPages(res.totalPages || 0);
            setPlanTotalElements(res.totalElements || 0);
          }),
        hvacApi.maintenanceHistory({ page: 0, size: 8 }).then((res) => {
          setHistory(res.content || []);
          setHistPage(res.page || 0);
          setHistTotalPages(res.totalPages || 0);
          setHistTotalElements(res.totalElements || 0);
        }),
        hasAnyRole(['ADMIN', 'MANAGER', 'TECHNICIAN'])
          ? hvacApi
              .maintenanceAlerts()
              .then(setAlerts)
              .catch(() => {})
          : Promise.resolve(),
        hasAnyRole(['ADMIN', 'MANAGER', 'TECHNICIAN'])
          ? hvacApi
              .listEquipment({ page: 0, size: 100 })
              .then((r) => setEquipmentList(r.content || []))
              .catch(() => {})
          : Promise.resolve(),
        canManage
          ? usersApi
              .technicians()
              .then((list) => setTechnicians(list || []))
              .catch(() => {})
          : Promise.resolve(),
      ]);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [statusFilter, canManage, hasAnyRole]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const openCreatePlan = () => {
    setEditingPlan(null);
    setPlanForm({
      equipmentId: equipmentList[0]?.id ? String(equipmentList[0].id) : '',
      assignedTechnicianId: technicians[0]?.id ? String(technicians[0].id) : '',
      maintenanceType: 'PREVENTIVE',
      scheduledDate: new Date().toISOString().slice(0, 10),
      priority: 'MEDIUM',
      status: 'PLANNED',
      description: '',
    });
    setPlanModalOpen(true);
  };

  const openEditPlan = (p) => {
    setEditingPlan(p);
    setPlanForm({
      equipmentId: String(p.equipmentId),
      assignedTechnicianId: p.assignedTechnicianId ? String(p.assignedTechnicianId) : '',
      maintenanceType: p.maintenanceType,
      scheduledDate: p.scheduledDate,
      priority: p.priority,
      status: p.status,
      description: p.description,
    });
    setPlanModalOpen(true);
  };

  const handleSavePlan = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const payload = {
        ...planForm,
        equipmentId: Number(planForm.equipmentId),
        assignedTechnicianId: planForm.assignedTechnicianId
          ? Number(planForm.assignedTechnicianId)
          : null,
      };
      if (editingPlan) {
        await hvacApi.updateMaintenancePlan(editingPlan.id, payload);
        authToast.success('Đã cập nhật kế hoạch bảo trì HVAC');
      } else {
        await hvacApi.createMaintenancePlan(payload);
        authToast.success('Đã tạo kế hoạch bảo trì HVAC');
      }
      setPlanModalOpen(false);
      await loadAll();
    } catch (err) {
      await authAlert.error({ title: 'Không thể lưu kế hoạch', text: mapAuthApiError(err) });
    } finally {
      setSubmitting(false);
    }
  };

  const handleCancelPlan = async (p) => {
    const ok = await authAlert.confirm({
      title: `Hủy kế hoạch bảo trì ${p.equipmentCode}?`,
      text: 'Kế hoạch sẽ chuyển sang trạng thái Đã hủy.',
    });
    if (!ok) return;
    try {
      await hvacApi.cancelMaintenancePlan(p.id);
      authToast.success('Đã hủy kế hoạch bảo trì');
      await loadAll();
    } catch (err) {
      await authAlert.error({ title: 'Không thể hủy kế hoạch', text: mapAuthApiError(err) });
    }
  };

  const openRecordModal = (plan = null) => {
    setRecordForm({
      equipmentId: plan
        ? String(plan.equipmentId)
        : equipmentList[0]?.id
          ? String(equipmentList[0].id)
          : '',
      planId: plan ? String(plan.id) : '',
      description: plan ? plan.description : '',
      result: 'COMPLETED',
      cost: '0',
      duration: '60',
      notes: '',
    });
    setRecordModalOpen(true);
  };

  const handleSaveRecord = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await hvacApi.recordMaintenanceResult({
        equipmentId: Number(recordForm.equipmentId),
        planId: recordForm.planId ? Number(recordForm.planId) : null,
        description: recordForm.description,
        result: recordForm.result,
        cost: Number(recordForm.cost || 0),
        duration: recordForm.duration ? Number(recordForm.duration) : 60,
        notes: recordForm.notes,
      });
      authToast.success('Đã ghi nhận kết quả bảo trì HVAC');
      setRecordModalOpen(false);
      await loadAll();
    } catch (err) {
      await authAlert.error({ title: 'Không thể ghi nhận kết quả', text: mapAuthApiError(err) });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Bảo trì thiết bị HVAC</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Lập kế hoạch, phân công kỹ thuật viên và ghi nhận lịch sử bảo trì (chi phí mô phỏng)
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {canManage && (
            <Button
              variant="secondary"
              onClick={openCreatePlan}
              disabled={equipmentList.length === 0}
            >
              <Plus className="h-4 w-4" /> Tạo kế hoạch bảo trì
            </Button>
          )}
          {canRecord && (
            <Button onClick={() => openRecordModal(null)} disabled={equipmentList.length === 0}>
              <ClipboardCheck className="h-4 w-4" /> Ghi nhận kết quả
            </Button>
          )}
        </div>
      </div>

      {alerts.length > 0 && (
        <div className="rounded-lg border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900 flex items-start gap-2">
          <AlertTriangle className="h-4 w-4 text-amber-600 shrink-0 mt-0.5" />
          <div>
            <strong>Cảnh báo bảo trì sắp đến hạn / quá hạn ({alerts.length}):</strong>{' '}
            {alerts.map((a) => `${a.equipmentCode} (${formatDate(a.scheduledDate)})`).join(', ')}
          </div>
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex gap-2">
          <Button
            size="sm"
            variant={tab === 'PLANS' ? 'primary' : 'secondary'}
            onClick={() => setTab('PLANS')}
          >
            Kế hoạch bảo trì ({planTotalElements})
          </Button>
          <Button
            size="sm"
            variant={tab === 'HISTORY' ? 'primary' : 'secondary'}
            onClick={() => setTab('HISTORY')}
          >
            Lịch sử & Chi phí mô phỏng ({histTotalElements})
          </Button>
        </div>
        {tab === 'PLANS' && (
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-48"
          >
            <option value="">Tất cả trạng thái</option>
            {Object.entries(HVAC_MAINTENANCE_STATUS_META).map(([k, v]) => (
              <option key={k} value={k}>
                {v.label}
              </option>
            ))}
          </Select>
        )}
      </div>

      {tab === 'PLANS' ? (
        <Card>
          <DataTable
            compact
            data={plans}
            loading={loading}
            error={error}
            onRetry={loadAll}
            emptyTitle="Chưa có kế hoạch bảo trì HVAC"
            columns={[
              {
                key: 'equipmentCode',
                title: 'Thiết bị',
                render: (p) => (
                  <div>
                    <div className="font-semibold text-ocean-primary-strong">{p.equipmentCode}</div>
                    <div className="text-xs text-ocean-text/70">{p.equipmentName}</div>
                  </div>
                ),
              },
              {
                key: 'maintenanceType',
                title: 'Loại',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (p) => HVAC_MAINTENANCE_TYPE_LABELS[p.maintenanceType] || p.maintenanceType,
              },
              {
                key: 'scheduledDate',
                title: 'Ngày dự kiến',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (p) => (
                  <div className="flex items-center gap-1.5">
                    <span>{formatDate(p.scheduledDate)}</span>
                    {p.overdue && <Badge variant="danger">Quá hạn</Badge>}
                    {p.dueSoon && !p.overdue && <Badge variant="warning">Sắp đến hạn</Badge>}
                  </div>
                ),
              },
              {
                key: 'assignedTechnicianName',
                title: 'Kỹ thuật viên',
                render: (p) => p.assignedTechnicianName || 'Chưa phân công',
              },
              {
                key: 'priority',
                title: 'Ưu tiên',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (p) => {
                  const m = PRIORITY_META[p.priority] || { label: p.priority, variant: 'neutral' };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
              {
                key: 'status',
                title: 'Trạng thái',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (p) => {
                  const m = HVAC_MAINTENANCE_STATUS_META[p.status] || {
                    label: p.status,
                    variant: 'neutral',
                  };
                  return <Badge variant={m.variant}>{m.label}</Badge>;
                },
              },
              ...(canRecord
                ? [
                    {
                      key: 'actions',
                      title: 'Thao tác',
                      className: 'whitespace-nowrap',
                      tdClassName: 'whitespace-nowrap',
                      render: (p) => (
                        <div className="flex items-center gap-1">
                          {p.status !== 'COMPLETED' && p.status !== 'CANCELLED' && (
                            <Button
                              size="sm"
                              variant="success"
                              className="!px-2 !gap-1"
                              onClick={() => openRecordModal(p)}
                            >
                              <ClipboardCheck className="h-3.5 w-3.5" /> Hoàn thành
                            </Button>
                          )}
                          {canManage && p.status !== 'COMPLETED' && p.status !== 'CANCELLED' && (
                            <>
                              <Button
                                size="sm"
                                variant="ghost"
                                className="!px-2"
                                onClick={() => openEditPlan(p)}
                              >
                                <Edit2 className="h-3.5 w-3.5" />
                              </Button>
                              <Button
                                size="sm"
                                variant="ghost"
                                className="!px-2"
                                onClick={() => handleCancelPlan(p)}
                              >
                                <Trash2 className="h-3.5 w-3.5 text-semantic-danger" />
                              </Button>
                            </>
                          )}
                        </div>
                      ),
                    },
                  ]
                : []),
            ]}
          />
          <Pagination
            page={planPage}
            totalPages={planTotalPages}
            totalElements={planTotalElements}
            onPageChange={(p) => loadPlans(p)}
          />
        </Card>
      ) : (
        <Card>
          <DataTable
            compact
            data={history}
            loading={loading}
            error={error}
            onRetry={loadAll}
            emptyTitle="Chưa có lịch sử bảo trì HVAC"
            columns={[
              {
                key: 'maintenanceDate',
                title: 'Thời gian',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (h) => formatDateTime(h.maintenanceDate),
              },
              {
                key: 'equipmentCode',
                title: 'Thiết bị',
                render: (h) => <strong>{h.equipmentCode}</strong>,
              },
              {
                key: 'technicianName',
                title: 'Kỹ thuật viên',
                render: (h) => h.technicianName || '—',
              },
              { key: 'description', title: 'Nội dung' },
              {
                key: 'result',
                title: 'Kết quả',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (h) => {
                  const meta = MAINTENANCE_RESULT_META[h.result] || {
                    label: h.result || '—',
                    variant: 'neutral',
                  };
                  return <Badge variant={meta.variant}>{meta.label}</Badge>;
                },
              },
              {
                key: 'cost',
                title: 'Chi phí mô phỏng',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap font-semibold',
                render: (h) => formatCurrency(h.cost),
              },
              {
                key: 'duration',
                title: 'Thời lượng',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (h) => (h.duration ? `${h.duration} phút` : '—'),
              },
            ]}
          />
          <Pagination
            page={histPage}
            totalPages={histTotalPages}
            totalElements={histTotalElements}
            onPageChange={(p) => loadHistory(p)}
          />
        </Card>
      )}

      <HvacMaintenanceModals
        editingPlan={editingPlan}
        equipmentList={equipmentList}
        handleSavePlan={handleSavePlan}
        handleSaveRecord={handleSaveRecord}
        planForm={planForm}
        planModalOpen={planModalOpen}
        recordForm={recordForm}
        recordModalOpen={recordModalOpen}
        setPlanForm={setPlanForm}
        setPlanModalOpen={setPlanModalOpen}
        setRecordForm={setRecordForm}
        setRecordModalOpen={setRecordModalOpen}
        submitting={submitting}
        technicians={technicians}
      />
    </div>
  );
}

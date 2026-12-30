import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  Camera,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Play,
  Send,
  Wrench,
} from 'lucide-react';
import { inspectionApi, workforceApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime, PRIORITY_META } from '../../utils/formatters';
import {
  Badge,
  Button,
  Card,
  ErrorState,
  Input,
  LoadingState,
  Select,
  Textarea,
} from '../../components/ui';
import { SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';
import { FileUpload } from '../../components/file-upload';
import { INSPECTION_WORK_TYPE_LABELS } from '../shared/inspections-page';

const KANBAN_COLUMNS = [
  { key: 'PENDING_ACCEPTANCE', label: 'Chờ tiếp nhận', badgeVariant: 'info', icon: Wrench },
  { key: 'IN_PROGRESS', label: 'Đang xử lý', badgeVariant: 'warning', icon: Clock },
  {
    key: 'PENDING_INSPECTION',
    label: 'Chờ nghiệm thu',
    badgeVariant: 'primary',
    icon: ClipboardCheck,
  },
  { key: 'COMPLETED', label: 'Hoàn thành', badgeVariant: 'success', icon: CheckCircle2 },
];

export function TechnicianDashboardPage() {
  const toast = useToast();
  const navigate = useNavigate();

  const [board, setBoard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [keyword, setKeyword] = useState('');
  const [priorityFilter, setPriorityFilter] = useState('');
  const [stageFilter, setStageFilter] = useState('');
  const [overdueOnly, setOverdueOnly] = useState(false);
  const [mobileTab, setMobileTab] = useState('PENDING_ACCEPTANCE');

  const [activeTask, setActiveTask] = useState(null);
  const [execForm, setExecForm] = useState({
    initialCondition: '',
    repairLog: '',
    materialsUsed: '',
    beforeImageUrl: '',
    afterImageUrl: '',
  });
  const [savingTask, setSavingTask] = useState(false);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setBoard(await workforceApi.kanban());
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openTaskModal = (item) => {
    setActiveTask(item);
    setExecForm({
      initialCondition: item.initialCondition || '',
      repairLog: item.repairLog || '',
      materialsUsed: item.materialsUsed || '',
      beforeImageUrl: item.beforeImageUrl || '',
      afterImageUrl: item.afterImageUrl || '',
    });
  };

  const handleStageTransition = async (item, targetStage, formOverride = null) => {
    if (item.sourceType === 'INSPECTION') {
      navigate(`/technician/inspections/${item.sourceId}`);
      return;
    }
    setSavingTask(true);
    try {
      const payload = {
        targetStage,
        ...(formOverride || {}),
      };
      await workforceApi.updateKanbanStage(item.sourceType, item.sourceId, payload);
      toast.success('Đã cập nhật trạng thái công việc');
      setActiveTask(null);
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSavingTask(false);
    }
  };

  const handleCreateInspectionFromTask = async (item) => {
    setSavingTask(true);
    try {
      await workforceApi.updateKanbanStage(item.sourceType, item.sourceId, {
        targetStage: 'PENDING_INSPECTION',
        ...execForm,
      });
      const created = await inspectionApi.create({
        title: `Nghiệm thu: ${item.title}`,
        workType: 'GENERAL_REPAIR',
        complaintId: item.sourceType === 'COMPLAINT' ? item.sourceId : undefined,
        locationDetail: item.areaFloorLabel || undefined,
        executionSummary: execForm.repairLog?.trim() || item.title,
        evidenceImages: [execForm.beforeImageUrl, execForm.afterImageUrl].filter(Boolean),
        autoGenerateChecklist: true,
      });
      toast.success('Đã tạo yêu cầu nghiệm thu & chuyển sang trang checklist');
      setActiveTask(null);
      navigate(`/technician/inspections/${created.id}`);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSavingTask(false);
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!board) return null;

  const filteredItems = (board.items || []).filter((item) => {
    const kw = keyword.trim().toLowerCase();
    const matchKw =
      !kw ||
      item.code?.toLowerCase().includes(kw) ||
      item.title?.toLowerCase().includes(kw) ||
      item.areaFloorLabel?.toLowerCase().includes(kw);
    const matchPriority = !priorityFilter || item.priority === priorityFilter;
    const matchStage = !stageFilter || item.stage === stageFilter;
    const matchOverdue = !overdueOnly || item.overdue;
    return matchKw && matchPriority && matchStage && matchOverdue;
  });

  const grouped = KANBAN_COLUMNS.reduce((acc, col) => {
    acc[col.key] = filteredItems.filter((i) => i.stage === col.key);
    return acc;
  }, {});

  const renderCard = (item) => {
    const priMeta = PRIORITY_META[item.priority] || {
      label: item.priority || 'Bình thường',
      variant: 'neutral',
    };
    return (
      <div
        key={`${item.sourceType}-${item.sourceId}`}
        onClick={() => openTaskModal(item)}
        className={`rounded-lg border p-3 bg-white cursor-pointer transition-shadow hover:shadow-md space-y-2 ${
          item.overdue
            ? 'border-red-300 bg-red-50/40'
            : item.priority === 'URGENT' || item.priority === 'HIGH'
              ? 'border-amber-300'
              : 'border-ocean-border/15'
        }`}
      >
        <div className="flex items-center justify-between gap-2">
          <span className="text-xs font-bold text-ocean-primary-strong">{item.code}</span>
          <div className="flex items-center gap-1">
            {item.overdue && <Badge variant="danger">Quá hạn</Badge>}
            <Badge variant={priMeta.variant}>{priMeta.label}</Badge>
          </div>
        </div>
        <div className="font-semibold text-sm text-ocean-text line-clamp-2">{item.title}</div>
        <div className="text-xs text-ocean-text/70 space-y-0.5">
          <div>
            {INSPECTION_WORK_TYPE_LABELS[item.workTypeLabel] || item.workTypeLabel} ·{' '}
            {item.areaFloorLabel || 'Tòa nhà'}
          </div>
          {item.assetLabel && <div className="truncate">Thiết bị: {item.assetLabel}</div>}
          {item.dueDate && <div>Hạn: {formatDateTime(item.dueDate)}</div>}
          {item.assignedByName && <div>Giao bởi: {item.assignedByName}</div>}
        </div>
        <div className="pt-1 flex flex-wrap items-center justify-between gap-2 border-t border-ocean-border/10">
          {item.stage === 'PENDING_ACCEPTANCE' && item.sourceType === 'COMPLAINT' && (
            <Button
              size="sm"
              className="w-full sm:w-auto min-h-[38px]"
              onClick={(e) => {
                e.stopPropagation();
                handleStageTransition(item, 'IN_PROGRESS');
              }}
            >
              <Play className="h-3.5 w-3.5" /> Tiếp nhận & Bắt đầu
            </Button>
          )}
          {item.stage === 'IN_PROGRESS' && (
            <Button
              size="sm"
              variant="secondary"
              className="w-full sm:w-auto min-h-[38px]"
              onClick={(e) => {
                e.stopPropagation();
                if (item.sourceType === 'INSPECTION') {
                  navigate(`/technician/inspections/${item.sourceId}`);
                } else {
                  openTaskModal(item);
                }
              }}
            >
              <ArrowRight className="h-3.5 w-3.5" /> Cập nhật / Gửi NT
            </Button>
          )}
          {item.sourceType === 'INSPECTION' && item.stage !== 'PENDING_ACCEPTANCE' && (
            <Button
              size="sm"
              variant="secondary"
              className="w-full sm:w-auto min-h-[38px]"
              onClick={(e) => {
                e.stopPropagation();
                navigate(`/technician/inspections/${item.sourceId}`);
              }}
            >
              Mở hồ sơ nghiệm thu
            </Button>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            Không gian làm việc Kỹ thuật viên
          </h1>
          <p className="text-sm text-ocean-text/65 mt-0.5">
            Theo dõi công việc theo Kanban & thực hiện xử lý nhanh trên thiết bị di động
          </p>
        </div>
      </div>

      {/* Compact 1-row clickable stats bar */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
        <button
          type="button"
          onClick={() => {
            setStageFilter('');
            setOverdueOnly(false);
          }}
          className={`text-left rounded-lg border px-3 py-2.5 transition-colors ${
            !stageFilter && !overdueOnly
              ? 'border-ocean-primary bg-ocean-primary/5'
              : 'border-ocean-border/15 bg-white'
          }`}
        >
          <div className="text-xs text-ocean-text/60">Tổng công việc</div>
          <div className="text-xl font-bold text-ocean-text">{board.totalTasks}</div>
        </button>
        <button
          type="button"
          onClick={() => {
            setStageFilter('IN_PROGRESS');
            setOverdueOnly(false);
            setMobileTab('IN_PROGRESS');
          }}
          className={`text-left rounded-lg border px-3 py-2.5 transition-colors ${
            stageFilter === 'IN_PROGRESS'
              ? 'border-amber-500 bg-amber-50'
              : 'border-ocean-border/15 bg-white'
          }`}
        >
          <div className="text-xs text-ocean-text/60">Đang xử lý</div>
          <div className="text-xl font-bold text-amber-600">{board.inProgressCount}</div>
        </button>
        <button
          type="button"
          onClick={() => {
            setStageFilter('PENDING_INSPECTION');
            setOverdueOnly(false);
            setMobileTab('PENDING_INSPECTION');
          }}
          className={`text-left rounded-lg border px-3 py-2.5 transition-colors ${
            stageFilter === 'PENDING_INSPECTION'
              ? 'border-ocean-primary bg-ocean-primary/5'
              : 'border-ocean-border/15 bg-white'
          }`}
        >
          <div className="text-xs text-ocean-text/60">Chờ nghiệm thu</div>
          <div className="text-xl font-bold text-ocean-primary">{board.pendingInspectionCount}</div>
        </button>
        <button
          type="button"
          onClick={() => {
            setStageFilter('');
            setOverdueOnly((prev) => !prev);
          }}
          className={`text-left rounded-lg border px-3 py-2.5 transition-colors ${
            overdueOnly ? 'border-red-500 bg-red-50' : 'border-ocean-border/15 bg-white'
          }`}
        >
          <div className="text-xs text-ocean-text/60 flex items-center gap-1">
            <AlertTriangle className="h-3.5 w-3.5 text-red-500" /> Quá hạn
          </div>
          <div className="text-xl font-bold text-red-600">{board.overdueCount}</div>
        </button>
      </div>

      <Card className="p-3">
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã công việc, tên công việc, khu vực..."
        >
          <Select
            value={priorityFilter}
            onChange={(e) => setPriorityFilter(e.target.value)}
            className="w-40"
          >
            <option value="">Mọi ưu tiên</option>
            <option value="URGENT">Khẩn cấp</option>
            <option value="HIGH">Cao</option>
            <option value="MEDIUM">Trung bình</option>
            <option value="LOW">Thấp</option>
          </Select>
          <Select
            value={stageFilter}
            onChange={(e) => setStageFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Tất cả trạng thái</option>
            {KANBAN_COLUMNS.map((c) => (
              <option key={c.key} value={c.key}>
                {c.label}
              </option>
            ))}
          </Select>
        </SearchFilterBar>
      </Card>

      {/* Mobile Tabs (< md) */}
      <div className="md:hidden space-y-3">
        <div className="grid grid-cols-2 gap-2">
          {KANBAN_COLUMNS.map((col) => {
            const count = grouped[col.key]?.length || 0;
            const active = mobileTab === col.key;
            return (
              <button
                key={col.key}
                type="button"
                onClick={() => setMobileTab(col.key)}
                className={`rounded-lg border px-3 py-2.5 text-xs font-semibold flex items-center justify-between ${
                  active
                    ? 'border-ocean-primary bg-ocean-primary text-white'
                    : 'border-ocean-border/20 bg-white text-ocean-text'
                }`}
              >
                <span>{col.label}</span>
                <span
                  className={`px-1.5 py-0.5 rounded-full text-[11px] ${active ? 'bg-white/20' : 'bg-ocean-surface-muted'}`}
                >
                  {count}
                </span>
              </button>
            );
          })}
        </div>
        <div className="space-y-3">
          {(grouped[mobileTab] || []).length === 0 ? (
            <div className="rounded-lg border border-ocean-border/15 bg-white p-6 text-center text-sm text-ocean-text/60">
              Không có công việc nào trong mục này
            </div>
          ) : (
            (grouped[mobileTab] || []).map(renderCard)
          )}
        </div>
      </div>

      {/* Desktop / Tablet 4-Column Kanban (md+) */}
      <div className="hidden md:grid md:grid-cols-2 xl:grid-cols-4 gap-4 items-start">
        {KANBAN_COLUMNS.map((col) => {
          const ColIcon = col.icon;
          const list = grouped[col.key] || [];
          return (
            <div
              key={col.key}
              className="rounded-xl border border-ocean-border/15 bg-ocean-surface-muted/35 p-3 space-y-3"
            >
              <div className="flex items-center justify-between gap-2 pb-2 border-b border-ocean-border/15">
                <span className="font-semibold text-xs text-ocean-text flex items-center gap-1.5">
                  <ColIcon className="h-4 w-4 text-ocean-primary" /> {col.label}
                </span>
                <Badge variant={col.badgeVariant}>{list.length}</Badge>
              </div>
              <div className="space-y-2.5 min-h-[120px]">
                {list.length === 0 ? (
                  <div className="text-xs text-ocean-text/50 text-center py-6">Trống</div>
                ) : (
                  list.map(renderCard)
                )}
              </div>
            </div>
          );
        })}
      </div>

      {/* Mobile-friendly Task Execution Modal */}
      <Modal
        open={Boolean(activeTask)}
        onClose={() => setActiveTask(null)}
        title={activeTask ? `${activeTask.code} · ${activeTask.title}` : 'Chi tiết công việc'}
        maxWidth="max-w-2xl"
      >
        {activeTask && (
          <div className="space-y-4 text-sm">
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <Badge variant="info">{activeTask.workTypeLabel}</Badge>
              <Badge variant="neutral">{activeTask.areaFloorLabel}</Badge>
              {activeTask.overdue && <Badge variant="danger">Quá hạn</Badge>}
            </div>

            {activeTask.sourceType === 'INSPECTION' ? (
              <div className="space-y-3">
                <p className="text-ocean-text/80">
                  Đây là hồ sơ kiểm tra & nghiệm thu chuyên sâu. Nhấn nút bên dưới để mở trang
                  checklist và phân tích AI.
                </p>
                <Button
                  className="w-full min-h-[44px]"
                  onClick={() => navigate(`/technician/inspections/${activeTask.sourceId}`)}
                >
                  <ClipboardCheck className="h-4 w-4" /> Mở hồ sơ nghiệm thu AI
                </Button>
              </div>
            ) : (
              <div className="space-y-3">
                <Input
                  label="Tình trạng ban đầu (ghi nhận nhanh)"
                  placeholder="VD: CB nhánh bị nhảy, đèn không sáng..."
                  value={execForm.initialCondition}
                  onChange={(e) => setExecForm({ ...execForm, initialCondition: e.target.value })}
                />
                <FileUpload
                  label="Ảnh hiện trạng trước sửa chữa"
                  multiple={false}
                  value={execForm.beforeImageUrl ? [{ url: execForm.beforeImageUrl }] : []}
                  onChange={(files) =>
                    setExecForm({ ...execForm, beforeImageUrl: files?.[0]?.url || '' })
                  }
                />
                <Textarea
                  label="Nhật ký sửa chữa / Kết quả thực hiện"
                  rows={2}
                  placeholder="VD: Đã thay thế CB 16A và kiểm tra cách điện..."
                  value={execForm.repairLog}
                  onChange={(e) => setExecForm({ ...execForm, repairLog: e.target.value })}
                />
                <Input
                  label="Vật tư sử dụng (nếu có)"
                  placeholder="VD: 1 CB 16A, 2m dây điện"
                  value={execForm.materialsUsed}
                  onChange={(e) => setExecForm({ ...execForm, materialsUsed: e.target.value })}
                />
                <FileUpload
                  label="Ảnh sau khi sửa chữa"
                  multiple={false}
                  value={execForm.afterImageUrl ? [{ url: execForm.afterImageUrl }] : []}
                  onChange={(files) =>
                    setExecForm({ ...execForm, afterImageUrl: files?.[0]?.url || '' })
                  }
                />

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 pt-2 border-t border-ocean-border/15">
                  {activeTask.stage === 'PENDING_ACCEPTANCE' && (
                    <Button
                      className="min-h-[44px]"
                      disabled={savingTask}
                      onClick={() => handleStageTransition(activeTask, 'IN_PROGRESS', execForm)}
                    >
                      <Play className="h-4 w-4" /> Tiếp nhận & Bắt đầu xử lý
                    </Button>
                  )}
                  {activeTask.stage === 'IN_PROGRESS' && (
                    <>
                      <Button
                        variant="secondary"
                        className="min-h-[44px]"
                        disabled={savingTask}
                        onClick={() => handleStageTransition(activeTask, 'IN_PROGRESS', execForm)}
                      >
                        <Camera className="h-4 w-4" /> Lưu nhật ký & ảnh
                      </Button>
                      <Button
                        className="min-h-[44px]"
                        disabled={savingTask}
                        onClick={() => handleCreateInspectionFromTask(activeTask)}
                      >
                        <Send className="h-4 w-4" /> Gửi yêu cầu nghiệm thu
                      </Button>
                    </>
                  )}
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}

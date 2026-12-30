import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  Bot,
  CheckCircle2,
  Download,
  FileText,
  History,
  RefreshCw,
  RotateCcw,
  Save,
  Send,
  ShieldAlert,
  XCircle,
} from 'lucide-react';
import { inspectionApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { fileAdapter } from '../../platform';
import { extractApiError, formatDateTime } from '../../utils/formatters';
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
import { FileUpload } from '../../components/file-upload';
import { Modal } from '../../components/modal';
import { INSPECTION_STATUS_META, INSPECTION_WORK_TYPE_LABELS } from './inspections-page';

const RISK_META = {
  LOW: { label: 'Rủi ro thấp', variant: 'success' },
  MEDIUM: { label: 'Rủi ro trung bình', variant: 'warning' },
  HIGH: { label: 'Rủi ro cao', variant: 'danger' },
};

const DECISION_LABELS = {
  PASS: 'Đề xuất ĐẠT nghiệm thu',
  NEEDS_REWORK: 'Đề xuất CẦN KHẮC PHỤC',
  MANUAL_REVIEW: 'Đề xuất XEM XÉT THỦ CÔNG',
};

export function InspectionDetailPage({ technicianMode = false }) {
  const { id } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isManagerOrAdmin = hasAnyRole(['ADMIN', 'MANAGER']);

  const [detail, setDetail] = useState(null);
  const [history, setHistory] = useState([]);
  const [records, setRecords] = useState([]);
  const [checklistEdits, setChecklistEdits] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [savingChecklist, setSavingChecklist] = useState(false);
  const [runningAi, setRunningAi] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [regenerating, setRegenerating] = useState(false);

  const [recordModalOpen, setRecordModalOpen] = useState(false);
  const [recordForm, setRecordForm] = useState({ title: '', content: '', managerNote: '' });
  const [decisionModal, setDecisionModal] = useState({ open: false, type: '', text: '' });

  const backPath = technicianMode ? '/technician/inspections' : '/admin/inspections';

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [d, h, recs] = await Promise.all([
        inspectionApi.detail(id),
        inspectionApi.history(id),
        inspectionApi.acceptanceRecords(id),
      ]);
      setDetail(d);
      setHistory(h || []);
      setRecords(recs || []);
      const editMap = {};
      (d.checklistItems || []).forEach((item) => {
        editMap[item.id] = {
          result: item.result,
          note: item.note || '',
          evidenceImageUrl: item.evidenceImageUrl || '',
        };
      });
      setChecklistEdits(editMap);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  const canEditChecklist =
    detail && !['APPROVED', 'REJECTED', 'PENDING_APPROVAL'].includes(detail.status);

  const handleItemChange = (itemId, field, value) => {
    setChecklistEdits((prev) => ({
      ...prev,
      [itemId]: { ...(prev[itemId] || {}), [field]: value },
    }));
  };

  const handleSaveChecklist = async () => {
    setSavingChecklist(true);
    try {
      const payload = {
        items: (detail.checklistItems || []).map((it) => ({
          itemId: it.id,
          result: checklistEdits[it.id]?.result || it.result,
          note: checklistEdits[it.id]?.note || '',
          evidenceImageUrl: checklistEdits[it.id]?.evidenceImageUrl || undefined,
        })),
      };
      await inspectionApi.saveChecklistResults(id, payload);
      toast.success('Đã lưu tiến độ kiểm tra checklist');
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSavingChecklist(false);
    }
  };

  const handleRegenerateChecklist = async () => {
    setRegenerating(true);
    try {
      await inspectionApi.generateChecklist(id, { replaceExisting: true });
      toast.success('AI đã tạo lại checklist theo loại công việc');
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setRegenerating(false);
    }
  };

  const handleRunAiAnalysis = async () => {
    setRunningAi(true);
    try {
      await handleSaveChecklistSilently();
      await inspectionApi.runAiAnalysis(id);
      toast.success('AI đã hoàn tất phân tích & lập dự thảo biên bản');
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setRunningAi(false);
    }
  };

  const handleSaveChecklistSilently = async () => {
    if (!canEditChecklist || !detail?.checklistItems?.length) return;
    await inspectionApi.saveChecklistResults(id, {
      items: detail.checklistItems.map((it) => ({
        itemId: it.id,
        result: checklistEdits[it.id]?.result || it.result,
        note: checklistEdits[it.id]?.note || '',
        evidenceImageUrl: checklistEdits[it.id]?.evidenceImageUrl || undefined,
      })),
    });
  };

  const handleSubmitForApproval = async () => {
    const unfinishedMandatory = (detail?.checklistItems || []).filter(
      (it) => it.mandatory && (checklistEdits[it.id]?.result || it.result) === 'PENDING',
    );
    if (unfinishedMandatory.length > 0) {
      toast.error(`Còn ${unfinishedMandatory.length} tiêu chí bắt buộc chưa có kết quả kiểm tra`);
      return;
    }
    setSubmitting(true);
    try {
      await handleSaveChecklistSilently();
      await inspectionApi.submit(id);
      toast.success('Đã gửi hồ sơ nghiệm thu lên Manager phê duyệt');
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveAcceptanceRecord = async (e) => {
    e.preventDefault();
    try {
      await inspectionApi.updateAcceptanceRecord(id, recordForm);
      toast.success('Đã cập nhật biên bản nghiệm thu');
      setRecordModalOpen(false);
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleManagerDecision = async (e) => {
    e.preventDefault();
    if (decisionModal.type === 'REWORK' && !decisionModal.text.trim()) {
      toast.error('Vui lòng nhập nội dung cần khắc phục');
      return;
    }
    setSubmitting(true);
    try {
      if (decisionModal.type === 'APPROVE') {
        await inspectionApi.approve(id, decisionModal.text.trim());
        toast.success('Đã phê duyệt nghiệm thu');
      } else if (decisionModal.type === 'REJECT') {
        await inspectionApi.reject(id, decisionModal.text.trim());
        toast.success('Đã từ chối nghiệm thu');
      } else if (decisionModal.type === 'REWORK') {
        await inspectionApi.requestRework(id, decisionModal.text.trim());
        toast.success('Đã gửi yêu cầu khắc phục & kiểm tra lại');
      }
      setDecisionModal({ open: false, type: '', text: '' });
      await load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleDownloadPdf = async () => {
    try {
      const blob = await inspectionApi.downloadAcceptancePdf(id);
      await fileAdapter.downloadBlobFile({
        blob,
        fileName: `bien-ban-nghiem-thu-${detail.requestCode}.pdf`,
        contentType: 'application/pdf',
      });
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!detail) return null;

  const statusMeta = INSPECTION_STATUS_META[detail.status] || {
    label: detail.status,
    variant: 'neutral',
  };
  const ai = detail.latestAiAnalysis;
  const rec = detail.latestAcceptanceRecord;
  const riskMeta = ai
    ? RISK_META[ai.riskLevel] || { label: ai.riskLevel, variant: 'neutral' }
    : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Button variant="secondary" onClick={() => navigate(backPath)}>
            <ArrowLeft className="h-4 w-4" /> Quay lại
          </Button>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h1 className="text-xl font-semibold text-ocean-text">{detail.requestCode}</h1>
              <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
              <Badge variant="neutral">Lần {detail.reworkRound}</Badge>
            </div>
            <p className="text-sm text-ocean-text/75 mt-0.5">{detail.title}</p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {canEditChecklist && (
            <Button variant="secondary" onClick={handleRunAiAnalysis} disabled={runningAi}>
              <Bot className="h-4 w-4" />{' '}
              {runningAi ? 'AI đang phân tích...' : 'AI phân tích kết quả'}
            </Button>
          )}
          {canEditChecklist && (
            <Button onClick={handleSubmitForApproval} disabled={submitting}>
              <Send className="h-4 w-4" /> Gửi Manager duyệt
            </Button>
          )}
          {isManagerOrAdmin && detail.status === 'PENDING_APPROVAL' && (
            <>
              <Button
                variant="secondary"
                onClick={() => setDecisionModal({ open: true, type: 'REWORK', text: '' })}
              >
                <RotateCcw className="h-4 w-4" /> Yêu cầu khắc phục
              </Button>
              <Button
                variant="danger"
                onClick={() => setDecisionModal({ open: true, type: 'REJECT', text: '' })}
              >
                <XCircle className="h-4 w-4" /> Từ chối
              </Button>
              <Button onClick={() => setDecisionModal({ open: true, type: 'APPROVE', text: '' })}>
                <CheckCircle2 className="h-4 w-4" /> Phê duyệt nghiệm thu
              </Button>
            </>
          )}
        </div>
      </div>

      {detail.reworkReason && (
        <div className="rounded-lg border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900 flex items-start gap-2">
          <AlertTriangle className="h-4 w-4 mt-0.5 shrink-0" />
          <div>
            <strong>Yêu cầu khắc phục từ Manager:</strong> {detail.reworkReason}
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card title="Thông tin công việc" className="lg:col-span-2">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm">
            <div>
              <span className="text-ocean-text/60">Loại công việc:</span>{' '}
              <strong>{INSPECTION_WORK_TYPE_LABELS[detail.workType] || detail.workType}</strong>
            </div>
            <div>
              <span className="text-ocean-text/60">Kỹ thuật viên:</span>{' '}
              <strong>{detail.assignedTechnicianName}</strong>
            </div>
            <div>
              <span className="text-ocean-text/60">Thiết bị:</span>{' '}
              <strong>
                {detail.assetCode
                  ? `${detail.assetCode} - ${detail.assetName}`
                  : 'Không gắn thiết bị'}
              </strong>
            </div>
            <div>
              <span className="text-ocean-text/60">Vị trí:</span>{' '}
              <strong>
                {detail.floorNumber ? `Tầng ${detail.floorNumber}` : ''}{' '}
                {detail.locationDetail || '—'}
              </strong>
            </div>
            <div>
              <span className="text-ocean-text/60">Hoàn thành công việc:</span>{' '}
              <span>{formatDateTime(detail.workCompletedAt)}</span>
            </div>
            <div>
              <span className="text-ocean-text/60">Người kiểm tra/duyệt:</span>{' '}
              <span>{detail.inspectorName || 'Chưa phân công'}</span>
            </div>
          </div>
          <div className="mt-3 pt-3 border-t border-ocean-border/15 text-sm">
            <div className="text-ocean-text/60 mb-1">Mô tả kết quả thực hiện:</div>
            <p className="text-ocean-text whitespace-pre-line">{detail.executionSummary}</p>
          </div>
        </Card>

        <Card title="AI Inspection Analysis">
          {!ai ? (
            <div className="text-sm text-ocean-text/65 space-y-3">
              <p>Chưa có kết quả phân tích AI cho lần kiểm tra này.</p>
              {canEditChecklist && (
                <Button
                  variant="secondary"
                  onClick={handleRunAiAnalysis}
                  disabled={runningAi}
                  className="w-full"
                >
                  <Bot className="h-4 w-4" /> Chạy phân tích AI ngay
                </Button>
              )}
            </div>
          ) : (
            <div className="space-y-3 text-sm">
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant={ai.aiGenerated ? 'primary' : 'info'}>
                  {ai.aiGenerated ? `AI: ${ai.modelName}` : 'Rule-based Fallback'}
                </Badge>
                {riskMeta && <Badge variant={riskMeta.variant}>{riskMeta.label}</Badge>}
                <Badge variant="neutral">Hoàn thành {ai.completionPercentage}%</Badge>
              </div>
              {ai.fallbackReason && (
                <div className="text-xs text-amber-700 bg-amber-50 rounded p-2">
                  {ai.fallbackReason}
                </div>
              )}
              <div className="font-semibold text-ocean-primary-strong">
                {DECISION_LABELS[ai.suggestedDecision] || ai.suggestedDecision}
              </div>
              <p className="text-xs text-ocean-text/85">{ai.overallAssessment}</p>
              {ai.issues?.length > 0 && (
                <div>
                  <div className="text-xs font-semibold text-red-600 flex items-center gap-1">
                    <ShieldAlert className="h-3.5 w-3.5" /> Vấn đề phát hiện
                  </div>
                  <ul className="list-disc pl-4 text-xs text-ocean-text/80 mt-1 space-y-0.5">
                    {ai.issues.map((iss, idx) => (
                      <li key={idx}>{iss}</li>
                    ))}
                  </ul>
                </div>
              )}
              {ai.missingEvidence?.length > 0 && (
                <div>
                  <div className="text-xs font-semibold text-amber-700">Minh chứng còn thiếu</div>
                  <ul className="list-disc pl-4 text-xs text-ocean-text/80 mt-1 space-y-0.5">
                    {ai.missingEvidence.map((m, idx) => (
                      <li key={idx}>{m}</li>
                    ))}
                  </ul>
                </div>
              )}
              {ai.recommendations?.length > 0 && (
                <div>
                  <div className="text-xs font-semibold text-emerald-700">Đề xuất khắc phục</div>
                  <ul className="list-disc pl-4 text-xs text-ocean-text/80 mt-1 space-y-0.5">
                    {ai.recommendations.map((r, idx) => (
                      <li key={idx}>{r}</li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
          )}
        </Card>
      </div>

      <Card
        title={`Checklist kiểm tra (${detail.completedChecklistItems}/${detail.totalChecklistItems})`}
        action={
          canEditChecklist && (
            <div className="flex flex-wrap gap-2">
              <Button
                size="sm"
                variant="secondary"
                onClick={handleRegenerateChecklist}
                disabled={regenerating}
              >
                <RefreshCw className="h-3.5 w-3.5" /> Tạo lại checklist AI
              </Button>
              <Button size="sm" onClick={handleSaveChecklist} disabled={savingChecklist}>
                <Save className="h-3.5 w-3.5" /> {savingChecklist ? 'Đang lưu...' : 'Lưu tiến độ'}
              </Button>
            </div>
          )
        }
      >
        {(detail.checklistItems || []).length === 0 ? (
          <div className="text-sm text-ocean-text/60 py-4">
            Chưa có tiêu chí kiểm tra. Hãy bấm &quot;Tạo lại checklist AI&quot;.
          </div>
        ) : (
          <div className="space-y-3">
            {detail.checklistItems.map((item) => {
              const current = checklistEdits[item.id] || {
                result: item.result,
                note: item.note || '',
                evidenceImageUrl: item.evidenceImageUrl || '',
              };
              return (
                <div
                  key={item.id}
                  className="rounded-lg border border-ocean-border/15 p-3 space-y-2"
                >
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="font-medium text-sm text-ocean-text">
                        {item.itemOrder}. {item.criteriaName}{' '}
                        {item.mandatory && <span className="text-red-500">*</span>}
                      </div>
                      <div className="text-xs text-ocean-text/65">
                        {item.requirementDescription}
                      </div>
                    </div>
                    <Select
                      disabled={!canEditChecklist}
                      value={current.result}
                      onChange={(e) => handleItemChange(item.id, 'result', e.target.value)}
                      className="w-44"
                    >
                      <option value="PENDING">Chưa kiểm tra</option>
                      <option value="PASS">Đạt (PASS)</option>
                      <option value="FAIL">Không đạt (FAIL)</option>
                      <option value="NOT_APPLICABLE">Không áp dụng</option>
                    </Select>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                    <Input
                      disabled={!canEditChecklist}
                      placeholder="Ghi chú kiểm tra của kỹ thuật viên..."
                      value={current.note}
                      onChange={(e) => handleItemChange(item.id, 'note', e.target.value)}
                    />
                    {canEditChecklist ? (
                      <FileUpload
                        multiple={false}
                        value={current.evidenceImageUrl ? [{ url: current.evidenceImageUrl }] : []}
                        onChange={(files) =>
                          handleItemChange(
                            item.id,
                            'evidenceImageUrl',
                            files?.[0]?.url || (typeof files?.[0] === 'string' ? files[0] : ''),
                          )
                        }
                      />
                    ) : (
                      current.evidenceImageUrl && (
                        <a
                          href={current.evidenceImageUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="text-xs text-ocean-primary underline self-center"
                        >
                          Xem ảnh minh chứng tiêu chí
                        </a>
                      )
                    )}
                  </div>
                  {current.result === 'FAIL' && item.remediationSuggestion && (
                    <div className="text-xs text-amber-800 bg-amber-50 rounded px-2 py-1">
                      <strong>Gợi ý xử lý:</strong> {item.remediationSuggestion}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card
          title="Biên bản nghiệm thu"
          action={
            rec && (
              <div className="flex gap-2">
                {isManagerOrAdmin && !['APPROVED', 'REJECTED'].includes(rec.decision) && (
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => {
                      setRecordForm({
                        title: rec.title || '',
                        content: rec.content || '',
                        managerNote: rec.managerNote || '',
                      });
                      setRecordModalOpen(true);
                    }}
                  >
                    <FileText className="h-3.5 w-3.5" /> Chỉnh sửa
                  </Button>
                )}
                <Button size="sm" variant="secondary" onClick={handleDownloadPdf}>
                  <Download className="h-3.5 w-3.5" /> Xuất PDF
                </Button>
              </div>
            )
          }
        >
          {!rec ? (
            <div className="text-sm text-ocean-text/60">Chưa có dự thảo biên bản nghiệm thu.</div>
          ) : (
            <div className="space-y-3 text-sm">
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="info">{rec.recordCode}</Badge>
                <Badge
                  variant={
                    rec.decision === 'APPROVED'
                      ? 'success'
                      : rec.decision === 'REJECTED'
                        ? 'danger'
                        : 'neutral'
                  }
                >
                  {rec.decision}
                </Badge>
              </div>
              <div className="font-semibold text-ocean-text">{rec.title}</div>
              <pre className="whitespace-pre-wrap font-sans text-xs bg-ocean-surface-muted/40 p-3 rounded-lg border border-ocean-border/15 max-h-64 overflow-y-auto">
                {rec.content}
              </pre>
              {records.length > 1 && (
                <div className="text-xs text-ocean-text/60">
                  Tổng cộng {records.length} phiên bản biên bản qua các lần kiểm tra.
                </div>
              )}
            </div>
          )}
        </Card>

        <Card title="Lịch sử nghiệm thu & xử lý">
          {history.length === 0 ? (
            <div className="text-sm text-ocean-text/60">Chưa có lịch sử.</div>
          ) : (
            <div className="space-y-2.5 max-h-80 overflow-y-auto">
              {history.map((h) => (
                <div
                  key={h.id}
                  className="rounded-lg border border-ocean-border/15 p-2.5 text-xs space-y-1"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-ocean-text flex items-center gap-1">
                      <History className="h-3.5 w-3.5 text-ocean-primary" />
                      {h.action} (Lần {h.roundNumber})
                    </span>
                    <span className="text-ocean-text/55">{formatDateTime(h.createdAt)}</span>
                  </div>
                  <div className="text-ocean-text/75">{h.note}</div>
                  <div className="text-ocean-text/55">Thực hiện: {h.actorName || 'Hệ thống'}</div>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>

      <Modal
        open={recordModalOpen}
        onClose={() => setRecordModalOpen(false)}
        title="Chỉnh sửa biên bản nghiệm thu"
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleSaveAcceptanceRecord} className="space-y-4">
          <Input
            label="Tiêu đề biên bản"
            required
            value={recordForm.title}
            onChange={(e) => setRecordForm({ ...recordForm, title: e.target.value })}
          />
          <Textarea
            label="Nội dung biên bản"
            required
            rows={10}
            value={recordForm.content}
            onChange={(e) => setRecordForm({ ...recordForm, content: e.target.value })}
          />
          <Input
            label="Ghi chú của Manager"
            value={recordForm.managerNote}
            onChange={(e) => setRecordForm({ ...recordForm, managerNote: e.target.value })}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setRecordModalOpen(false)}>
              Hủy
            </Button>
            <Button type="submit">Lưu biên bản</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={decisionModal.open}
        onClose={() => setDecisionModal({ open: false, type: '', text: '' })}
        title={
          decisionModal.type === 'APPROVE'
            ? 'Xác nhận phê duyệt nghiệm thu'
            : decisionModal.type === 'REJECT'
              ? 'Từ chối nghiệm thu'
              : 'Yêu cầu khắc phục & kiểm tra lại'
        }
      >
        <form onSubmit={handleManagerDecision} className="space-y-4">
          <Textarea
            label={
              decisionModal.type === 'REWORK'
                ? 'Nội dung cần khắc phục (bắt buộc)'
                : 'Ghi chú quyết định'
            }
            required={decisionModal.type === 'REWORK'}
            rows={3}
            value={decisionModal.text}
            onChange={(e) => setDecisionModal({ ...decisionModal, text: e.target.value })}
          />
          <div className="flex justify-end gap-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => setDecisionModal({ open: false, type: '', text: '' })}
            >
              Hủy
            </Button>
            <Button
              type="submit"
              variant={decisionModal.type === 'REJECT' ? 'danger' : 'primary'}
              disabled={submitting}
            >
              Xác nhận
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CheckCircle2,
  MessageSquare,
  Send,
  Star,
  UserCheck,
  XCircle,
} from 'lucide-react';
import { complaintsApi, usersApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import {
  COMPLAINT_STATUS_META,
  extractApiError,
  formatDateTime,
  PRIORITY_META,
  resolveMediaUrl,
  ROLE_LABELS,
} from '../../utils/formatters';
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
import { ImagePreviewModal, Modal } from '../../components/modal';
import { FileUpload } from '../../components/file-upload';
import { ComplaintAiAssistantPanel } from '../../components/ai/complaint-ai-assistant-panel';

export function ComplaintDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const { hasAnyRole, hasRole } = useAuth();

  const isManager = hasAnyRole(['ADMIN', 'MANAGER']);
  const isTech = hasRole('TECHNICIAN');
  const isResident = hasRole('RESIDENT');

  const [complaint, setComplaint] = useState(null);
  const [technicians, setTechnicians] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [previewUrl, setPreviewUrl] = useState(null);

  const [commentText, setCommentText] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Modals for Manager/Tech/Resident
  const [rejectOpen, setRejectOpen] = useState(false);
  const [rejectReason, setRejectReason] = useState('');

  const [assignOpen, setAssignOpen] = useState(false);
  const [assignForm, setAssignForm] = useState({ technicianId: '', dueDate: '', note: '' });

  const [reopenOpen, setReopenOpen] = useState(false);
  const [reopenNote, setReopenNote] = useState('');

  const [techStatusOpen, setTechStatusOpen] = useState(false);
  const [techForm, setTechForm] = useState({
    status: 'IN_PROGRESS',
    note: '',
    resolutionSummary: '',
    attachments: [],
  });

  const [ratingVal, setRatingVal] = useState(5);
  const [ratingFeedback, setRatingFeedback] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await complaintsApi.get(id);
      setComplaint(data);
      if (isManager) {
        const techs = await usersApi.technicians();
        setTechnicians(techs || []);
        if (techs?.length) {
          setAssignForm((f) => (f.technicianId ? f : { ...f, technicianId: String(techs[0].id) }));
        }
      }
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [id, isManager]);

  useEffect(() => {
    load();
  }, [load]);

  const handleConfirm = async () => {
    setSubmitting(true);
    try {
      await complaintsApi.confirm(id, { priority: complaint.priority });
      toast.success('Đã xác nhận phản ánh');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleReject = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await complaintsApi.reject(id, rejectReason);
      toast.success('Đã từ chối phản ánh');
      setRejectOpen(false);
      setRejectReason('');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleAssign = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await complaintsApi.assign({
        complaintId: Number(id),
        technicianId: Number(assignForm.technicianId),
        dueDate: assignForm.dueDate ? `${assignForm.dueDate}:00` : null,
        note: assignForm.note,
      });
      toast.success('Đã phân công kỹ thuật viên');
      setAssignOpen(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleCloseComplaint = async () => {
    setSubmitting(true);
    try {
      await complaintsApi.close(id, 'Nghiệm thu đạt yêu cầu');
      toast.success('Đã đóng phản ánh');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleReopen = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await complaintsApi.reopen(id, reopenNote);
      toast.success('Đã yêu cầu kỹ thuật viên xử lý lại');
      setReopenOpen(false);
      setReopenNote('');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const openTechUpdateModal = (targetStatus) => {
    setTechForm({ status: targetStatus, note: '', resolutionSummary: '', attachments: [] });
    setTechStatusOpen(true);
  };

  const handleTechUpdateStatus = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await complaintsApi.updateStatus(id, techForm);
      toast.success('Cập nhật tiến độ thành công');
      setTechStatusOpen(false);
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleAddComment = async (e) => {
    e.preventDefault();
    if (!commentText.trim()) return;
    setSubmitting(true);
    try {
      await complaintsApi.addComment({ complaintId: Number(id), content: commentText });
      setCommentText('');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmitRating = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await complaintsApi.submitRating({
        complaintId: Number(id),
        rating: Number(ratingVal),
        feedback: ratingFeedback,
      });
      toast.success('Cảm ơn bạn đã đánh giá');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!complaint) return null;

  const statusMeta = COMPLAINT_STATUS_META[complaint.status] || {
    label: complaint.status,
    variant: 'neutral',
  };
  const priorityMeta = PRIORITY_META[complaint.priority] || {
    label: complaint.priority,
    variant: 'neutral',
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <Button variant="secondary" size="sm" onClick={() => navigate(-1)}>
            <ArrowLeft className="h-4 w-4" /> Quay lại
          </Button>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-xl font-semibold text-ocean-text">
                {complaint.code}: {complaint.title}
              </h1>
              <Badge variant={statusMeta.variant}>{statusMeta.label}</Badge>
              <Badge variant={priorityMeta.variant}>{priorityMeta.label}</Badge>
            </div>
            <p className="text-xs text-ocean-text/65 mt-1">
              Căn hộ {complaint.apartmentCode} · Người gửi: {complaint.residentName} (
              {complaint.residentPhone}) · {formatDateTime(complaint.createdAt)}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-2">
          {isManager && complaint.status === 'PENDING' && (
            <>
              <Button variant="success" onClick={handleConfirm} loading={submitting}>
                <CheckCircle2 className="h-4 w-4" /> Xác nhận
              </Button>
              <Button variant="danger" onClick={() => setRejectOpen(true)}>
                <XCircle className="h-4 w-4" /> Từ chối
              </Button>
            </>
          )}
          {isManager && (complaint.status === 'CONFIRMED' || complaint.status === 'ASSIGNED') && (
            <Button onClick={() => setAssignOpen(true)}>
              <UserCheck className="h-4 w-4" />{' '}
              {complaint.status === 'ASSIGNED' ? 'Phân công lại' : 'Phân công kỹ thuật'}
            </Button>
          )}
          {isManager && complaint.status === 'RESOLVED' && (
            <>
              <Button variant="success" onClick={handleCloseComplaint} loading={submitting}>
                Nghiệm thu & Đóng
              </Button>
              <Button variant="secondary" onClick={() => setReopenOpen(true)}>
                Yêu cầu xử lý lại
              </Button>
            </>
          )}
          {isTech && complaint.status === 'ASSIGNED' && (
            <Button onClick={() => openTechUpdateModal('IN_PROGRESS')}>Bắt đầu xử lý</Button>
          )}
          {isTech &&
            (complaint.status === 'IN_PROGRESS' || complaint.status === 'WAITING_RESIDENT') && (
              <>
                {complaint.status === 'IN_PROGRESS' && (
                  <Button
                    variant="secondary"
                    onClick={() => openTechUpdateModal('WAITING_RESIDENT')}
                  >
                    Chờ cư dân bổ sung
                  </Button>
                )}
                {complaint.status === 'WAITING_RESIDENT' && (
                  <Button variant="secondary" onClick={() => openTechUpdateModal('IN_PROGRESS')}>
                    Tiếp tục xử lý
                  </Button>
                )}
                <Button variant="success" onClick={() => openTechUpdateModal('RESOLVED')}>
                  Báo cáo hoàn thành
                </Button>
              </>
            )}
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 space-y-6">
          <Card title="Thông tin phản ánh">
            <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm mb-4">
              <div>
                <dt className="text-ocean-text/65">Danh mục</dt>
                <dd className="font-medium text-ocean-text">{complaint.categoryName}</dd>
              </div>
              <div>
                <dt className="text-ocean-text/65">Vị trí cụ thể</dt>
                <dd className="font-medium text-ocean-text">{complaint.locationDetail || '—'}</dd>
              </div>
              <div>
                <dt className="text-ocean-text/65">Kỹ thuật viên phụ trách</dt>
                <dd className="font-medium text-ocean-text">
                  {complaint.currentTechnicianName || 'Chưa phân công'}
                </dd>
              </div>
              <div>
                <dt className="text-ocean-text/65">Hạn xử lý</dt>
                <dd className="font-medium text-ocean-text">{formatDateTime(complaint.dueDate)}</dd>
              </div>
            </dl>

            <div className="rounded-lg bg-ocean-surface p-4 text-sm text-ocean-text whitespace-pre-line">
              {complaint.description}
            </div>

            {complaint.rejectionReason && (
              <div className="mt-4 rounded-lg border border-semantic-danger/30 bg-red-50 p-3 text-sm text-red-800">
                <strong>Lý do từ chối:</strong> {complaint.rejectionReason}
              </div>
            )}

            {complaint.resolutionSummary && (
              <div className="mt-4 rounded-lg border border-semantic-success/30 bg-green-50 p-3 text-sm text-green-800">
                <strong>Kết quả xử lý:</strong> {complaint.resolutionSummary}
              </div>
            )}

            {complaint.attachments?.length > 0 && (
              <div className="mt-5 space-y-4">
                {[
                  { key: 'REPORT', label: 'Hình ảnh cư dân gửi ban đầu' },
                  { key: 'BEFORE_FIX', label: 'Ảnh hiện trường trước sửa chữa' },
                  { key: 'AFTER_FIX', label: 'Ảnh nghiệm thu sau sửa chữa' },
                  { key: 'COMMENT', label: 'Ảnh đính kèm trao đổi' },
                ]
                  .map((group) => ({
                    ...group,
                    items: complaint.attachments.filter(
                      (att) => (att.attachmentStage || 'REPORT') === group.key,
                    ),
                  }))
                  .filter((group) => group.items.length > 0)
                  .map((group) => (
                    <div key={group.key}>
                      <h4 className="text-sm font-semibold text-ocean-text mb-2">{group.label}</h4>
                      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                        {group.items.map((att) => (
                          <button
                            key={att.id}
                            type="button"
                            onClick={() => setPreviewUrl(resolveMediaUrl(att.fileUrl))}
                            className="group relative rounded-lg border border-ocean-border/15 overflow-hidden text-left"
                          >
                            <img
                              src={resolveMediaUrl(att.fileUrl)}
                              alt={att.fileName}
                              className="h-24 w-full object-cover"
                            />
                            <span className="block px-2 py-1 text-[11px] bg-white text-ocean-text/75 truncate">
                              {group.label}
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  ))}
              </div>
            )}
          </Card>

          {(isManager || isTech) && (
            <ComplaintAiAssistantPanel
              complaint={complaint}
              onUseReply={(text) => setCommentText(text)}
            />
          )}

          <Card
            title="Trao đổi & Bình luận"
            subtitle="Lịch sử trao đổi giữa cư dân, ban quản lý và kỹ thuật viên"
          >
            <div className="space-y-3 mb-4">
              {complaint.comments?.length ? (
                complaint.comments.map((cm) => (
                  <div
                    key={cm.id}
                    className="rounded-lg border border-ocean-border/10 bg-ocean-surface p-3 text-sm"
                  >
                    <div className="flex items-center justify-between gap-2 mb-1">
                      <span className="font-semibold text-ocean-text">
                        {cm.userName}{' '}
                        <span className="text-xs font-normal text-ocean-text/65">
                          ({(cm.userRoles || []).map((r) => ROLE_LABELS[r] || r).join(', ')})
                        </span>
                      </span>
                      <span className="text-xs text-ocean-text/55">
                        {formatDateTime(cm.createdAt)}
                      </span>
                    </div>
                    <p className="text-ocean-text/85 whitespace-pre-line">{cm.content}</p>
                  </div>
                ))
              ) : (
                <p className="text-sm text-ocean-text/65 flex items-center gap-2">
                  <MessageSquare className="h-4 w-4" /> Chưa có bình luận nào
                </p>
              )}
            </div>

            <form onSubmit={handleAddComment} className="flex items-center gap-2">
              <div className="flex-1 min-w-0">
                <Input
                  placeholder="Nhập bình luận hoặc thông tin bổ sung..."
                  value={commentText}
                  onChange={(e) => setCommentText(e.target.value)}
                />
              </div>
              <Button type="submit" loading={submitting} className="shrink-0">
                <Send className="h-4 w-4" /> Gửi
              </Button>
            </form>
          </Card>

          {(complaint.rating ||
            (isResident && ['RESOLVED', 'CLOSED'].includes(complaint.status))) && (
            <Card title="Đánh giá chất lượng xử lý">
              {complaint.rating ? (
                <div className="space-y-2 text-sm">
                  <div className="flex items-center gap-1 text-semantic-warning">
                    {Array.from({ length: complaint.rating.rating }).map((_, idx) => (
                      <Star key={idx} className="h-5 w-5 fill-semantic-warning" />
                    ))}
                    <span className="ml-2 font-semibold text-ocean-text">
                      {complaint.rating.rating}/5 sao
                    </span>
                  </div>
                  {complaint.rating.feedback && (
                    <p className="text-ocean-text/85">{complaint.rating.feedback}</p>
                  )}
                </div>
              ) : (
                <form onSubmit={handleSubmitRating} className="space-y-3">
                  <Select
                    label="Mức độ hài lòng"
                    value={ratingVal}
                    onChange={(e) => setRatingVal(e.target.value)}
                  >
                    <option value="5">5 sao — Rất hài lòng</option>
                    <option value="4">4 sao — Hài lòng</option>
                    <option value="3">3 sao — Bình thường</option>
                    <option value="2">2 sao — Chưa hài lòng</option>
                    <option value="1">1 sao — Rất không hài lòng</option>
                  </Select>
                  <Textarea
                    label="Nhận xét thêm"
                    value={ratingFeedback}
                    onChange={(e) => setRatingFeedback(e.target.value)}
                    placeholder="Chia sẻ đánh giá của bạn về quá trình xử lý..."
                  />
                  <Button type="submit" loading={submitting}>
                    Gửi đánh giá
                  </Button>
                </form>
              )}
            </Card>
          )}
        </div>

        <div className="space-y-6">
          <Card title="Lịch sử trạng thái">
            <div className="space-y-4">
              {(complaint.statusHistory || []).map((h) => (
                <div key={h.id} className="border-l-2 border-ocean-primary/30 pl-3 text-sm">
                  <div className="font-semibold text-ocean-text">
                    {COMPLAINT_STATUS_META[h.toStatus]?.label || h.toStatus}
                  </div>
                  <div className="text-xs text-ocean-text/65">
                    {h.changedByName} · {formatDateTime(h.createdAt)}
                  </div>
                  {h.note && <p className="text-xs text-ocean-text/75 mt-1">{h.note}</p>}
                </div>
              ))}
            </div>
          </Card>

          <Card title="Lịch sử phân công">
            {complaint.assignments?.length ? (
              <div className="space-y-3 text-sm">
                {complaint.assignments.map((a) => (
                  <div
                    key={a.id}
                    className="rounded-lg border border-ocean-border/10 bg-ocean-surface p-3"
                  >
                    <div className="flex items-center justify-between">
                      <span className="font-semibold text-ocean-text">{a.technicianName}</span>
                      {a.current && <Badge variant="primary">Hiện tại</Badge>}
                    </div>
                    <div className="text-xs text-ocean-text/65 mt-1">
                      Giao bởi {a.assignedByName} · {formatDateTime(a.assignedAt)}
                    </div>
                    {a.note && <div className="text-xs text-ocean-text/75 mt-1">{a.note}</div>}
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-sm text-ocean-text/65">Chưa có phân công</p>
            )}
          </Card>
        </div>
      </div>

      <Modal open={rejectOpen} onClose={() => setRejectOpen(false)} title="Từ chối phản ánh">
        <form onSubmit={handleReject} className="space-y-4">
          <Textarea
            label="Lý do từ chối"
            required
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            placeholder="Nhập lý do từ chối phản ánh..."
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setRejectOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" variant="danger" loading={submitting}>
              Từ chối
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={assignOpen}
        onClose={() => setAssignOpen(false)}
        title="Phân công nhân viên kỹ thuật"
      >
        <form onSubmit={handleAssign} className="space-y-4">
          <Select
            label="Kỹ thuật viên"
            required
            value={assignForm.technicianId}
            onChange={(e) => setAssignForm({ ...assignForm, technicianId: e.target.value })}
          >
            {technicians.map((t) => (
              <option key={t.id} value={t.id}>
                {t.fullName} ({t.username})
              </option>
            ))}
          </Select>
          <Input
            label="Hạn xử lý"
            type="datetime-local"
            value={assignForm.dueDate}
            onChange={(e) => setAssignForm({ ...assignForm, dueDate: e.target.value })}
          />
          <Textarea
            label="Ghi chú giao việc"
            value={assignForm.note}
            onChange={(e) => setAssignForm({ ...assignForm, note: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setAssignOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Phân công
            </Button>
          </div>
        </form>
      </Modal>

      <Modal open={reopenOpen} onClose={() => setReopenOpen(false)} title="Yêu cầu xử lý lại">
        <form onSubmit={handleReopen} className="space-y-4">
          <Textarea
            label="Nội dung cần xử lý lại"
            required
            value={reopenNote}
            onChange={(e) => setReopenNote(e.target.value)}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setReopenOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Gửi yêu cầu
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={techStatusOpen}
        onClose={() => setTechStatusOpen(false)}
        title="Cập nhật tiến độ xử lý"
      >
        <form onSubmit={handleTechUpdateStatus} className="space-y-4">
          <Input
            label="Trạng thái mới"
            disabled
            value={COMPLAINT_STATUS_META[techForm.status]?.label || techForm.status}
          />
          <Textarea
            label="Ghi chú quá trình xử lý"
            value={techForm.note}
            onChange={(e) => setTechForm({ ...techForm, note: e.target.value })}
          />
          {techForm.status === 'RESOLVED' && (
            <Textarea
              label="Báo cáo kết quả xử lý"
              required
              value={techForm.resolutionSummary}
              onChange={(e) => setTechForm({ ...techForm, resolutionSummary: e.target.value })}
            />
          )}
          <FileUpload
            label="Ảnh hiện trường / sau xử lý"
            stage={techForm.status === 'RESOLVED' ? 'AFTER_FIX' : 'BEFORE_FIX'}
            files={techForm.attachments}
            onChange={(attachments) => setTechForm({ ...techForm, attachments })}
          />
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setTechStatusOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu cập nhật
            </Button>
          </div>
        </form>
      </Modal>

      <ImagePreviewModal imageUrl={previewUrl} onClose={() => setPreviewUrl(null)} />
    </div>
  );
}

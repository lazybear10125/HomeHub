import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Bot, Building2, FileEdit, RotateCcw, Send } from 'lucide-react';
import { aiComplaintsApi, buildingApi, complaintsApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { extractApiError } from '../../utils/formatters';
import {
  clearAiDraftSession,
  createClientId,
  createEmptyDraft,
  extractFallbackDescription,
  formatAiErrorMessage,
  mergeAiDraftResponse,
  readAiDraftSession,
  validateAiDraft,
  writeAiDraftSession,
} from '../../utils/ai-complaint-helpers';
import { Button, buttonVariants, Card, ErrorState, LoadingState } from '../../components/ui';
import { ConfirmDialog } from '../../components/modal';
import { ChatMessageList } from '../../components/ai-complaint/chat-message-list';
import { ComplaintDraftCard } from '../../components/ai-complaint/complaint-draft-card';

export function AiComplaintAssistantPage() {
  const navigate = useNavigate();
  const toast = useToast();
  const { user } = useAuth();
  const userId = user?.id ?? null;

  const [apartments, setApartments] = useState([]);
  const [categories, setCategories] = useState([]);
  const [aiStatus, setAiStatus] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const [conversationId, setConversationId] = useState(() => createClientId());
  const [clientRequestId, setClientRequestId] = useState(() => createClientId());
  const [messages, setMessages] = useState([]);
  const [draft, setDraft] = useState(() => createEmptyDraft());
  const [editedFields, setEditedFields] = useState({});
  const [attachments, setAttachments] = useState([]);
  const [safetyWarning, setSafetyWarning] = useState(null);
  const [readyForReview, setReadyForReview] = useState(false);

  const [inputText, setInputText] = useState('');
  const [sending, setSending] = useState(false);
  const [aiError, setAiError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [validationErrors, setValidationErrors] = useState({});
  const [resetConfirmOpen, setResetConfirmOpen] = useState(false);

  const draftRef = useRef(null);
  const textareaRef = useRef(null);
  const hydratedRef = useRef(false);
  const sendLockRef = useRef(false);
  const submitLockRef = useRef(false);

  const loadInitialData = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const [apts, cats, status] = await Promise.all([
        buildingApi.myApartments(),
        complaintsApi.categories(),
        aiComplaintsApi.status().catch(() => ({
          enabled: false,
          available: false,
          maxMessageLength: 1000,
          maxHistoryMessages: 20,
        })),
      ]);
      const aptList = apts || [];
      const catList = cats || [];
      setApartments(aptList);
      setCategories(catList);
      setAiStatus(status);

      const saved = readAiDraftSession(userId);
      if (saved) {
        setConversationId(saved.conversationId || createClientId());
        setClientRequestId(saved.clientRequestId || createClientId());
        setMessages(Array.isArray(saved.messages) ? saved.messages : []);
        setAttachments(Array.isArray(saved.attachments) ? saved.attachments : []);
        setSafetyWarning(saved.safetyWarning || null);
        setReadyForReview(Boolean(saved.readyForReview));
        setEditedFields(
          saved.editedFields && typeof saved.editedFields === 'object' ? saved.editedFields : {},
        );
        const restoredDraft = {
          ...createEmptyDraft(aptList.length === 1 ? aptList[0].id : ''),
          ...(saved.draft || {}),
        };
        if (!restoredDraft.apartmentId && aptList.length === 1) {
          restoredDraft.apartmentId = String(aptList[0].id);
        }
        setDraft(restoredDraft);
      } else {
        setDraft(createEmptyDraft(aptList.length === 1 ? aptList[0].id : ''));
      }
      hydratedRef.current = true;
    } catch (err) {
      setLoadError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadInitialData();
  }, [loadInitialData]);

  useEffect(() => {
    if (!hydratedRef.current || !userId) return;
    writeAiDraftSession(userId, {
      conversationId,
      clientRequestId,
      messages,
      draft,
      editedFields,
      attachments,
      safetyWarning,
      readyForReview,
    });
  }, [
    userId,
    conversationId,
    clientRequestId,
    messages,
    draft,
    editedFields,
    attachments,
    safetyWarning,
    readyForReview,
  ]);

  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = 'auto';
    el.style.height = `${Math.min(el.scrollHeight, 140)}px`;
  }, [inputText]);

  const maxLength = aiStatus?.maxMessageLength || 1000;
  const trimmedInputLength = inputText.trim().length;
  const isOverLimit = inputText.length > maxLength;
  const isAiAvailable = Boolean(aiStatus?.enabled && aiStatus?.available);
  const hasVerifiedApartments = apartments.length > 0;
  const hasSessionContent = Boolean(
    messages.length > 0 ||
    attachments.length > 0 ||
    draft.title?.trim() ||
    draft.description?.trim() ||
    draft.locationDetail?.trim() ||
    inputText.trim(),
  );

  const handleFieldChange = (field, value) => {
    setValidationErrors((prev) => ({ ...prev, [field]: undefined }));
    setEditedFields((prev) => (prev[field] ? prev : { ...prev, [field]: true }));
    setDraft((prev) => {
      const next = { ...prev, [field]: value };
      if (field === 'categoryId') {
        const matched = categories.find((c) => String(c.id) === String(value));
        next.categoryCode = matched ? matched.code : '';
        next.categoryName = matched ? matched.name : '';
      }
      return next;
    });
  };

  const performResetConversation = () => {
    setConversationId(createClientId());
    setClientRequestId(createClientId());
    setMessages([]);
    setDraft(createEmptyDraft(apartments.length === 1 ? apartments[0].id : ''));
    setEditedFields({});
    setAttachments([]);
    setSafetyWarning(null);
    setReadyForReview(false);
    setAiError('');
    setInputText('');
    setValidationErrors({});
    setResetConfirmOpen(false);
    clearAiDraftSession(userId);
  };

  const handleRequestReset = () => {
    if (sending || submitting) return;
    if (hasSessionContent) {
      setResetConfirmOpen(true);
    } else {
      performResetConversation();
    }
  };

  const handleFallbackToForm = (extraText = '') => {
    const fallbackDescription = extractFallbackDescription(draft, messages, extraText || inputText);
    navigate('/resident/complaints/create', {
      state: {
        prefill: {
          apartmentId: draft.apartmentId || apartments[0]?.id || '',
          categoryId: draft.categoryId || categories[0]?.id || '',
          priority: draft.priority || 'MEDIUM',
          title: draft.title || '',
          locationDetail: draft.locationDetail || '',
          description: fallbackDescription,
          attachments,
        },
      },
    });
  };

  const sendMessage = async (rawText) => {
    const candidate = rawText !== undefined ? String(rawText) : inputText;
    const text = candidate.trim();
    if (!text || sendLockRef.current || sending || !isAiAvailable || !hasVerifiedApartments) return;
    if (candidate.length > maxLength || text.length > maxLength) {
      setAiError(
        `Tin nhắn vượt quá giới hạn tối đa ${maxLength} ký tự. Vui lòng rút gọn nội dung.`,
      );
      return;
    }

    sendLockRef.current = true;
    setAiError('');
    const historyPayload = messages.slice(-19).map((m) => ({
      role: m.role,
      content: m.content,
    }));

    const userMsg = {
      id: createClientId(),
      role: 'user',
      content: text,
      createdAt: new Date().toISOString(),
    };

    setMessages((prev) => [...prev, userMsg]);
    setInputText('');
    setSending(true);

    try {
      const res = await aiComplaintsApi.chat({
        conversationId,
        message: text,
        history: historyPayload,
        currentDraft: {
          apartmentId: draft.apartmentId ? Number(draft.apartmentId) : null,
          categoryId: draft.categoryId ? Number(draft.categoryId) : null,
          categoryCode: draft.categoryCode || null,
          title: draft.title || null,
          description: draft.description || null,
          locationDetail: draft.locationDetail || null,
          prioritySuggestion: draft.priority || null,
          aiSummary: draft.aiSummary || null,
        },
      });

      const assistantMsg = {
        id: createClientId(),
        role: 'assistant',
        content: res.assistantMessage,
        safetyWarning: res.safetyWarning || null,
        missingInformation: res.missingInformation || [],
        createdAt: new Date().toISOString(),
      };
      setMessages((prev) => [...prev, assistantMsg]);
      setDraft((prev) => mergeAiDraftResponse(prev, res.draft || {}, editedFields));

      if (res.safetyWarning) {
        setSafetyWarning(res.safetyWarning);
      }
      setReadyForReview(Boolean(res.readyForReview));
    } catch (err) {
      setAiError(formatAiErrorMessage(err));
      setInputText(text);
      setMessages((prev) => prev.filter((m) => m.id !== userMsg.id));
    } finally {
      sendLockRef.current = false;
      setSending(false);
    }
  };

  const handleConfirmSubmit = async () => {
    if (submitLockRef.current || submitting) return;
    const errors = validateAiDraft(draft);
    setValidationErrors(errors);
    if (Object.keys(errors).length > 0) return;

    submitLockRef.current = true;
    setSubmitting(true);
    try {
      const created = await aiComplaintsApi.confirm({
        clientRequestId,
        apartmentId: Number(draft.apartmentId),
        categoryId: Number(draft.categoryId),
        title: draft.title.trim(),
        description: draft.description.trim(),
        locationDetail: draft.locationDetail ? draft.locationDetail.trim() : '',
        priority: draft.priority || 'MEDIUM',
        aiSummary: draft.aiSummary ? draft.aiSummary.trim() : null,
        aiSuggestedPriority: draft.aiSuggestedPriority || null,
        aiSuggestedCategoryCode: draft.aiSuggestedCategoryCode || null,
        attachments,
      });

      clearAiDraftSession(userId);
      toast.success(`Đã gửi phản ánh ${created.code} thành công`);
      navigate(`/resident/complaints/${created.id}`);
    } catch (err) {
      toast.error(formatAiErrorMessage(err));
    } finally {
      submitLockRef.current = false;
      setSubmitting(false);
    }
  };

  if (loading) return <LoadingState message="Đang khởi tạo trợ lý HomeHub AI..." />;
  if (loadError) return <ErrorState message={loadError} onRetry={loadInitialData} />;

  return (
    <div className="space-y-5 min-w-0">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div className="flex items-start gap-3 min-w-0">
          <Button
            variant="secondary"
            size="sm"
            onClick={() => navigate('/resident/complaints')}
            className="shrink-0"
          >
            <ArrowLeft className="h-4 w-4" /> Quay lại
          </Button>
          <div className="min-w-0">
            <h1 className="text-xl sm:text-2xl font-semibold text-ocean-text flex items-center gap-2 break-words">
              <Bot className="h-6 w-6 text-ocean-primary shrink-0" />
              <span>HomeHub AI – Hỗ trợ gửi phản ánh</span>
            </h1>
            <p className="text-sm text-ocean-text/65 mt-0.5 break-words">
              Mô tả sự cố bằng tiếng Việt tự nhiên, xem trước bản nháp và xác nhận gửi tới Ban quản
              lý
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-2 shrink-0">
          <Button
            variant="secondary"
            size="sm"
            onClick={handleRequestReset}
            disabled={sending || submitting}
          >
            <RotateCcw className="h-4 w-4" /> Cuộc trò chuyện mới
          </Button>
          <Button
            variant="secondary"
            size="sm"
            onClick={() => handleFallbackToForm()}
            disabled={submitting}
          >
            <FileEdit className="h-4 w-4" /> Dùng form truyền thống
          </Button>
        </div>
      </div>

      {!hasVerifiedApartments && (
        <Card>
          <div className="flex flex-wrap items-center justify-between gap-3 text-sm">
            <div className="flex items-start gap-2.5 text-ocean-text min-w-0">
              <Building2 className="h-5 w-5 text-semantic-warning shrink-0 mt-0.5" />
              <div className="min-w-0">
                <div className="font-semibold">Tài khoản chưa có căn hộ được xác minh</div>
                <p className="text-ocean-text/70 mt-0.5">
                  Bạn cần hoàn tất khai báo và được Ban quản lý xác minh căn hộ trước khi gửi phản
                  ánh.
                </p>
              </div>
            </div>
            <Link to="/resident/apartment" className={buttonVariants({ size: 'sm' })}>
              Khai báo căn hộ
            </Link>
          </div>
        </Card>
      )}

      {hasVerifiedApartments && !isAiAvailable && (
        <Card>
          <div className="flex flex-wrap items-center justify-between gap-3 text-sm">
            <div className="flex items-start gap-2.5 text-ocean-text min-w-0">
              <AlertCircle className="h-5 w-5 text-semantic-warning shrink-0 mt-0.5" />
              <div className="min-w-0">
                <div className="font-semibold">Trợ lý AI hiện chưa sẵn sàng</div>
                <p className="text-ocean-text/70 mt-0.5">
                  Hệ thống AI chưa được kích hoạt hoặc đang tạm ngưng. Bạn vẫn có thể gửi phản ánh
                  ngay bằng biểu mẫu truyền thống.
                </p>
              </div>
            </div>
            <Button size="sm" onClick={() => handleFallbackToForm()}>
              <FileEdit className="h-4 w-4" /> Chuyển sang form truyền thống
            </Button>
          </div>
        </Card>
      )}

      {readyForReview && (
        <div className="xl:hidden rounded-xl border border-ocean-primary/30 bg-ocean-surface-muted/70 px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
          <span className="font-medium text-ocean-primary-strong">
            Đã tổng hợp bản xem trước phản ánh. Kiểm tra và bấm xác nhận để gửi.
          </span>
          <Button
            size="sm"
            variant="primary"
            onClick={() => draftRef.current?.scrollIntoView({ behavior: 'smooth' })}
          >
            Xem bản nháp
          </Button>
        </div>
      )}

      <div className="grid grid-cols-1 xl:grid-cols-12 gap-5 items-start min-w-0">
        <div className="xl:col-span-7 min-w-0">
          <Card
            title="Hội thoại với HomeHub AI"
            subtitle="Hệ thống chỉ tạo phản ánh chính thức sau khi bạn xác nhận ở bản xem trước"
          >
            <div className="flex flex-col gap-4 min-w-0">
              <ChatMessageList
                messages={messages}
                sending={sending}
                disabled={!isAiAvailable || !hasVerifiedApartments}
                onSelectQuickPrompt={(promptText) => sendMessage(promptText)}
              />

              {aiError && (
                <div
                  role="alert"
                  className="rounded-lg border border-semantic-danger/30 bg-red-50 px-3 py-2.5 text-xs text-red-800 flex flex-wrap items-center justify-between gap-2"
                >
                  <span className="break-words min-w-0 flex-1">{aiError}</span>
                  <div className="flex flex-wrap items-center gap-2 shrink-0">
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => sendMessage(inputText)}
                      disabled={sending || !trimmedInputLength || isOverLimit}
                    >
                      Thử lại
                    </Button>
                    <Button
                      size="sm"
                      variant="primary"
                      onClick={() => handleFallbackToForm(inputText)}
                    >
                      Chuyển sang form
                    </Button>
                  </div>
                </div>
              )}

              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  sendMessage();
                }}
                className="space-y-2 pt-2 border-t border-ocean-border/10 min-w-0"
              >
                <div className="flex gap-2 items-end min-w-0">
                  <textarea
                    ref={textareaRef}
                    rows={2}
                    value={inputText}
                    disabled={sending || !isAiAvailable || !hasVerifiedApartments}
                    placeholder={
                      !isAiAvailable
                        ? 'Trợ lý AI hiện không khả dụng...'
                        : 'Nhập mô tả sự cố (VD: Đèn hành lang tầng 5 bị hỏng từ tối qua)...'
                    }
                    onChange={(e) => setInputText(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && !e.shiftKey) {
                        e.preventDefault();
                        sendMessage();
                      }
                    }}
                    aria-label="Nội dung mô tả sự cố"
                    aria-invalid={isOverLimit}
                    className={`flex-1 min-w-0 resize-none overflow-y-auto rounded-lg border bg-white px-3 py-2 text-sm text-ocean-text placeholder:text-ocean-text/40 focus:outline-none focus:ring-2 disabled:bg-ocean-surface/60 ${
                      isOverLimit
                        ? 'border-semantic-danger focus:border-semantic-danger focus:ring-semantic-danger/20'
                        : 'border-ocean-border/25 focus:border-ocean-primary focus:ring-ocean-primary/20'
                    }`}
                  />
                  <Button
                    type="submit"
                    loading={sending}
                    disabled={
                      sending ||
                      !trimmedInputLength ||
                      isOverLimit ||
                      !isAiAvailable ||
                      !hasVerifiedApartments
                    }
                    aria-label="Gửi tin nhắn"
                    className="shrink-0"
                  >
                    <Send className="h-4 w-4" />
                    <span className="hidden sm:inline">Gửi</span>
                  </Button>
                </div>

                {isOverLimit && (
                  <p role="alert" className="text-xs font-medium text-semantic-danger">
                    Nội dung đang vượt quá giới hạn tối đa {maxLength} ký tự ({inputText.length}/
                    {maxLength}). Vui lòng rút gọn trước khi gửi.
                  </p>
                )}

                <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-ocean-text/55">
                  <span>Nhấn Enter để gửi, Shift + Enter để xuống dòng</span>
                  <span className={isOverLimit ? 'text-semantic-danger font-semibold' : ''}>
                    {inputText.length}/{maxLength}
                  </span>
                </div>
              </form>
            </div>
          </Card>
        </div>

        <div className="xl:col-span-5 min-w-0" ref={draftRef}>
          <ComplaintDraftCard
            draft={draft}
            apartments={apartments}
            categories={categories}
            attachments={attachments}
            safetyWarning={safetyWarning}
            readyForReview={readyForReview}
            submitting={submitting}
            validationErrors={validationErrors}
            onChangeField={handleFieldChange}
            onChangeAttachments={setAttachments}
            onConfirm={handleConfirmSubmit}
            onFallbackToForm={() => handleFallbackToForm()}
          />
        </div>
      </div>

      <ConfirmDialog
        open={resetConfirmOpen}
        onClose={() => setResetConfirmOpen(false)}
        onConfirm={performResetConversation}
        title="Bắt đầu cuộc trò chuyện mới?"
        message="Nội dung hội thoại và bản nháp phản ánh hiện tại sẽ bị xóa. Bạn có chắc muốn bắt đầu lại không?"
        confirmText="Xóa & bắt đầu mới"
        variant="danger"
      />
    </div>
  );
}

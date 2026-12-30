import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertCircle,
  Bot,
  Check,
  Copy,
  RefreshCw,
  RotateCcw,
  Send,
  ShieldCheck,
  Sparkles,
  User,
} from 'lucide-react';
import { homehubAiApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import {
  clearHomeHubAiSession,
  formatAiErrorMessage,
  getHomeHubAiStorageKey,
} from '../../utils/ai-complaint-helpers';
import { Badge, Button, Card, ErrorState, LoadingState } from '../../components/ui';

function buildQuickQuestions(roles = []) {
  if (roles.includes('ACCOUNTANT')) {
    return [
      'Quy trình cấu hình biểu giá điện nước bậc thang và xuất hóa đơn hàng loạt?',
      'Hóa đơn cho phép thanh toán một phần và đánh dấu OVERDUE hoạt động thế nào?',
      'Danh mục phí hiện hành và hạn thanh toán mặc định của tòa nhà là bao nhiêu?',
    ];
  }
  if (roles.includes('TECHNICIAN')) {
    return [
      'Quy trình nhận việc phản ánh, tải ảnh trước/sau sửa chữa và báo cáo hoàn thành?',
      'Cách chụp ảnh đồng hồ điện/nước để AI đọc chỉ số và xử lý khi ảnh bị mờ?',
      'Hướng dẫn kiểm tra bảo trì thiết bị bằng mã QR?',
    ];
  }
  if (roles.includes('ADMIN') || roles.includes('MANAGER')) {
    return [
      'Quy trình tiếp nhận, phân công kỹ thuật viên và nghiệm thu phản ánh cư dân?',
      'Cách tạo kỳ ghi chỉ số điện nước cho 60 căn hộ và phân công nhân sự?',
      'Quy định duyệt hồ sơ cư trú và đồng bộ dữ liệu Google Sheets?',
    ];
  }
  return [
    'Phí dịch vụ hiện hành và hạn thanh toán hóa đơn hàng tháng của tòa nhà?',
    'Hướng dẫn gửi phản ánh sự cố và theo dõi chỉ số điện nước căn hộ?',
    'Tóm tắt nội quy chung cư và các thông báo mới nhất?',
  ];
}

export function HomeHubAiAssistantPage() {
  const { user, hasAnyRole } = useAuth();
  const toast = useToast();
  const userId = user?.id ?? null;

  const [status, setStatus] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [sendError, setSendError] = useState('');
  const [lastFailedQuestion, setLastFailedQuestion] = useState('');
  const [copiedId, setCopiedId] = useState(null);

  const listEndRef = useRef(null);
  const hydratedRef = useRef(false);
  const sendLockRef = useRef(false);
  const quickQuestions = useMemo(() => buildQuickQuestions(user?.roles || []), [user?.roles]);

  const loadStatus = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const s = await homehubAiApi.status();
      setStatus(s);
      const key = getHomeHubAiStorageKey(userId);
      if (key) {
        try {
          const raw = sessionStorage.getItem(key);
          if (raw) {
            const parsed = JSON.parse(raw);
            setMessages(Array.isArray(parsed) ? parsed : []);
          } else {
            setMessages([]);
          }
        } catch {
          setMessages([]);
        }
      } else {
        setMessages([]);
      }
      hydratedRef.current = true;
    } catch (err) {
      setLoadError(formatAiErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadStatus();
  }, [loadStatus]);

  useEffect(() => {
    if (!hydratedRef.current) return;
    const key = getHomeHubAiStorageKey(userId);
    if (!key) return;
    try {
      sessionStorage.setItem(key, JSON.stringify(messages.slice(-20)));
    } catch {
      // ignore storage quota
    }
  }, [messages, userId]);

  useEffect(() => {
    listEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, sending]);

  const sendQuestion = async (rawText) => {
    const text = (rawText ?? input).trim();
    if (!text || sendLockRef.current || sending || !status?.available) return;
    const maxLen = status?.maxMessageLength || 1000;
    if (text.length > maxLen) {
      toast.error(`Câu hỏi tối đa ${maxLen} ký tự`);
      return;
    }

    sendLockRef.current = true;
    const maxHistory = Math.max(1, (status?.maxHistoryMessages || 20) - 1);
    const userMsg = { id: `${Date.now()}-u`, role: 'user', content: text };
    const historyPayload = messages.slice(-maxHistory).map((m) => ({
      role: m.role,
      content: m.content,
    }));

    setMessages((prev) => [...prev, userMsg]);
    if (rawText === undefined) setInput('');
    setSendError('');
    setLastFailedQuestion('');
    setSending(true);

    try {
      const res = await homehubAiApi.ask({
        question: text,
        history: historyPayload,
      });
      setMessages((prev) => [
        ...prev,
        {
          id: `${Date.now()}-a`,
          role: 'assistant',
          content: res.answer,
          suggestedNextSteps: res.suggestedNextSteps || [],
          referencedTopics: res.referencedTopics || [],
          aiLabel: res.aiLabel,
        },
      ]);
    } catch (err) {
      setMessages((prev) => prev.filter((m) => m.id !== userMsg.id));
      if (rawText === undefined) setInput(text);
      setSendError(formatAiErrorMessage(err));
      setLastFailedQuestion(text);
    } finally {
      sendLockRef.current = false;
      setSending(false);
    }
  };

  const handleReset = () => {
    setMessages([]);
    setSendError('');
    setLastFailedQuestion('');
    clearHomeHubAiSession(userId);
  };

  const handleCopy = async (id, text) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedId(id);
      toast.success('Đã sao chép câu trả lời');
      window.setTimeout(() => setCopiedId(null), 1800);
    } catch {
      toast.error('Không thể sao chép tự động');
    }
  };

  if (loading) return <LoadingState message="Đang khởi tạo HomeHub AI..." />;
  if (loadError) return <ErrorState message={loadError} onRetry={loadStatus} />;

  const isStaff = hasAnyRole(['ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN']);
  const maxLen = status?.maxMessageLength || 1000;

  return (
    <div className="space-y-5 max-w-5xl mx-auto">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-semibold text-ocean-text">Hỏi đáp HomeHub AI</h1>
            {status?.roleScopeLabel && <Badge variant="info">{status.roleScopeLabel}</Badge>}
            <Badge variant={status?.available ? 'success' : 'warning'}>
              {status?.available
                ? `Gemini sẵn sàng${status?.model ? ` (${status.model})` : ''}`
                : 'Chưa cấu hình GEMINI_API_KEY'}
            </Badge>
          </div>
          <p className="text-sm text-ocean-text/65 mt-1">
            {isStaff
              ? 'Tra cứu quy trình nghiệp vụ, biểu phí, thông báo và nội quy trong phạm vi quyền hạn của bạn'
              : 'Hỏi về nội quy chung cư, thông báo mới, phí dịch vụ và hướng dẫn sử dụng HomeHub'}
          </p>
        </div>

        {messages.length > 0 && (
          <Button variant="secondary" size="sm" onClick={handleReset} disabled={sending}>
            <RotateCcw className="h-4 w-4" /> Cuộc trò chuyện mới
          </Button>
        )}
      </div>

      {!status?.available && (
        <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900 flex items-start gap-3">
          <AlertCircle className="h-5 w-5 shrink-0 text-amber-600 mt-0.5" />
          <div>
            <div className="font-semibold">Google Gemini API chưa sẵn sàng</div>
            <p className="mt-0.5 text-xs sm:text-sm">
              Hệ thống chưa được cấu hình biến môi trường{' '}
              <code className="font-mono">GEMINI_API_KEY</code> ở Backend hoặc dịch vụ AI đang tắt.
              Khi quản trị viên thêm API Key hợp lệ, tính năng hỏi đáp thông minh sẽ tự động kích
              hoạt.
            </p>
          </div>
        </div>
      )}

      <Card>
        <div className="space-y-4">
          {/* Quick suggestions */}
          <div className="space-y-2">
            <div className="text-xs font-medium text-ocean-text/65 flex items-center gap-1.5">
              <Sparkles className="h-3.5 w-3.5 text-ocean-primary" /> Câu hỏi gợi ý theo vai trò:
            </div>
            <div className="flex flex-wrap gap-2">
              {quickQuestions.map((q) => (
                <button
                  key={q}
                  type="button"
                  disabled={!status?.available || sending}
                  onClick={() => sendQuestion(q)}
                  className="text-left text-xs rounded-full border border-ocean-border/25 bg-ocean-surface px-3 py-1.5 text-ocean-text hover:bg-ocean-primary/10 disabled:opacity-50 transition-colors"
                >
                  {q}
                </button>
              ))}
            </div>
          </div>

          {/* Chat history */}
          <div className="rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-4 min-h-[320px] max-h-[500px] overflow-y-auto space-y-4">
            {messages.length === 0 ? (
              <div className="h-60 flex flex-col items-center justify-center text-center text-ocean-text/60 space-y-2">
                <Bot className="h-10 w-10 text-ocean-primary/70" />
                <p className="text-sm font-medium text-ocean-text">
                  Xin chào {user?.fullName || ''}! Tôi là HomeHub AI.
                </p>
                <p className="text-xs max-w-md">
                  Hãy đặt câu hỏi bằng tiếng Việt hoặc chọn gợi ý phía trên. Mọi câu trả lời đều
                  tuân thủ phân quyền chỉ đọc và không tự thay đổi dữ liệu hệ thống.
                </p>
              </div>
            ) : (
              messages.map((m) => (
                <div
                  key={m.id}
                  className={`flex gap-3 ${m.role === 'user' ? 'justify-end' : 'justify-start'}`}
                >
                  {m.role === 'assistant' && (
                    <div className="h-8 w-8 rounded-full bg-ocean-primary text-white flex items-center justify-center shrink-0">
                      <Bot className="h-4 w-4" />
                    </div>
                  )}
                  <div
                    className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm space-y-2 ${
                      m.role === 'user'
                        ? 'bg-ocean-primary text-white'
                        : 'bg-white border border-ocean-border/15 text-ocean-text shadow-sm'
                    }`}
                  >
                    <p className="whitespace-pre-line">{m.content}</p>
                    {m.role === 'assistant' && m.referencedTopics?.length > 0 && (
                      <div className="flex flex-wrap gap-1.5 pt-1">
                        {m.referencedTopics.map((topic, idx) => (
                          <span
                            key={idx}
                            className="inline-flex items-center rounded-full bg-ocean-surface px-2 py-0.5 text-[11px] font-medium text-ocean-primary-strong border border-ocean-border/15"
                          >
                            #{topic}
                          </span>
                        ))}
                      </div>
                    )}
                    {m.role === 'assistant' && m.suggestedNextSteps?.length > 0 && (
                      <div className="pt-2 border-t border-ocean-border/10 space-y-1">
                        <div className="text-[11px] font-semibold text-ocean-text/65">
                          Gợi ý bước tiếp theo:
                        </div>
                        <ul className="list-disc pl-4 text-xs text-ocean-text/80 space-y-0.5">
                          {m.suggestedNextSteps.map((s, idx) => (
                            <li key={idx}>{s}</li>
                          ))}
                        </ul>
                      </div>
                    )}
                    {m.role === 'assistant' && (
                      <div className="pt-1 flex flex-wrap items-center justify-between gap-2 text-[11px] text-ocean-text/55">
                        <span className="inline-flex items-center gap-1">
                          <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" />
                          {m.aiLabel || 'Google Gemini AI'}
                        </span>
                        <button
                          type="button"
                          onClick={() => handleCopy(m.id, m.content)}
                          className="inline-flex items-center gap-1 text-ocean-primary-strong hover:underline"
                        >
                          {copiedId === m.id ? (
                            <Check className="h-3 w-3" />
                          ) : (
                            <Copy className="h-3 w-3" />
                          )}
                          {copiedId === m.id ? 'Đã sao chép' : 'Sao chép'}
                        </button>
                      </div>
                    )}
                  </div>
                  {m.role === 'user' && (
                    <div className="h-8 w-8 rounded-full bg-ocean-surface border border-ocean-border/25 text-ocean-text flex items-center justify-center shrink-0">
                      <User className="h-4 w-4" />
                    </div>
                  )}
                </div>
              ))
            )}

            {sending && (
              <div className="flex gap-3 items-center text-xs text-ocean-text/70">
                <div className="h-8 w-8 rounded-full bg-ocean-primary text-white flex items-center justify-center shrink-0">
                  <Bot className="h-4 w-4 animate-pulse" />
                </div>
                <span>Gemini đang tổng hợp câu trả lời theo phạm vi quyền của bạn...</span>
              </div>
            )}
            <div ref={listEndRef} />
          </div>

          {sendError && (
            <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-xs text-red-800 flex flex-wrap items-center justify-between gap-2">
              <span>{sendError}</span>
              {lastFailedQuestion && (
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={() => sendQuestion(lastFailedQuestion)}
                  loading={sending}
                >
                  <RefreshCw className="h-3.5 w-3.5" /> Thử lại
                </Button>
              )}
            </div>
          )}

          {/* Input composer */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              sendQuestion();
            }}
            className="space-y-1.5"
          >
            <div className="flex gap-2 items-end">
              <textarea
                rows={2}
                value={input}
                maxLength={maxLen + 50}
                disabled={!status?.available || sending}
                onChange={(e) => setInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    sendQuestion();
                  }
                }}
                placeholder={
                  status?.available
                    ? 'Nhập câu hỏi của bạn (Enter để gửi, Shift+Enter xuống dòng)...'
                    : 'Cần cấu hình GEMINI_API_KEY để sử dụng trợ lý AI'
                }
                className="flex-1 rounded-xl border border-ocean-border/25 px-3.5 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-ocean-primary/30 disabled:bg-slate-100 resize-y"
              />
              <Button
                type="submit"
                loading={sending}
                disabled={!status?.available || !input.trim() || input.trim().length > maxLen}
              >
                <Send className="h-4 w-4" /> Gửi
              </Button>
            </div>
            <div className="flex justify-between text-[11px] text-ocean-text/55">
              <span>
                Không gửi mật khẩu, token hoặc thông tin thanh toán nhạy cảm vào khung chat.
              </span>
              <span>
                {input.trim().length}/{maxLen}
              </span>
            </div>
          </form>
        </div>
      </Card>
    </div>
  );
}

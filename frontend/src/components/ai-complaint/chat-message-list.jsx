import { useEffect, useRef } from 'react';
import { AlertTriangle, Bot, Check, Sparkles, User } from 'lucide-react';

const QUICK_PROMPTS = [
  'Nước dưới bồn rửa nhà bếp bị rò rỉ từ sáng nay',
  'Đèn hành lang tầng 5 bị chập chờn không sáng',
  'Thang máy tòa nhà phát ra tiếng kêu lạ khi vận hành',
  'Nội quy giờ yên tĩnh và sửa chữa căn hộ là gì?',
  'Biểu phí quản lý và gửi xe hiện hành thế nào?',
];

function formatMessageTime(isoString) {
  if (!isoString) return '';
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return '';
  return date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' });
}

export function ChatMessageList({
  messages = [],
  sending = false,
  disabled = false,
  onSelectQuickPrompt,
}) {
  const bottomRef = useRef(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages.length, sending]);

  return (
    <div
      className="flex-1 overflow-y-auto overflow-x-hidden space-y-4 pr-1 min-h-[280px] max-h-[440px] sm:max-h-[480px]"
      aria-live="polite"
    >
      {messages.length === 0 ? (
        <div className="rounded-xl border border-ocean-border/15 bg-ocean-surface/60 p-4 space-y-3">
          <div className="flex items-start gap-3">
            <div className="h-9 w-9 rounded-full bg-ocean-primary text-white flex items-center justify-center shrink-0">
              <Bot className="h-5 w-5" />
            </div>
            <div className="min-w-0 text-sm text-ocean-text space-y-1">
              <p className="font-semibold text-ocean-primary-strong">
                Xin chào! Tôi là HomeHub AI.
              </p>
              <p className="text-ocean-text/80 break-words">
                Hãy mô tả sự cố bạn đang gặp bằng tiếng Việt tự nhiên hoặc hỏi nhanh về nội quy,
                biểu phí tòa nhà. Tôi sẽ hỗ trợ phân loại sự cố và tạo bản xem trước để bạn kiểm tra
                trước khi gửi.
              </p>
            </div>
          </div>

          <div className="pt-1">
            <div className="text-xs font-medium text-ocean-text/65 mb-2 flex items-center gap-1">
              <Sparkles className="h-3.5 w-3.5 text-ocean-primary shrink-0" />
              <span>Gợi ý mô tả nhanh:</span>
            </div>
            <div className="flex flex-wrap gap-2">
              {QUICK_PROMPTS.map((prompt) => (
                <button
                  key={prompt}
                  type="button"
                  disabled={disabled || sending}
                  onClick={() => onSelectQuickPrompt?.(prompt)}
                  className="text-left text-xs rounded-lg border border-ocean-primary/25 bg-white px-3 py-1.5 text-ocean-primary-strong hover:bg-ocean-surface-muted/70 disabled:opacity-50 transition-colors duration-fast focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary break-words"
                >
                  {prompt}
                </button>
              ))}
            </div>
          </div>
        </div>
      ) : (
        messages.map((msg) => {
          const isUser = msg.role === 'user';
          const timeText = formatMessageTime(msg.createdAt);

          return (
            <div
              key={msg.id}
              className={`flex items-start gap-2.5 min-w-0 ${isUser ? 'justify-end' : 'justify-start'}`}
            >
              {!isUser && (
                <div
                  className="h-8 w-8 rounded-full bg-ocean-primary text-white flex items-center justify-center shrink-0 mt-0.5"
                  aria-hidden="true"
                >
                  <Bot className="h-4 w-4" />
                </div>
              )}

              <div
                className={`max-w-[85%] min-w-0 space-y-1.5 ${isUser ? 'items-end flex flex-col' : ''}`}
              >
                <div
                  className={`max-w-full rounded-2xl px-3.5 py-2.5 text-sm whitespace-pre-wrap break-words [overflow-wrap:anywhere] leading-relaxed ${
                    isUser
                      ? 'bg-ocean-primary text-white rounded-tr-sm'
                      : 'bg-ocean-surface border border-ocean-border/15 text-ocean-text rounded-tl-sm'
                  }`}
                >
                  {msg.content}
                </div>

                <div
                  className={`flex items-center gap-1.5 text-[11px] text-ocean-text/55 px-1 ${
                    isUser ? 'justify-end' : 'justify-start'
                  }`}
                >
                  <span>{isUser ? 'Bạn' : 'HomeHub AI'}</span>
                  {timeText && (
                    <>
                      <span>•</span>
                      <span>{timeText}</span>
                    </>
                  )}
                  {isUser && (
                    <span className="inline-flex items-center gap-0.5 text-ocean-primary-strong">
                      <Check className="h-3 w-3" /> Đã gửi
                    </span>
                  )}
                </div>

                {!isUser && msg.safetyWarning && (
                  <div className="rounded-lg border border-semantic-danger/40 bg-red-50 px-3 py-2 text-xs text-red-800 flex items-start gap-2 break-words">
                    <AlertTriangle className="h-4 w-4 text-semantic-danger shrink-0 mt-0.5" />
                    <span>{msg.safetyWarning}</span>
                  </div>
                )}

                {!isUser &&
                  Array.isArray(msg.missingInformation) &&
                  msg.missingInformation.length > 0 && (
                    <div className="text-xs text-ocean-text/70 px-1 break-words">
                      Cần bổ sung:{' '}
                      <span className="font-medium">{msg.missingInformation.join(', ')}</span>
                    </div>
                  )}
              </div>

              {isUser && (
                <div
                  className="h-8 w-8 rounded-full bg-ocean-surface-muted text-ocean-primary-strong flex items-center justify-center shrink-0 mt-0.5"
                  aria-hidden="true"
                >
                  <User className="h-4 w-4" />
                </div>
              )}
            </div>
          );
        })
      )}

      {sending && (
        <div
          className="flex items-start gap-2.5"
          role="status"
          aria-label="HomeHub AI đang nhập phản hồi"
        >
          <div className="h-8 w-8 rounded-full bg-ocean-primary text-white flex items-center justify-center shrink-0">
            <Bot className="h-4 w-4" />
          </div>
          <div className="rounded-2xl rounded-tl-sm bg-ocean-surface border border-ocean-border/15 px-3.5 py-2.5 text-sm text-ocean-text/75 flex items-center gap-2">
            <span className="flex items-center gap-1" aria-hidden="true">
              <span className="h-1.5 w-1.5 rounded-full bg-ocean-primary animate-bounce [animation-delay:-0.2s]" />
              <span className="h-1.5 w-1.5 rounded-full bg-ocean-primary animate-bounce [animation-delay:-0.1s]" />
              <span className="h-1.5 w-1.5 rounded-full bg-ocean-primary animate-bounce" />
            </span>
            <span>HomeHub AI đang nhập phản hồi...</span>
          </div>
        </div>
      )}

      <div ref={bottomRef} />
    </div>
  );
}

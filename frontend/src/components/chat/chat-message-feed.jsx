import { Fragment } from 'react';
import {
  ArrowDown,
  Check,
  CheckCheck,
  CornerUpLeft,
  Loader2,
  MessageCircle,
  Pencil,
  Pin,
  PinOff,
  RotateCcw,
  Trash2,
} from 'lucide-react';
import {
  CHAT_ROLE_BADGES,
  formatChatDateDivider,
  formatChatTime,
  getInitials,
  isSameCalendarDay,
} from '../../utils/chat-helpers';
import { ChatAttachmentList } from './chat-attachment-preview';

function renderMessageContentWithMentions(content, isMine) {
  if (!content) return null;
  const parts = String(content).split(/(@[A-Za-z0-9_.-]{2,60})/g);
  return parts.map((part, idx) => {
    if (part.startsWith('@') && part.length > 2) {
      return (
        <span
          key={idx}
          className={`rounded px-1 font-semibold ${
            isMine ? 'bg-white/20 text-white' : 'bg-ocean-primary/15 text-ocean-primary'
          }`}
        >
          {part}
        </span>
      );
    }
    return <Fragment key={idx}>{part}</Fragment>;
  });
}

export function ChatMessageFeed({
  messageContainerRef,
  handleMessageScroll,
  hasMoreByRoom,
  activeRoomId,
  handleLoadOlder,
  loadingOlder,
  loadingMessages,
  activeMessages,
  activeRoom,
  userId,
  setReplyTarget,
  setEditingMessage,
  setDraftText,
  textareaRef,
  handleTogglePin,
  handleRecall,
  handleDeleteMessage,
  messagesEndRef,
  showScrollBottomBtn,
  pendingNewCount,
  scrollToBottom,
}) {
  return (
    <>
      <div
        ref={messageContainerRef}
        onScroll={handleMessageScroll}
        className="min-h-0 flex-1 overflow-y-auto px-3 py-3 space-y-3"
      >
        {hasMoreByRoom[activeRoomId] && (
          <div className="flex justify-center">
            <button
              type="button"
              onClick={handleLoadOlder}
              disabled={loadingOlder}
              className="inline-flex items-center gap-1 rounded-full border border-ocean-border/20 bg-white px-3 py-1 text-[11px] font-medium text-ocean-primary shadow-sm hover:bg-ocean-surface disabled:opacity-50"
            >
              {loadingOlder && <Loader2 className="h-3 w-3 animate-spin" />}
              Tải tin nhắn cũ hơn
            </button>
          </div>
        )}

        {loadingMessages && activeMessages.length === 0 ? (
          <div className="flex h-full items-center justify-center text-xs text-ocean-text/60">
            <Loader2 className="mr-1.5 h-4 w-4 animate-spin" />
            Đang tải lịch sử trò chuyện...
          </div>
        ) : activeMessages.length === 0 ? (
          <div className="flex h-full flex-col items-center justify-center text-center px-4">
            <MessageCircle className="mb-2 h-8 w-8 text-ocean-primary/35" />
            <p className="text-xs font-medium text-ocean-text/75">
              Chưa có tin nhắn nào trong nhóm "{activeRoom.name}"
            </p>
            <p className="mt-0.5 text-[11px] text-ocean-text/55">
              Hãy gửi lời chào để bắt đầu trao đổi realtime!
            </p>
          </div>
        ) : (
          activeMessages.map((msg, idx) => {
            const prevMsg = idx > 0 ? activeMessages[idx - 1] : null;
            const showDateDivider =
              !prevMsg || !isSameCalendarDay(prevMsg.createdAt, msg.createdAt);

            const isMine = Number(msg.senderUserId) === Number(userId);
            const primarySenderRole = msg.senderRoles?.[0];
            const roleMeta = primarySenderRole ? CHAT_ROLE_BADGES[primarySenderRole] : null;
            const isLastMine =
              isMine &&
              idx ===
                activeMessages.reduce(
                  (last, m, i) => (Number(m.senderUserId) === Number(userId) ? i : last),
                  -1,
                );

            return (
              <Fragment key={msg.id || msg.clientMessageId}>
                {showDateDivider && msg.createdAt && (
                  <div className="flex justify-center py-1">
                    <span className="rounded-full bg-slate-200/75 px-2.5 py-0.5 text-[10px] font-medium text-slate-600">
                      {formatChatDateDivider(msg.createdAt)}
                    </span>
                  </div>
                )}

                <div className={`group flex gap-2 ${isMine ? 'justify-end' : 'justify-start'}`}>
                  {!isMine && (
                    <div
                      title={msg.senderName}
                      className="mt-1 flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-ocean-primary/15 text-[10px] font-semibold text-ocean-primary overflow-hidden"
                    >
                      {msg.senderAvatarUrl ? (
                        <img
                          src={msg.senderAvatarUrl}
                          alt={msg.senderName}
                          className="h-full w-full object-cover"
                        />
                      ) : (
                        getInitials(msg.senderName)
                      )}
                    </div>
                  )}

                  <div
                    className={`max-w-[78%] flex flex-col ${isMine ? 'items-end' : 'items-start'}`}
                  >
                    {!isMine && (
                      <div className="mb-0.5 flex items-center gap-1.5 px-1">
                        <span className="text-[11px] font-semibold text-ocean-text">
                          {msg.senderName}
                        </span>
                        {roleMeta && (
                          <span
                            className={`rounded border px-1 py-0 text-[9px] font-medium ${roleMeta.className}`}
                          >
                            {roleMeta.label}
                          </span>
                        )}
                      </div>
                    )}

                    <div
                      className={`relative rounded-2xl px-3 py-2 text-xs shadow-sm ${
                        msg.recalled
                          ? 'border border-slate-200 bg-slate-100 italic text-slate-500'
                          : isMine
                            ? 'bg-ocean-primary text-white rounded-br-md'
                            : 'border border-ocean-border/15 bg-white text-ocean-text rounded-bl-md'
                      }`}
                    >
                      {msg.replyTo && !msg.recalled && (
                        <div
                          className={`mb-1.5 rounded-lg border-l-2 px-2 py-1 text-[11px] ${
                            isMine
                              ? 'border-white/70 bg-white/15 text-white/95'
                              : 'border-ocean-primary bg-ocean-surface/80 text-ocean-text/80'
                          }`}
                        >
                          <div className="font-semibold text-[10px]">{msg.replyTo.senderName}</div>
                          <div className="truncate">
                            {msg.replyTo.recalled
                              ? 'Tin nhắn đã được thu hồi'
                              : msg.replyTo.content || '[Tệp đính kèm]'}
                          </div>
                        </div>
                      )}

                      {msg.content && (
                        <div className="whitespace-pre-wrap break-words leading-relaxed">
                          {msg.recalled
                            ? msg.content
                            : renderMessageContentWithMentions(msg.content, isMine)}
                        </div>
                      )}

                      {!msg.recalled && (
                        <ChatAttachmentList attachments={msg.attachments} isMine={isMine} />
                      )}

                      <div
                        className={`mt-1 flex items-center gap-1.5 text-[10px] ${
                          msg.recalled
                            ? 'text-slate-400'
                            : isMine
                              ? 'justify-end text-white/75'
                              : 'text-ocean-text/50'
                        }`}
                      >
                        {msg.pinned && (
                          <Pin className="h-2.5 w-2.5 text-amber-400" title="Đã ghim" />
                        )}
                        {msg.edited && !msg.recalled && (
                          <span className="italic">(đã chỉnh sửa)</span>
                        )}
                        <span>{formatChatTime(msg.createdAt)}</span>
                        {isLastMine && !msg.recalled && (
                          <span
                            className="inline-flex items-center gap-0.5"
                            title={
                              msg.deliveryStatus === 'SENDING'
                                ? 'Đang gửi...'
                                : msg.readCount > 0 || msg.deliveryStatus === 'READ'
                                  ? `${Math.max(msg.readCount || 1, 1)} người đã đọc`
                                  : msg.deliveryStatus === 'DELIVERED'
                                    ? 'Đã nhận'
                                    : 'Đã gửi'
                            }
                          >
                            {msg.deliveryStatus === 'SENDING' ? (
                              <Loader2 className="h-3 w-3 animate-spin" />
                            ) : msg.readCount > 0 || msg.deliveryStatus === 'READ' ? (
                              <CheckCheck className="h-3 w-3 text-emerald-200" />
                            ) : msg.deliveryStatus === 'DELIVERED' ? (
                              <CheckCheck className="h-3 w-3 text-white/70" />
                            ) : (
                              <Check className="h-3 w-3" />
                            )}
                          </span>
                        )}
                      </div>
                    </div>

                    {!msg.recalled && msg.id && (
                      <div className="mt-0.5 flex items-center gap-1 opacity-0 transition-opacity group-hover:opacity-100 focus-within:opacity-100 px-1">
                        <button
                          type="button"
                          onClick={() => {
                            setEditingMessage(null);
                            setReplyTarget(msg);
                            textareaRef.current?.focus();
                          }}
                          title="Trả lời"
                          className="rounded p-1 text-[10px] text-ocean-text/55 hover:bg-white hover:text-ocean-primary"
                        >
                          <CornerUpLeft className="h-3 w-3" />
                        </button>
                        {msg.canEdit && (
                          <button
                            type="button"
                            onClick={() => {
                              setReplyTarget(null);
                              setEditingMessage(msg);
                              setDraftText(msg.content || '');
                              textareaRef.current?.focus();
                            }}
                            title="Chỉnh sửa"
                            className="rounded p-1 text-[10px] text-ocean-text/55 hover:bg-white hover:text-ocean-primary"
                          >
                            <Pencil className="h-3 w-3" />
                          </button>
                        )}
                        {msg.canPin && (
                          <button
                            type="button"
                            onClick={() => handleTogglePin(msg)}
                            title={msg.pinned ? 'Bỏ ghim' : 'Ghim tin nhắn'}
                            className="rounded p-1 text-[10px] text-ocean-text/55 hover:bg-white hover:text-amber-600"
                          >
                            {msg.pinned ? (
                              <PinOff className="h-3 w-3" />
                            ) : (
                              <Pin className="h-3 w-3" />
                            )}
                          </button>
                        )}
                        {msg.canRecall && (
                          <button
                            type="button"
                            onClick={() => handleRecall(msg.id)}
                            title="Thu hồi tin nhắn"
                            className="rounded p-1 text-[10px] text-ocean-text/55 hover:bg-white hover:text-amber-700"
                          >
                            <RotateCcw className="h-3 w-3" />
                          </button>
                        )}
                        {msg.canDelete && (
                          <button
                            type="button"
                            onClick={() => handleDeleteMessage(msg.id)}
                            title="Xóa tin nhắn"
                            className="rounded p-1 text-[10px] text-ocean-text/55 hover:bg-white hover:text-red-600"
                          >
                            <Trash2 className="h-3 w-3" />
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </div>
              </Fragment>
            );
          })
        )}
        <div ref={messagesEndRef} />
      </div>

      {showScrollBottomBtn && (
        <button
          type="button"
          onClick={scrollToBottom}
          className="absolute bottom-20 right-4 z-10 inline-flex items-center gap-1 rounded-full border border-ocean-primary/30 bg-white px-3 py-1.5 text-[11px] font-semibold text-ocean-primary shadow-md hover:bg-ocean-surface"
        >
          <ArrowDown className="h-3.5 w-3.5" />
          {pendingNewCount > 0 ? `${pendingNewCount} tin nhắn mới` : 'Xuống cuối'}
        </button>
      )}
    </>
  );
}

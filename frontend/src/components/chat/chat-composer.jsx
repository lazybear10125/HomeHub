import {
  Ban,
  Check,
  FileText,
  Image as ImageIcon,
  Loader2,
  Paperclip,
  Send,
  X,
} from 'lucide-react';
import { mediaAdapter } from '../../platform';
import { formatFileSize } from '../../utils/chat-helpers';

export function ChatComposer({
  mentionCandidates,
  handleInsertMention,
  composerDisabledReason,
  replyTarget,
  setReplyTarget,
  editingMessage,
  setEditingMessage,
  setDraftText,
  pendingFiles,
  setPendingFiles,
  pendingFilePreviews,
  handleSendMessage,
  fileInputRef,
  imageInputRef,
  handleFilesSelected,
  setErrorBanner,
  textareaRef,
  draftText,
  handleDraftChange,
  activeRoom,
  sending,
}) {
  return (
    <div className="relative shrink-0 border-t border-ocean-border/15 bg-white p-2.5 space-y-2">
      {mentionCandidates.length > 0 && (
        <div className="absolute bottom-full left-2.5 right-2.5 mb-1 max-h-40 overflow-y-auto rounded-xl border border-ocean-border/20 bg-white p-1 shadow-xl">
          {mentionCandidates.map((m) => (
            <button
              key={m.userId}
              type="button"
              onClick={() => handleInsertMention(m)}
              className="flex w-full items-center justify-between rounded-lg px-2.5 py-1.5 text-left text-xs hover:bg-ocean-surface"
            >
              <span className="font-medium text-ocean-text">{m.fullName}</span>
              <span className="text-[11px] text-ocean-primary">@{m.username}</span>
            </button>
          ))}
        </div>
      )}

      {composerDisabledReason ? (
        <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
          <Ban className="h-4 w-4 shrink-0" />
          <span>{composerDisabledReason}</span>
        </div>
      ) : (
        <>
          {replyTarget && (
            <div className="flex items-center justify-between gap-2 rounded-lg border-l-2 border-ocean-primary bg-ocean-surface/70 px-2.5 py-1.5 text-[11px]">
              <div className="min-w-0">
                <div className="font-semibold text-ocean-primary">
                  Đang trả lời {replyTarget.senderName}
                </div>
                <div className="truncate text-ocean-text/75">
                  {replyTarget.content || '[Tệp đính kèm]'}
                </div>
              </div>
              <button
                type="button"
                onClick={() => setReplyTarget(null)}
                className="rounded p-0.5 text-ocean-text/55 hover:text-ocean-text"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          )}

          {editingMessage && (
            <div className="flex items-center justify-between gap-2 rounded-lg border-l-2 border-amber-500 bg-amber-50/80 px-2.5 py-1.5 text-[11px]">
              <div className="min-w-0">
                <div className="font-semibold text-amber-800">Đang chỉnh sửa tin nhắn</div>
                <div className="truncate text-amber-900/75">{editingMessage.content}</div>
              </div>
              <button
                type="button"
                onClick={() => {
                  setEditingMessage(null);
                  setDraftText('');
                }}
                className="rounded p-0.5 text-amber-700 hover:text-amber-950"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          )}

          {pendingFiles.length > 0 && (
            <div className="flex flex-wrap gap-1.5">
              {pendingFiles.map((file, idx) => {
                const previewKey = `${file.name}-${file.size}-${idx}`;
                const thumb = pendingFilePreviews[previewKey];
                return (
                  <div
                    key={previewKey}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-ocean-border/20 bg-ocean-surface/60 px-2 py-1 text-[11px] text-ocean-text"
                  >
                    {thumb ? (
                      <img src={thumb} alt={file.name} className="h-6 w-6 rounded object-cover" />
                    ) : (
                      <FileText className="h-3.5 w-3.5 text-ocean-primary" />
                    )}
                    <span className="max-w-[130px] truncate">{file.name}</span>
                    <span className="text-[10px] text-ocean-text/55">
                      ({formatFileSize(file.size)})
                    </span>
                    <button
                      type="button"
                      onClick={() => setPendingFiles((prev) => prev.filter((_, i) => i !== idx))}
                      className="text-ocean-text/50 hover:text-red-600"
                    >
                      <X className="h-3 w-3" />
                    </button>
                  </div>
                );
              })}
            </div>
          )}

          <form onSubmit={handleSendMessage} className="flex items-end gap-1.5">
            <input
              ref={imageInputRef}
              type="file"
              accept=".jpg,.jpeg,.png,.webp,image/*"
              multiple
              className="hidden"
              onChange={(e) => {
                handleFilesSelected(e.target.files);
                e.target.value = '';
              }}
            />
            <input
              ref={fileInputRef}
              type="file"
              accept=".pdf,.doc,.docx,.xls,.xlsx,.txt,.csv,.jpg,.jpeg,.png,.webp"
              multiple
              className="hidden"
              onChange={(e) => {
                handleFilesSelected(e.target.files);
                e.target.value = '';
              }}
            />

            {!editingMessage && (
              <>
                <button
                  type="button"
                  onClick={async () => {
                    if (mediaAdapter.isNativeMediaSupported()) {
                      try {
                        const picked = await mediaAdapter.captureOrPickSingleImage({
                          preferCamera: false,
                        });
                        if (picked) handleFilesSelected([picked]);
                      } catch (err) {
                        setErrorBanner(
                          err?.message || 'Không thể truy cập Camera hoặc Thư viện ảnh',
                        );
                      }
                      return;
                    }
                    imageInputRef.current?.click();
                  }}
                  title="Đính kèm ảnh"
                  className="shrink-0 rounded-xl p-2 text-ocean-text/65 hover:bg-ocean-surface hover:text-ocean-primary"
                >
                  <ImageIcon className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  title="Đính kèm tài liệu (PDF, Word, Excel...)"
                  className="shrink-0 rounded-xl p-2 text-ocean-text/65 hover:bg-ocean-surface hover:text-ocean-primary"
                >
                  <Paperclip className="h-4 w-4" />
                </button>
              </>
            )}

            <textarea
              ref={textareaRef}
              rows={1}
              value={draftText}
              onChange={(e) => handleDraftChange(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && !e.shiftKey) {
                  e.preventDefault();
                  handleSendMessage();
                }
              }}
              placeholder={
                editingMessage
                  ? 'Nhập nội dung mới...'
                  : `Nhắn tin vào ${activeRoom.name}... (gõ @ để nhắc tên)`
              }
              className="max-h-24 min-h-[36px] flex-1 resize-none rounded-xl border border-ocean-border/25 bg-ocean-surface/35 px-3 py-2 text-xs text-ocean-text placeholder:text-ocean-text/45 focus:border-ocean-primary focus:bg-white focus:outline-none"
            />

            <button
              type="submit"
              disabled={sending || (!draftText.trim() && pendingFiles.length === 0)}
              aria-label={editingMessage ? 'Lưu chỉnh sửa' : 'Gửi tin nhắn'}
              className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-ocean-primary text-white shadow-sm hover:bg-ocean-primary/90 disabled:opacity-45"
            >
              {sending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : editingMessage ? (
                <Check className="h-4 w-4" />
              ) : (
                <Send className="h-4 w-4" />
              )}
            </button>
          </form>
        </>
      )}
    </div>
  );
}

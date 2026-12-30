import { useEffect, useState } from 'react';
import { Check, Loader2, Search, X } from 'lucide-react';
import { chatApi } from '../../../services/endpoints';
import { CHAT_ROLE_BADGES } from '../../../utils/chat-helpers';
import { UserAvatar } from './chat-user-avatar';

export function CreateConversationModal({ open, onClose, onRoomCreated }) {
  const [mode, setMode] = useState('DIRECT'); // 'DIRECT' | 'GROUP'
  const [groupName, setGroupName] = useState('');
  const [groupDescription, setGroupDescription] = useState('');
  const [keyword, setKeyword] = useState('');
  const [users, setUsers] = useState([]);
  const [selectedIds, setSelectedIds] = useState([]);
  const [loadingUsers, setLoadingUsers] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!open) return;
    setError('');
    setSelectedIds([]);
    setGroupName('');
    setGroupDescription('');
    setKeyword('');
  }, [open]);

  useEffect(() => {
    if (!open) return undefined;
    let active = true;
    const timer = setTimeout(() => {
      setLoadingUsers(true);
      chatApi
        .users(keyword.trim() || undefined)
        .then((res) => {
          if (active) setUsers(res || []);
        })
        .catch(() => {
          if (active) setError('Không thể tải danh sách người dùng');
        })
        .finally(() => {
          if (active) setLoadingUsers(false);
        });
    }, 180);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [open, keyword]);

  useEffect(() => {
    if (!open) return undefined;
    const onKeyDown = (e) => {
      if (e.key === 'Escape') onClose?.();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  const toggleSelect = (userId) => {
    setSelectedIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId],
    );
  };

  const handleStartDirect = async (targetUserId) => {
    setSubmitting(true);
    setError('');
    try {
      const room = await chatApi.createDirect(targetUserId);
      onRoomCreated?.(room);
      onClose?.();
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể mở hội thoại riêng');
    } finally {
      setSubmitting(false);
    }
  };

  const handleCreateGroup = async (e) => {
    e.preventDefault();
    if (!groupName.trim()) {
      setError('Vui lòng nhập tên nhóm chat');
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      const room = await chatApi.createGroup({
        name: groupName.trim(),
        description: groupDescription.trim() || null,
        memberUserIds: selectedIds,
      });
      onRoomCreated?.(room);
      onClose?.();
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể tạo nhóm chat');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-[9400] flex items-center justify-center bg-black/45 p-4">
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Tạo hội thoại mới"
        className="w-full max-w-md rounded-2xl bg-white shadow-2xl border border-ocean-border/15 overflow-hidden"
      >
        <div className="flex items-center justify-between border-b border-ocean-border/10 px-4 py-3 bg-ocean-surface/60">
          <h3 className="text-sm font-semibold text-ocean-text">Tạo hội thoại mới</h3>
          <button
            type="button"
            aria-label="Đóng"
            data-hh-modal-close="true"
            onClick={onClose}
            className="rounded-lg p-1 text-ocean-text/60 hover:bg-white hover:text-ocean-text"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="p-4 space-y-3">
          <div className="grid grid-cols-2 gap-2 rounded-xl bg-slate-100 p-1">
            <button
              type="button"
              onClick={() => {
                setMode('DIRECT');
                setError('');
              }}
              className={`rounded-lg py-1.5 text-xs font-medium transition-colors ${
                mode === 'DIRECT' ? 'bg-white text-ocean-primary shadow-sm' : 'text-ocean-text/70'
              }`}
            >
              Chat riêng 1-1
            </button>
            <button
              type="button"
              onClick={() => {
                setMode('GROUP');
                setError('');
              }}
              className={`rounded-lg py-1.5 text-xs font-medium transition-colors ${
                mode === 'GROUP' ? 'bg-white text-ocean-primary shadow-sm' : 'text-ocean-text/70'
              }`}
            >
              Tạo nhóm riêng
            </button>
          </div>

          {error && (
            <div className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
              {error}
            </div>
          )}

          {mode === 'GROUP' && (
            <form id="create-chat-group-form" onSubmit={handleCreateGroup} className="space-y-2">
              <input
                type="text"
                value={groupName}
                onChange={(e) => setGroupName(e.target.value)}
                maxLength={120}
                placeholder="Tên nhóm (VD: Nhóm tennis Tòa A)"
                className="w-full rounded-lg border border-ocean-border/25 px-3 py-2 text-xs focus:border-ocean-primary focus:outline-none"
              />
              <input
                type="text"
                value={groupDescription}
                onChange={(e) => setGroupDescription(e.target.value)}
                maxLength={300}
                placeholder="Mô tả ngắn (không bắt buộc)"
                className="w-full rounded-lg border border-ocean-border/25 px-3 py-2 text-xs focus:border-ocean-primary focus:outline-none"
              />
            </form>
          )}

          <div className="relative">
            <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-ocean-text/45" />
            <input
              type="text"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Tìm cư dân hoặc nhân sự theo tên, username..."
              className="w-full rounded-lg border border-ocean-border/25 pl-8 pr-3 py-2 text-xs focus:border-ocean-primary focus:outline-none"
            />
          </div>

          <div className="max-h-56 overflow-y-auto divide-y divide-ocean-border/10 rounded-lg border border-ocean-border/15">
            {loadingUsers ? (
              <div className="flex items-center justify-center py-6 text-xs text-ocean-text/60">
                <Loader2 className="mr-1.5 h-4 w-4 animate-spin" />
                Đang tải danh sách...
              </div>
            ) : users.length === 0 ? (
              <div className="py-6 text-center text-xs text-ocean-text/60">
                Không tìm thấy người dùng phù hợp
              </div>
            ) : (
              users.map((u) => {
                const roleBadge = CHAT_ROLE_BADGES[u.primaryRole] || null;
                const isSelected = selectedIds.includes(u.userId);
                return (
                  <button
                    key={u.userId}
                    type="button"
                    disabled={submitting}
                    onClick={() =>
                      mode === 'DIRECT' ? handleStartDirect(u.userId) : toggleSelect(u.userId)
                    }
                    className={`flex w-full items-center justify-between px-3 py-2 text-left transition-colors hover:bg-ocean-surface/60 ${
                      isSelected ? 'bg-ocean-primary/5' : ''
                    }`}
                  >
                    <div className="flex min-w-0 items-center gap-2.5">
                      <UserAvatar name={u.fullName} avatarUrl={u.avatarUrl} online={u.online} />
                      <div className="min-w-0">
                        <div className="truncate text-xs font-medium text-ocean-text">
                          {u.fullName}
                        </div>
                        <div className="flex items-center gap-1.5 text-[11px] text-ocean-text/60">
                          <span>@{u.username}</span>
                          {roleBadge && (
                            <span
                              className={`rounded border px-1 py-0 text-[10px] ${roleBadge.className}`}
                            >
                              {roleBadge.label}
                            </span>
                          )}
                        </div>
                      </div>
                    </div>

                    {mode === 'GROUP' ? (
                      <span
                        className={`flex h-5 w-5 items-center justify-center rounded border ${
                          isSelected
                            ? 'border-ocean-primary bg-ocean-primary text-white'
                            : 'border-ocean-border/30 bg-white'
                        }`}
                      >
                        {isSelected && <Check className="h-3.5 w-3.5" />}
                      </span>
                    ) : (
                      <span className="text-[11px] font-medium text-ocean-primary">Nhắn tin</span>
                    )}
                  </button>
                );
              })
            )}
          </div>

          {mode === 'GROUP' && (
            <div className="flex items-center justify-between pt-1">
              <span className="text-[11px] text-ocean-text/65">
                Đã chọn {selectedIds.length} thành viên
              </span>
              <button
                type="submit"
                form="create-chat-group-form"
                disabled={submitting || !groupName.trim()}
                className="inline-flex items-center gap-1.5 rounded-lg bg-ocean-primary px-3.5 py-2 text-xs font-medium text-white hover:bg-ocean-primary/90 disabled:opacity-50"
              >
                {submitting && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Tạo nhóm
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

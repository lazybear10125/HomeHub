import { useCallback, useEffect, useRef, useState } from 'react';
import {
  Ban,
  Camera,
  Check,
  Crown,
  Loader2,
  LogOut,
  Pencil,
  Search,
  Shield,
  ShieldAlert,
  ShieldCheck,
  Trash2,
  UserCheck,
  UserPlus,
  Users,
  X,
} from 'lucide-react';
import { chatApi } from '../../services/endpoints';
import { CHAT_ROLE_BADGES, getInitials } from '../../utils/chat-helpers';

function UserAvatar({ name, avatarUrl, online, sizeClass = 'h-8 w-8 text-[11px]' }) {
  return (
    <div className={`relative shrink-0 ${sizeClass}`}>
      {avatarUrl ? (
        <img
          src={avatarUrl}
          alt={name}
          className="h-full w-full rounded-full object-cover border border-ocean-border/15"
        />
      ) : (
        <div className="flex h-full w-full items-center justify-center rounded-full bg-ocean-primary/15 font-semibold text-ocean-primary">
          {getInitials(name)}
        </div>
      )}
      {typeof online === 'boolean' && (
        <span
          title={online ? 'Đang trực tuyến' : 'Ngoại tuyến'}
          className={`absolute -bottom-0.5 -right-0.5 h-2.5 w-2.5 rounded-full border-2 border-white ${
            online ? 'bg-emerald-500' : 'bg-slate-300'
          }`}
        />
      )}
    </div>
  );
}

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
      <div className="w-full max-w-md rounded-2xl bg-white shadow-2xl border border-ocean-border/15 overflow-hidden">
        <div className="flex items-center justify-between border-b border-ocean-border/10 px-4 py-3 bg-ocean-surface/60">
          <h3 className="text-sm font-semibold text-ocean-text">Tạo hội thoại mới</h3>
          <button
            type="button"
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

export function RoomMembersModal({
  open,
  room,
  currentUserId,
  onClose,
  onMembersChanged,
  onRoomUpdated,
  onLeftRoom,
}) {
  const [members, setMembers] = useState([]);
  const [bannedMembers, setBannedMembers] = useState([]);
  const [loading, setLoading] = useState(false);
  const [searchKeyword, setSearchKeyword] = useState('');
  const [candidateUsers, setCandidateUsers] = useState([]);
  const [showAddPanel, setShowAddPanel] = useState(false);
  const [showEditPanel, setShowEditPanel] = useState(false);
  const [showBannedPanel, setShowBannedPanel] = useState(false);
  const [editName, setEditName] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState('');
  const avatarInputRef = useRef(null);

  const loadMembers = useCallback(async () => {
    if (!room?.id) return;
    setLoading(true);
    setError('');
    try {
      const list = await chatApi.members(room.id);
      setMembers(list || []);
      if (room.canManageMembers) {
        const banned = await chatApi.bannedMembers(room.id).catch(() => []);
        setBannedMembers(banned || []);
      } else {
        setBannedMembers([]);
      }
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể tải danh sách thành viên');
    } finally {
      setLoading(false);
    }
  }, [room?.id, room?.canManageMembers]);

  useEffect(() => {
    if (!open || !room?.id) return;
    setShowAddPanel(false);
    setShowEditPanel(false);
    setShowBannedPanel(false);
    setSearchKeyword('');
    setEditName(room.name || '');
    setEditDescription(room.description || '');
    loadMembers();
  }, [open, room?.id, room?.name, room?.description, loadMembers]);

  useEffect(() => {
    if (!open || !showAddPanel) return undefined;
    let active = true;
    const timer = setTimeout(() => {
      chatApi
        .users(searchKeyword.trim() || undefined)
        .then((res) => {
          if (!active) return;
          const existingIds = new Set(members.map((m) => m.userId));
          setCandidateUsers((res || []).filter((u) => !existingIds.has(u.userId)));
        })
        .catch(() => {});
    }, 180);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [open, showAddPanel, searchKeyword, members]);

  if (!open || !room) return null;

  const isOwner = room.myRole === 'OWNER';

  const handleSaveRoomInfo = async (e) => {
    e.preventDefault();
    if (!editName.trim()) {
      setError('Tên nhóm không được để trống');
      return;
    }
    setBusyId('edit-room');
    setError('');
    try {
      const updated = await chatApi.updateRoom(room.id, {
        name: editName.trim(),
        description: editDescription.trim() || null,
      });
      onRoomUpdated?.(updated);
      setShowEditPanel(false);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể cập nhật thông tin nhóm');
    } finally {
      setBusyId(null);
    }
  };

  const handleAvatarSelected = async (file) => {
    if (!file) return;
    setBusyId('avatar');
    setError('');
    try {
      const updated = await chatApi.updateRoomAvatar(room.id, file);
      onRoomUpdated?.(updated);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể cập nhật ảnh đại diện nhóm');
    } finally {
      setBusyId(null);
    }
  };

  const handleAddMember = async (userId) => {
    setBusyId(userId);
    setError('');
    try {
      const updated = await chatApi.addMembers(room.id, [userId]);
      setMembers(updated || []);
      onMembersChanged?.(room.id);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể thêm thành viên');
    } finally {
      setBusyId(null);
    }
  };

  const handleUpdateRole = async (userId, memberRole) => {
    setBusyId(`role-${userId}`);
    setError('');
    try {
      const updated = await chatApi.updateMemberRole(room.id, userId, memberRole);
      setMembers(updated || []);
      onMembersChanged?.(room.id);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể cập nhật quyền thành viên');
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleRestrict = async (member) => {
    setBusyId(`restrict-${member.userId}`);
    setError('');
    try {
      if (member.restricted) {
        await chatApi.unrestrictMember(room.id, member.userId);
      } else {
        await chatApi.restrictMember(room.id, member.userId, 'Vi phạm quy định trao đổi');
      }
      await loadMembers();
      onMembersChanged?.(room.id);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể cập nhật hạn chế thành viên');
    } finally {
      setBusyId(null);
    }
  };

  const handleRemoveMember = async (userId) => {
    setBusyId(userId);
    setError('');
    try {
      await chatApi.removeMember(room.id, userId);
      await loadMembers();
      onMembersChanged?.(room.id);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể xóa thành viên');
    } finally {
      setBusyId(null);
    }
  };

  const handleBanMember = async (userId) => {
    setBusyId(`ban-${userId}`);
    setError('');
    try {
      await chatApi.banMember(room.id, userId, 'Vi phạm quy tắc nhóm');
      await loadMembers();
      onMembersChanged?.(room.id);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể chặn thành viên khỏi nhóm');
    } finally {
      setBusyId(null);
    }
  };

  const handleUnbanMember = async (userId) => {
    setBusyId(`unban-${userId}`);
    setError('');
    try {
      await chatApi.unbanMember(room.id, userId);
      await loadMembers();
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể gỡ chặn thành viên');
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleBlockDirect = async () => {
    if (!room.otherUser?.userId) return;
    setBusyId('block-direct');
    setError('');
    try {
      if (room.blockedByMe) {
        await chatApi.unblockUser(room.otherUser.userId);
      } else {
        await chatApi.blockUser(room.otherUser.userId);
      }
      const updatedRoom = await chatApi.room(room.id);
      onRoomUpdated?.(updatedRoom);
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể cập nhật trạng thái chặn');
    } finally {
      setBusyId(null);
    }
  };

  const handleLeave = async () => {
    setBusyId('leave');
    setError('');
    try {
      await chatApi.leaveGroup(room.id);
      onLeftRoom?.(room.id);
      onClose?.();
    } catch (err) {
      setError(err?.response?.data?.message || 'Không thể rời khỏi nhóm');
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="fixed inset-0 z-[9400] flex items-center justify-center bg-black/45 p-4">
      <div className="w-full max-w-lg rounded-2xl bg-white shadow-2xl border border-ocean-border/15 overflow-hidden">
        <div className="flex items-center justify-between border-b border-ocean-border/10 px-4 py-3 bg-ocean-surface/60">
          <div className="flex min-w-0 items-center gap-2.5">
            {room.avatarUrl ? (
              <img
                src={room.avatarUrl}
                alt={room.name}
                className="h-9 w-9 shrink-0 rounded-full object-cover border border-ocean-border/20"
              />
            ) : null}
            <div className="min-w-0">
              <h3 className="truncate text-sm font-semibold text-ocean-text">{room.name}</h3>
              <p className="text-[11px] text-ocean-text/65">
                {members.length || room.memberCount} thành viên
                {room.systemDefault ? ' • Quản lý tự động theo căn hộ & vai trò' : ''}
              </p>
            </div>
          </div>
          <button
            type="button"
            data-hh-modal-close="true"
            onClick={onClose}
            className="rounded-lg p-1 text-ocean-text/60 hover:bg-white hover:text-ocean-text"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="p-4 space-y-3 max-h-[80vh] overflow-y-auto">
          {error && (
            <div className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
              {error}
            </div>
          )}

          {/* Action toolbar */}
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-1.5">
              {room.canEditRoom && (
                <>
                  <button
                    type="button"
                    onClick={() => setShowEditPanel((v) => !v)}
                    className="inline-flex items-center gap-1 rounded-lg border border-ocean-border/25 bg-white px-2.5 py-1.5 text-xs font-medium text-ocean-text hover:bg-ocean-surface"
                  >
                    <Pencil className="h-3.5 w-3.5" />
                    Đổi tên nhóm
                  </button>
                  <input
                    ref={avatarInputRef}
                    type="file"
                    accept=".jpg,.jpeg,.png,.webp,image/*"
                    className="hidden"
                    onChange={(e) => {
                      handleAvatarSelected(e.target.files?.[0]);
                      e.target.value = '';
                    }}
                  />
                  <button
                    type="button"
                    disabled={busyId === 'avatar'}
                    onClick={() => avatarInputRef.current?.click()}
                    className="inline-flex items-center gap-1 rounded-lg border border-ocean-border/25 bg-white px-2.5 py-1.5 text-xs font-medium text-ocean-text hover:bg-ocean-surface disabled:opacity-50"
                  >
                    <Camera className="h-3.5 w-3.5" />
                    {busyId === 'avatar' ? 'Đang tải...' : 'Đổi ảnh'}
                  </button>
                </>
              )}

              {room.canManageMembers && (
                <button
                  type="button"
                  onClick={() => setShowAddPanel((v) => !v)}
                  className="inline-flex items-center gap-1 rounded-lg border border-ocean-primary/30 bg-ocean-primary/5 px-2.5 py-1.5 text-xs font-medium text-ocean-primary hover:bg-ocean-primary/10"
                >
                  <UserPlus className="h-3.5 w-3.5" />
                  {showAddPanel ? 'Ẩn thêm' : 'Thêm thành viên'}
                </button>
              )}

              {room.canManageMembers && bannedMembers.length > 0 && (
                <button
                  type="button"
                  onClick={() => setShowBannedPanel((v) => !v)}
                  className="inline-flex items-center gap-1 rounded-lg border border-amber-200 bg-amber-50 px-2.5 py-1.5 text-xs font-medium text-amber-800 hover:bg-amber-100"
                >
                  <Ban className="h-3.5 w-3.5" />
                  Đã chặn ({bannedMembers.length})
                </button>
              )}
            </div>

            <div className="flex items-center gap-1.5">
              {room.roomType === 'DIRECT' && room.otherUser && (
                <button
                  type="button"
                  disabled={busyId === 'block-direct'}
                  onClick={handleToggleBlockDirect}
                  className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs font-medium ${
                    room.blockedByMe
                      ? 'border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                      : 'border-red-200 text-red-600 hover:bg-red-50'
                  }`}
                >
                  <Ban className="h-3.5 w-3.5" />
                  {room.blockedByMe ? 'Bỏ chặn người dùng' : 'Chặn người dùng'}
                </button>
              )}

              {room.canLeave && (
                <button
                  type="button"
                  disabled={busyId === 'leave'}
                  onClick={handleLeave}
                  className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-2.5 py-1.5 text-xs font-medium text-red-600 hover:bg-red-50"
                >
                  <LogOut className="h-3.5 w-3.5" />
                  Rời nhóm
                </button>
              )}
            </div>
          </div>

          {showEditPanel && room.canEditRoom && (
            <form
              onSubmit={handleSaveRoomInfo}
              className="rounded-xl border border-ocean-border/20 bg-ocean-surface/40 p-3 space-y-2"
            >
              <input
                type="text"
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
                maxLength={120}
                placeholder="Tên nhóm chat"
                className="w-full rounded-lg border border-ocean-border/25 bg-white px-3 py-1.5 text-xs focus:border-ocean-primary focus:outline-none"
              />
              <input
                type="text"
                value={editDescription}
                onChange={(e) => setEditDescription(e.target.value)}
                maxLength={300}
                placeholder="Mô tả nhóm"
                className="w-full rounded-lg border border-ocean-border/25 bg-white px-3 py-1.5 text-xs focus:border-ocean-primary focus:outline-none"
              />
              <div className="flex justify-end gap-1.5">
                <button
                  type="button"
                  onClick={() => setShowEditPanel(false)}
                  className="rounded-lg border border-ocean-border/20 bg-white px-2.5 py-1 text-xs text-ocean-text/75"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={busyId === 'edit-room'}
                  className="rounded-lg bg-ocean-primary px-3 py-1 text-xs font-medium text-white hover:bg-ocean-primary/90 disabled:opacity-50"
                >
                  Lưu thay đổi
                </button>
              </div>
            </form>
          )}

          {showAddPanel && room.canManageMembers && (
            <div className="rounded-xl border border-ocean-border/20 bg-ocean-surface/40 p-2.5 space-y-2">
              <div className="relative">
                <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-ocean-text/45" />
                <input
                  type="text"
                  value={searchKeyword}
                  onChange={(e) => setSearchKeyword(e.target.value)}
                  placeholder="Tìm người dùng để mời vào nhóm..."
                  className="w-full rounded-lg border border-ocean-border/25 bg-white pl-8 pr-3 py-1.5 text-xs focus:border-ocean-primary focus:outline-none"
                />
              </div>
              <div className="max-h-36 overflow-y-auto divide-y divide-ocean-border/10">
                {candidateUsers.length === 0 ? (
                  <div className="py-3 text-center text-[11px] text-ocean-text/60">
                    Không có người dùng nào khác
                  </div>
                ) : (
                  candidateUsers.map((u) => (
                    <div key={u.userId} className="flex items-center justify-between py-1.5 px-1">
                      <div className="min-w-0">
                        <div className="truncate text-xs font-medium text-ocean-text">
                          {u.fullName}
                        </div>
                        <div className="text-[10px] text-ocean-text/60">@{u.username}</div>
                      </div>
                      <button
                        type="button"
                        disabled={busyId === u.userId}
                        onClick={() => handleAddMember(u.userId)}
                        className="rounded-md bg-ocean-primary px-2 py-1 text-[11px] font-medium text-white hover:bg-ocean-primary/90 disabled:opacity-50"
                      >
                        Mời vào
                      </button>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}

          {showBannedPanel && bannedMembers.length > 0 && (
            <div className="rounded-xl border border-amber-200 bg-amber-50/50 p-2.5 space-y-1.5">
              <div className="text-[11px] font-semibold text-amber-800">
                Thành viên đang bị chặn khỏi nhóm
              </div>
              {bannedMembers.map((bm) => (
                <div
                  key={bm.userId}
                  className="flex items-center justify-between rounded-lg bg-white px-2.5 py-1.5 text-xs"
                >
                  <div>
                    <span className="font-medium text-ocean-text">{bm.fullName}</span>
                    {bm.restrictedReason && (
                      <span className="ml-1.5 text-[10px] text-ocean-text/60">
                        ({bm.restrictedReason})
                      </span>
                    )}
                  </div>
                  <button
                    type="button"
                    disabled={busyId === `unban-${bm.userId}`}
                    onClick={() => handleUnbanMember(bm.userId)}
                    className="rounded border border-emerald-200 bg-emerald-50 px-2 py-0.5 text-[11px] font-medium text-emerald-700 hover:bg-emerald-100"
                  >
                    Gỡ chặn
                  </button>
                </div>
              ))}
            </div>
          )}

          <div className="max-h-64 overflow-y-auto divide-y divide-ocean-border/10 rounded-lg border border-ocean-border/15">
            {loading ? (
              <div className="flex items-center justify-center py-6 text-xs text-ocean-text/60">
                <Loader2 className="mr-1.5 h-4 w-4 animate-spin" />
                Đang tải thành viên...
              </div>
            ) : (
              members.map((m) => {
                const roleBadge = CHAT_ROLE_BADGES[m.primaryRole];
                const isSelf = m.userId === currentUserId;
                const canRemoveThis =
                  room.canManageMembers &&
                  !isSelf &&
                  m.memberRole !== 'OWNER' &&
                  !(room.myRole === 'ADMIN' && m.memberRole === 'ADMIN');
                const canChangeRole = room.roomType === 'CUSTOM_GROUP' && isOwner && !isSelf;
                const canRestrictThis =
                  room.canModerate &&
                  !isSelf &&
                  m.memberRole !== 'OWNER' &&
                  !(
                    room.systemDefault &&
                    (m.primaryRole === 'ADMIN' || m.primaryRole === 'MANAGER')
                  );

                return (
                  <div key={m.userId} className="flex items-center justify-between gap-2 px-3 py-2">
                    <div className="flex min-w-0 items-center gap-2.5">
                      <UserAvatar name={m.fullName} avatarUrl={m.avatarUrl} online={m.online} />
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-1">
                          <span className="truncate text-xs font-medium text-ocean-text">
                            {m.fullName} {isSelf ? '(Bạn)' : ''}
                          </span>
                          {(m.memberRole === 'OWNER' || m.memberRole === 'ADMIN') && (
                            <span
                              title="Quản trị nhóm"
                              className="inline-flex items-center gap-0.5 rounded bg-amber-50 px-1 py-0.5 text-[9px] font-semibold text-amber-700"
                            >
                              {m.memberRole === 'OWNER' ? (
                                <Crown className="h-2.5 w-2.5" />
                              ) : (
                                <Shield className="h-2.5 w-2.5" />
                              )}
                              {m.memberRole === 'OWNER' ? 'Trưởng nhóm' : 'QTV'}
                            </span>
                          )}
                          {m.restricted && (
                            <span className="rounded bg-red-50 px-1 py-0.5 text-[9px] font-semibold text-red-700">
                              Hạn chế gửi
                            </span>
                          )}
                        </div>
                        <div className="flex items-center gap-1.5 text-[10px] text-ocean-text/60">
                          <span>@{m.username}</span>
                          {roleBadge && (
                            <span
                              className={`rounded border px-1 text-[9px] ${roleBadge.className}`}
                            >
                              {roleBadge.label}
                            </span>
                          )}
                        </div>
                      </div>
                    </div>

                    <div className="flex shrink-0 items-center gap-1">
                      {canChangeRole && (
                        <>
                          <button
                            type="button"
                            disabled={busyId === `role-${m.userId}`}
                            onClick={() =>
                              handleUpdateRole(
                                m.userId,
                                m.memberRole === 'ADMIN' ? 'MEMBER' : 'ADMIN',
                              )
                            }
                            title={
                              m.memberRole === 'ADMIN'
                                ? 'Hạ xuống thành viên'
                                : 'Thăng làm quản trị viên nhóm'
                            }
                            className="rounded p-1 text-ocean-text/55 hover:bg-ocean-surface hover:text-ocean-primary"
                          >
                            <ShieldCheck className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={busyId === `role-${m.userId}`}
                            onClick={() => handleUpdateRole(m.userId, 'OWNER')}
                            title="Chuyển quyền Trưởng nhóm"
                            className="rounded p-1 text-ocean-text/55 hover:bg-amber-50 hover:text-amber-700"
                          >
                            <Crown className="h-3.5 w-3.5" />
                          </button>
                        </>
                      )}

                      {canRestrictThis && (
                        <button
                          type="button"
                          disabled={busyId === `restrict-${m.userId}`}
                          onClick={() => handleToggleRestrict(m)}
                          title={
                            m.restricted
                              ? 'Khôi phục quyền gửi tin nhắn'
                              : 'Hạn chế gửi tin nhắn (xử lý vi phạm)'
                          }
                          className={`rounded p-1 ${
                            m.restricted
                              ? 'text-emerald-600 hover:bg-emerald-50'
                              : 'text-amber-600 hover:bg-amber-50'
                          }`}
                        >
                          {m.restricted ? (
                            <UserCheck className="h-3.5 w-3.5" />
                          ) : (
                            <ShieldAlert className="h-3.5 w-3.5" />
                          )}
                        </button>
                      )}

                      {canRemoveThis && (
                        <>
                          <button
                            type="button"
                            disabled={busyId === `ban-${m.userId}`}
                            onClick={() => handleBanMember(m.userId)}
                            title="Chặn khỏi nhóm"
                            className="rounded p-1 text-ocean-text/45 hover:bg-red-50 hover:text-red-600"
                          >
                            <Ban className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={busyId === m.userId}
                            onClick={() => handleRemoveMember(m.userId)}
                            title="Xóa khỏi nhóm"
                            className="rounded p-1 text-ocean-text/45 hover:bg-red-50 hover:text-red-600"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                );
              })
            )}
          </div>

          <div className="flex items-center justify-end text-[11px] text-ocean-text/55">
            <Users className="mr-1 h-3.5 w-3.5" />
            HomeHub Realtime Chat
          </div>
        </div>
      </div>
    </div>
  );
}

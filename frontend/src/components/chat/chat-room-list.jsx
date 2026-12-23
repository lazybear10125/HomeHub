import {
  BellOff,
  Building2,
  Layers,
  Lock,
  MailWarning,
  Shield,
  Wrench,
} from 'lucide-react';
import { formatChatTime, getInitials } from '../../utils/chat-helpers';

export function RoomIcon({ room }) {
  if (room.roomType === 'DIRECT') {
    const isOnline = room.otherUser?.online;
    return (
      <div className="relative h-9 w-9 shrink-0">
        {room.avatarUrl || room.otherUser?.avatarUrl ? (
          <img
            src={room.avatarUrl || room.otherUser?.avatarUrl}
            alt={room.name}
            className="h-9 w-9 rounded-full object-cover border border-ocean-border/15"
          />
        ) : (
          <div className="flex h-9 w-9 items-center justify-center rounded-full bg-ocean-primary/15 text-xs font-semibold text-ocean-primary">
            {getInitials(room.otherUser?.fullName || room.name)}
          </div>
        )}
        <span
          title={isOnline ? 'Đang trực tuyến' : 'Ngoại tuyến'}
          className={`absolute -bottom-0.5 -right-0.5 h-2.5 w-2.5 rounded-full border-2 border-white ${
            isOnline ? 'bg-emerald-500' : 'bg-slate-300'
          }`}
        />
      </div>
    );
  }

  if (room.avatarUrl) {
    return (
      <img
        src={room.avatarUrl}
        alt={room.name}
        className="h-9 w-9 shrink-0 rounded-xl object-cover border border-ocean-border/15"
      />
    );
  }

  const baseClass =
    'flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border';
  switch (room.roomType) {
    case 'COMMUNITY':
      return (
        <div
          className={`${baseClass} border-ocean-primary/20 bg-ocean-primary/10 text-ocean-primary`}
        >
          <Building2 className="h-4 w-4" />
        </div>
      );
    case 'INTERNAL_MANAGEMENT':
      return (
        <div
          className={`${baseClass} border-amber-200 bg-amber-50 text-amber-700`}
        >
          <Shield className="h-4 w-4" />
        </div>
      );
    case 'INTERNAL_TECHNICIAN':
      return (
        <div
          className={`${baseClass} border-emerald-200 bg-emerald-50 text-emerald-700`}
        >
          <Wrench className="h-4 w-4" />
        </div>
      );
    case 'FLOOR':
      return (
        <div className={`${baseClass} border-sky-200 bg-sky-50 text-sky-700`}>
          <Layers className="h-4 w-4" />
        </div>
      );
    default:
      return (
        <div
          className={`${baseClass} border-slate-200 bg-slate-100 text-slate-700`}
        >
          <Lock className="h-4 w-4" />
        </div>
      );
  }
}

export function RoomGroupSection({
  title,
  rooms,
  activeRoomId,
  onSelect,
  onMarkUnread,
}) {
  return (
    <div>
      <div className="mb-1 px-2 text-[10px] font-semibold uppercase tracking-wider text-ocean-text/55">
        {title}
      </div>
      <div className="space-y-0.5">
        {rooms.map((room) => (
          <RoomListItem
            key={room.id}
            room={room}
            active={Number(room.id) === Number(activeRoomId)}
            onClick={() => onSelect(room.id)}
            onMarkUnread={onMarkUnread}
          />
        ))}
      </div>
    </div>
  );
}

export function RoomListItem({ room, active, onClick, onMarkUnread }) {
  const unread = Number(room.unreadCount || 0);
  return (
    <div
      className={`group flex w-full items-center gap-2 rounded-xl px-2 py-2 transition-colors ${
        active
          ? 'bg-ocean-primary/10 text-ocean-primary'
          : 'text-ocean-text hover:bg-ocean-surface/70'
      }`}
    >
      <button
        type="button"
        onClick={onClick}
        className="flex min-w-0 flex-1 items-center gap-2.5 text-left"
      >
        <RoomIcon room={room} />
        <div className="min-w-0 flex-1">
          <div className="flex items-center justify-between gap-1">
            <div className="flex min-w-0 items-center gap-1">
              <span className="truncate text-xs font-semibold">
                {room.name}
              </span>
              {room.muted && (
                <BellOff
                  className="h-3 w-3 shrink-0 text-ocean-text/40"
                  title="Đã tắt thông báo"
                />
              )}
            </div>
            {room.lastMessageAt && (
              <span className="shrink-0 text-[10px] text-ocean-text/50">
                {formatChatTime(room.lastMessageAt)}
              </span>
            )}
          </div>
          <div className="mt-0.5 flex items-center justify-between gap-1.5">
            <span className="truncate text-[11px] text-ocean-text/60">
              {room.lastMessagePreview ||
                room.description ||
                `${room.memberCount} thành viên`}
            </span>
            {unread > 0 && (
              <span className="flex h-4 min-w-[16px] shrink-0 items-center justify-center rounded-full bg-semantic-danger px-1 text-[10px] font-bold text-white">
                {unread > 99 ? '99+' : unread}
              </span>
            )}
          </div>
        </div>
      </button>

      {unread === 0 && room.lastMessageId && (
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            onMarkUnread?.(room);
          }}
          title="Đánh dấu chưa đọc"
          className="hidden shrink-0 rounded p-1 text-ocean-text/45 hover:bg-white hover:text-ocean-primary group-hover:inline-flex"
        >
          <MailWarning className="h-3 w-3" />
        </button>
      )}
    </div>
  );
}

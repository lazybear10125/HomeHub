import { getInitials } from '../../../utils/chat-helpers';

export function UserAvatar({ name, avatarUrl, online, sizeClass = 'h-8 w-8 text-[11px]' }) {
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

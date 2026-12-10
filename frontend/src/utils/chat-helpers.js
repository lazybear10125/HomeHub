export const CHAT_ROLE_BADGES = {
  ADMIN: {
    label: "Quản trị",
    className: "bg-ocean-primary/10 text-ocean-primary border-ocean-primary/20",
  },
  MANAGER: {
    label: "Ban quản lý",
    className: "bg-sky-50 text-sky-700 border-sky-200",
  },
  ACCOUNTANT: {
    label: "Kế toán",
    className: "bg-amber-50 text-amber-700 border-amber-200",
  },
  TECHNICIAN: {
    label: "Kỹ thuật",
    className: "bg-emerald-50 text-emerald-700 border-emerald-200",
  },
  RESIDENT: {
    label: "Cư dân",
    className: "bg-slate-100 text-slate-600 border-slate-200",
  },
};

export const CHAT_FILTER_OPTIONS = [
  { key: "ALL", label: "Tất cả" },
  { key: "COMMUNITY", label: "Chung cư" },
  { key: "FLOOR", label: "Nhóm tầng" },
  { key: "CUSTOM_GROUP", label: "Nhóm riêng" },
  { key: "DIRECT", label: "Cá nhân" },
  { key: "UNREAD", label: "Chưa đọc" },
];
export const CHAT_ROOM_TYPE_LABELS = {
  COMMUNITY: "Cộng đồng",
  FLOOR: "Theo tầng",
  INTERNAL_MANAGEMENT: "Nội bộ BQL",
  INTERNAL_TECHNICIAN: "Kỹ thuật",
  DIRECT: "Cá nhân",
  CUSTOM_GROUP: "Nhóm riêng",
};

export const CHAT_MAX_ATTACHMENTS = 5;
export const CHAT_MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
export const CHAT_ALLOWED_IMAGE_EXTS = [".jpg", ".jpeg", ".png", ".webp"];
export const CHAT_ALLOWED_FILE_EXTS = [
  ".jpg",
  ".jpeg",
  ".png",
  ".webp",
  ".pdf",
  ".txt",
  ".csv",
  ".doc",
  ".docx",
  ".xls",
  ".xlsx",
];

function getSessionKey(userId) {
  return `homehub:chat:v1:${userId || "guest"}`;
}

export function loadChatSessionState(userId) {
  if (typeof window === "undefined" || !userId) {
    return null;
  }
  try {
    const raw = window.sessionStorage.getItem(getSessionKey(userId));
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function saveChatSessionState(userId, nextState) {
  if (typeof window === "undefined" || !userId) {
    return;
  }
  try {
    window.sessionStorage.setItem(
      getSessionKey(userId),
      JSON.stringify(nextState),
    );
  } catch {
    // Ignore storage quota errors
  }
}

export function clearChatSessionState(userId) {
  if (typeof window === "undefined") {
    return;
  }
  try {
    if (userId) {
      window.sessionStorage.removeItem(getSessionKey(userId));
    }
    const keys = [];
    for (let i = 0; i < window.sessionStorage.length; i += 1) {
      const key = window.sessionStorage.key(i);
      if (key && key.startsWith("homehub:chat:")) {
        keys.push(key);
      }
    }
    keys.forEach((k) => window.sessionStorage.removeItem(k));
  } catch {
    // Ignore storage errors
  }
}

export function generateClientMessageId() {
  if (
    typeof crypto !== "undefined" &&
    typeof crypto.randomUUID === "function"
  ) {
    return crypto.randomUUID();
  }
  return `msg_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
}

export function getInitials(name) {
  const parts = String(name || "")
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (parts.length === 0) return "U";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export function formatChatTime(iso) {
  if (!iso) return "";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  const now = new Date();
  const sameDay =
    d.getFullYear() === now.getFullYear() &&
    d.getMonth() === now.getMonth() &&
    d.getDate() === now.getDate();

  const time = d.toLocaleTimeString("vi-VN", {
    hour: "2-digit",
    minute: "2-digit",
  });
  if (sameDay) return time;
  const date = d.toLocaleDateString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
  });
  return `${date} ${time}`;
}

export function isSameCalendarDay(isoA, isoB) {
  if (!isoA || !isoB) return false;
  const a = new Date(isoA);
  const b = new Date(isoB);
  if (Number.isNaN(a.getTime()) || Number.isNaN(b.getTime())) return false;
  return (
    a.getFullYear() === b.getFullYear() &&
    a.getMonth() === b.getMonth() &&
    a.getDate() === b.getDate()
  );
}

export function formatChatDateDivider(iso) {
  if (!iso) return "";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  const now = new Date();
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);

  if (
    d.getFullYear() === now.getFullYear() &&
    d.getMonth() === now.getMonth() &&
    d.getDate() === now.getDate()
  ) {
    return "Hôm nay";
  }
  if (
    d.getFullYear() === yesterday.getFullYear() &&
    d.getMonth() === yesterday.getMonth() &&
    d.getDate() === yesterday.getDate()
  ) {
    return "Hôm qua";
  }
  return d.toLocaleDateString("vi-VN", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  });
}

export function formatFileSize(bytes) {
  const num = Number(bytes || 0);
  if (num < 1024) return `${num} B`;
  if (num < 1024 * 1024) return `${(num / 1024).toFixed(1)} KB`;
  return `${(num / (1024 * 1024)).toFixed(1)} MB`;
}

export function getFileExtensionBadge(fileName, contentType) {
  const name = String(fileName || "");
  const idx = name.lastIndexOf(".");
  if (idx >= 0 && idx < name.length - 1) {
    return name
      .slice(idx + 1)
      .toUpperCase()
      .slice(0, 6);
  }
  if (contentType && contentType.includes("pdf")) return "PDF";
  if (contentType && contentType.startsWith("image/")) return "IMG";
  return "FILE";
}

export function validateChatUploadFile(file) {
  if (!file) return "Tệp không hợp lệ";
  const name = String(file.name || "").toLowerCase();
  const dotIdx = name.lastIndexOf(".");
  const ext = dotIdx >= 0 ? name.slice(dotIdx) : "";
  if (!CHAT_ALLOWED_FILE_EXTS.includes(ext)) {
    return `Định dạng "${ext || "không rõ"}" chưa được hỗ trợ (hỗ trợ ảnh JPG/PNG/WEBP, PDF, DOC/X, XLS/X, TXT, CSV)`;
  }
  if (file.size > CHAT_MAX_FILE_SIZE_BYTES) {
    return `Tệp "${file.name}" vượt quá giới hạn tối đa 5MB`;
  }
  return null;
}

export function filterChatRooms(
  rooms = [],
  { filter = "ALL", search = "" } = {},
) {
  const q = String(search || "")
    .trim()
    .toLowerCase();
  return (rooms || []).filter((r) => {
    if (filter === "UNREAD" && Number(r.unreadCount || 0) <= 0) {
      return false;
    }
    if (filter === "COMMUNITY" && r.roomType !== "COMMUNITY") {
      return false;
    }
    if (filter === "FLOOR" && r.roomType !== "FLOOR") {
      return false;
    }
    if (filter === "CUSTOM_GROUP" && r.roomType !== "CUSTOM_GROUP") {
      return false;
    }
    if (filter === "DIRECT" && r.roomType !== "DIRECT") {
      return false;
    }
    if (!q) return true;
    return (
      (r.name || "").toLowerCase().includes(q) ||
      (r.otherUser?.username || "").toLowerCase().includes(q) ||
      (r.otherUser?.fullName || "").toLowerCase().includes(q) ||
      (r.lastMessagePreview || "").toLowerCase().includes(q)
    );
  });
}

export function getRoomGroupCategory(roomType) {
  switch (roomType) {
    case "COMMUNITY":
    case "INTERNAL_MANAGEMENT":
    case "INTERNAL_TECHNICIAN":
      return "CORE";
    case "FLOOR":
      return "FLOOR";
    case "DIRECT":
    case "CUSTOM_GROUP":
      return "CONVERSATION";
    default:
      return "OTHER";
  }
}

export function getRoomTypeShortLabel(roomType) {
  switch (roomType) {
    case "COMMUNITY":
      return "Cộng đồng";
    case "FLOOR":
      return "Theo tầng";
    case "INTERNAL_MANAGEMENT":
      return "Nội bộ BQL";
    case "INTERNAL_TECHNICIAN":
      return "Kỹ thuật";
    case "DIRECT":
      return "Cá nhân";
    case "CUSTOM_GROUP":
      return "Nhóm riêng";
    default:
      return "Nhóm chat";
  }
}

export const READING_STATUS_META = {
  NOT_RECORDED: { label: 'Chưa ghi', variant: 'neutral' },
  RECORDED: { label: 'Đã ghi', variant: 'info' },
  PENDING_CONFIRMATION: { label: 'Chờ xác nhận', variant: 'warning' },
  CONFIRMED: { label: 'Đã xác nhận', variant: 'success' },
  ANOMALY: { label: 'Bất thường', variant: 'danger' },
  BILLED: { label: 'Đã tính phí', variant: 'primary' },
};

export const PERIOD_STATUS_META = {
  OPEN: { label: 'Đang mở', variant: 'success' },
  LOCKED: { label: 'Đã khóa', variant: 'warning' },
  CLOSED: { label: 'Đã đóng', variant: 'neutral' },
};

export const UTILITY_PAGE_SIZE = 10;

export function paginateRows(items = [], page = 0, pageSize = UTILITY_PAGE_SIZE) {
  const list = Array.isArray(items) ? items : [];
  const totalElements = list.length;
  const totalPages = Math.max(1, Math.ceil(totalElements / pageSize));
  const safePage = Math.min(Math.max(0, Number(page) || 0), totalPages - 1);
  const start = safePage * pageSize;
  return {
    page: safePage,
    totalPages,
    totalElements,
    items: list.slice(start, start + pageSize),
  };
}

export function parseBreakdownJson(rawJson) {
  if (!rawJson) return null;
  try {
    return typeof rawJson === 'string' ? JSON.parse(rawJson) : rawJson;
  } catch {
    return null;
  }
}

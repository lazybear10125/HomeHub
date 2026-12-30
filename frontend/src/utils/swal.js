import Swal from 'sweetalert2';
import { extractApiError } from './formatters';

let lastNotificationKey = '';
let lastNotificationAt = 0;
const DEDUPE_WINDOW_MS = 800;

function isDuplicateNotification(key) {
  const now = Date.now();
  if (key === lastNotificationKey && now - lastNotificationAt < DEDUPE_WINDOW_MS) {
    return true;
  }
  lastNotificationKey = key;
  lastNotificationAt = now;
  return false;
}

const BASE_POPUP_CLASSES = {
  popup: 'bc-swal-popup',
  title: 'bc-swal-title',
  htmlContainer: 'bc-swal-html',
  confirmButton: 'bc-swal-confirm',
  cancelButton: 'bc-swal-cancel',
};

const toastMixin = Swal.mixin({
  toast: true,
  position: 'top-end',
  showConfirmButton: false,
  timer: 3200,
  timerProgressBar: true,
  buttonsStyling: false,
  customClass: {
    popup: 'bc-swal-toast',
    title: 'bc-swal-toast-title',
    timerProgressBar: 'bc-swal-progress',
  },
  didOpen: (toastEl) => {
    toastEl.onmouseenter = Swal.stopTimer;
    toastEl.onmouseleave = Swal.resumeTimer;
  },
});

export function mapAuthApiError(error, fallback = 'Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau.') {
  if (!error?.response) {
    return 'Không thể kết nối đến máy chủ. Vui lòng kiểm tra kết nối mạng và thử lại.';
  }
  return extractApiError(error, fallback);
}

export const authAlert = {
  success({ title, text, confirmButtonText = 'Tiếp tục' }) {
    const key = `alert:success:${title}:${text || ''}`;
    if (isDuplicateNotification(key)) return Promise.resolve();
    return Swal.fire({
      icon: 'success',
      iconColor: '#16A34A',
      title,
      text,
      confirmButtonText,
      showCancelButton: false,
      buttonsStyling: false,
      customClass: BASE_POPUP_CLASSES,
    });
  },

  error({ title = 'Thông báo lỗi', text, confirmButtonText = 'Đã hiểu' }) {
    const key = `alert:error:${title}:${text || ''}`;
    if (isDuplicateNotification(key)) return Promise.resolve();
    return Swal.fire({
      icon: 'error',
      iconColor: '#DC2626',
      title,
      text,
      confirmButtonText,
      showCancelButton: false,
      buttonsStyling: false,
      customClass: BASE_POPUP_CLASSES,
    });
  },

  async confirm({ title, text, confirmButtonText = 'Xác nhận', cancelButtonText = 'Hủy' }) {
    const result = await Swal.fire({
      icon: 'question',
      iconColor: '#007d9c',
      title,
      text,
      showCancelButton: true,
      confirmButtonText,
      cancelButtonText,
      reverseButtons: true,
      buttonsStyling: false,
      customClass: BASE_POPUP_CLASSES,
    });
    return Boolean(result.isConfirmed);
  },
};

export const authToast = {
  success(title) {
    const key = `toast:success:${title}`;
    if (isDuplicateNotification(key)) return Promise.resolve();
    return toastMixin.fire({
      icon: 'success',
      iconColor: '#16A34A',
      title,
    });
  },

  error(title) {
    const key = `toast:error:${title}`;
    if (isDuplicateNotification(key)) return Promise.resolve();
    return toastMixin.fire({
      icon: 'error',
      iconColor: '#DC2626',
      title,
    });
  },

  info(title) {
    const key = `toast:info:${title}`;
    if (isDuplicateNotification(key)) return Promise.resolve();
    return toastMixin.fire({
      icon: 'info',
      iconColor: '#007d9c',
      title,
    });
  },
};

export async function confirmAction({ title, text, confirmText = 'Xác nhận', cancelText = 'Hủy' }) {
  return authAlert.confirm({
    title,
    text,
    confirmButtonText: confirmText,
    cancelButtonText: cancelText,
  });
}

export async function confirmDanger({
  title,
  text,
  confirmText = 'Xác nhận xóa',
  cancelText = 'Hủy',
}) {
  const result = await Swal.fire({
    icon: 'warning',
    iconColor: '#DC2626',
    title,
    text,
    showCancelButton: true,
    confirmButtonText: confirmText,
    cancelButtonText: cancelText,
    reverseButtons: true,
    buttonsStyling: false,
    customClass: BASE_POPUP_CLASSES,
  });
  return Boolean(result.isConfirmed);
}

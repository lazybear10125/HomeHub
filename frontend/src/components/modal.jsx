import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { X } from 'lucide-react';
import { Button } from './ui';

const TRANSITION_MS = 180;
const modalCloseStack = [];
let openScrollLocks = 0;
let previousBodyOverflow = '';

function useModalLifecycle(isOpen, onClose) {
  const [rendered, setRendered] = useState(isOpen);
  const [visible, setVisible] = useState(isOpen);
  const closeRef = useRef(onClose);
  closeRef.current = onClose;

  useEffect(() => {
    if (isOpen) {
      setRendered(true);
      const raf = window.requestAnimationFrame(() => {
        window.requestAnimationFrame(() => setVisible(true));
      });
      return () => window.cancelAnimationFrame(raf);
    }

    setVisible(false);
    const timer = window.setTimeout(() => setRendered(false), TRANSITION_MS);
    return () => window.clearTimeout(timer);
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen) return undefined;

    if (openScrollLocks === 0) {
      previousBodyOverflow = document.body.style.overflow;
      document.body.style.overflow = 'hidden';
    }
    openScrollLocks += 1;

    const entry = () => closeRef.current?.();
    modalCloseStack.push(entry);

    const onKeyDown = (e) => {
      if (e.key === 'Escape' && modalCloseStack[modalCloseStack.length - 1] === entry) {
        e.stopPropagation();
        entry();
      }
    };
    window.addEventListener('keydown', onKeyDown);

    return () => {
      window.removeEventListener('keydown', onKeyDown);
      const idx = modalCloseStack.lastIndexOf(entry);
      if (idx !== -1) modalCloseStack.splice(idx, 1);

      openScrollLocks = Math.max(0, openScrollLocks - 1);
      if (openScrollLocks === 0) {
        document.body.style.overflow = previousBodyOverflow;
      }
    };
  }, [isOpen]);

  return { rendered, visible };
}

export function Modal({ open, onClose, title, children, footer, maxWidth = 'max-w-lg' }) {
  const { rendered, visible } = useModalLifecycle(open, onClose);
  const lastTitleRef = useRef(title);
  const lastChildrenRef = useRef(children);
  const lastFooterRef = useRef(footer);

  if (open) {
    lastTitleRef.current = title;
    lastChildrenRef.current = children;
    lastFooterRef.current = footer;
  }

  if (!rendered || typeof document === 'undefined') return null;

  const activeTitle = open ? title : lastTitleRef.current;
  const activeChildren = open ? children : lastChildrenRef.current;
  const activeFooter = open ? footer : lastFooterRef.current;

  return createPortal(
    <div
      role="dialog"
      aria-modal="true"
      aria-hidden={!open}
      className={`fixed inset-0 z-[9990] overflow-y-auto ${visible ? '' : 'pointer-events-none'}`}
    >
      <div
        aria-hidden="true"
        onClick={onClose}
        className={`fixed inset-0 bg-black/40 backdrop-blur-sm transition-opacity duration-normal ease-out ${
          visible ? 'opacity-100' : 'opacity-0'
        }`}
      />

      <div
        className="relative z-10 flex min-h-full items-center justify-center p-2 sm:p-6"
        onClick={onClose}
      >
        <div
          data-hh-modal-panel="true"
          className={`flex max-h-[calc(100dvh-1rem)] sm:max-h-[calc(100dvh-3rem)] w-full flex-col ${maxWidth} rounded-xl bg-white border border-ocean-border/20 shadow-2xl transition-all duration-normal ease-out ${
            visible ? 'opacity-100 scale-100 translate-y-0' : 'opacity-0 scale-95 translate-y-2'
          }`}
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex shrink-0 items-center justify-between border-b border-ocean-border/15 bg-ocean-surface/60 px-4 py-3 sm:px-6 sm:py-4 rounded-t-xl">
            <h3 className="text-base font-semibold text-ocean-text pr-2">{activeTitle}</h3>
            <button
              type="button"
              data-hh-modal-close="true"
              onClick={onClose}
              aria-label="Đóng hộp thoại"
              className="flex min-h-[44px] min-w-[44px] sm:min-h-0 sm:min-w-0 items-center justify-center rounded-lg p-1.5 text-ocean-text/60 hover:bg-ocean-surface-muted/70 hover:text-ocean-primary-strong focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary transition-colors duration-fast"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
          <div className="flex-1 min-h-0 overflow-y-auto p-4 sm:p-6">{activeChildren}</div>
          {activeFooter && (
            <div className="flex shrink-0 flex-wrap items-center justify-end gap-2 border-t border-ocean-border/15 px-4 py-3 sm:px-6 sm:py-4 bg-ocean-surface rounded-b-xl">
              {activeFooter}
            </div>
          )}
        </div>
      </div>
    </div>,
    document.body,
  );
}

export function ConfirmDialog({
  open,
  onClose,
  onConfirm,
  title = 'Xác nhận thao tác',
  message = 'Bạn có chắc chắn muốn thực hiện thao tác này?',
  confirmText = 'Xác nhận',
  variant = 'danger',
  loading = false,
}) {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      maxWidth="max-w-md"
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={loading}>
            Hủy
          </Button>
          <Button variant={variant} onClick={onConfirm} loading={loading}>
            {confirmText}
          </Button>
        </>
      }
    >
      <p className="text-sm text-ocean-text/80">{message}</p>
    </Modal>
  );
}

export function ImagePreviewModal({ imageUrl, onClose }) {
  const isOpen = Boolean(imageUrl);
  const { rendered, visible } = useModalLifecycle(isOpen, onClose);
  const lastImageRef = useRef(imageUrl);
  if (imageUrl) lastImageRef.current = imageUrl;

  if (!rendered || typeof document === 'undefined') return null;

  return createPortal(
    <div
      role="dialog"
      aria-modal="true"
      aria-hidden={!isOpen}
      className={`fixed inset-0 z-[9995] overflow-y-auto ${visible ? '' : 'pointer-events-none'}`}
    >
      <div
        aria-hidden="true"
        onClick={onClose}
        className={`fixed inset-0 bg-black/40 backdrop-blur-sm transition-opacity duration-normal ease-out ${
          visible ? 'opacity-100' : 'opacity-0'
        }`}
      />

      <div
        className="relative z-10 flex min-h-full items-center justify-center p-4 sm:p-6"
        onClick={onClose}
      >
        <div
          className={`relative max-w-4xl max-h-[90vh] transition-all duration-normal ease-out ${
            visible ? 'opacity-100 scale-100' : 'opacity-0 scale-95'
          }`}
          onClick={(e) => e.stopPropagation()}
        >
          <button
            type="button"
            data-hh-modal-close="true"
            onClick={onClose}
            aria-label="Đóng xem ảnh"
            className="absolute -top-3 -right-3 rounded-full border border-ocean-border/20 bg-white p-1.5 text-ocean-text shadow-md hover:bg-ocean-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary transition-colors duration-fast"
          >
            <X className="h-5 w-5" />
          </button>
          <img
            src={imageUrl || lastImageRef.current}
            alt="Xem ảnh"
            className="max-h-[85vh] max-w-full rounded-xl border border-ocean-border/20 object-contain bg-white shadow-2xl"
          />
        </div>
      </div>
    </div>,
    document.body,
  );
}

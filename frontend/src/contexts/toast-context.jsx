import { createContext, useCallback, useContext, useState } from 'react';
import { CheckCircle2, AlertCircle, Info, X } from 'lucide-react';

const ToastContext = createContext(null);

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const dismiss = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const showToast = useCallback(
    (message, type = 'info') => {
      const id = Date.now() + Math.random();
      setToasts((prev) => [...prev, { id, message, type }]);
      setTimeout(() => dismiss(id), 4000);
    },
    [dismiss],
  );

  const toast = {
    success: (msg) => showToast(msg, 'success'),
    error: (msg) => showToast(msg, 'error'),
    info: (msg) => showToast(msg, 'info'),
  };

  return (
    <ToastContext.Provider value={toast}>
      {children}
      <div className="fixed bottom-20 left-1/2 -translate-x-1/2 z-[10000] flex flex-col gap-2 w-[calc(100vw-2rem)] max-w-[300px] sm:max-w-[320px] lg:left-auto lg:translate-x-0 lg:bottom-20 lg:right-5 lg:max-w-sm lg:w-full pointer-events-none">
        {toasts.map((t) => {
          const styles =
            t.type === 'success'
              ? 'border-semantic-success/35 bg-green-50 text-green-900'
              : t.type === 'error'
                ? 'border-semantic-danger/35 bg-red-50 text-red-900'
                : 'border-ocean-primary/30 bg-white text-ocean-text';
          const Icon =
            t.type === 'success' ? CheckCircle2 : t.type === 'error' ? AlertCircle : Info;
          return (
            <div
              key={t.id}
              className={`pointer-events-auto flex items-start gap-2 rounded-lg border px-3 py-2 text-xs shadow-md lg:gap-2.5 lg:px-4 lg:py-3 lg:text-sm lg:shadow-none ${styles}`}
            >
              <Icon className="h-4 w-4 mt-0.5 shrink-0" />
              <span className="flex-1 font-medium">{t.message}</span>
              <button
                type="button"
                onClick={() => dismiss(t.id)}
                aria-label="Đóng thông báo"
                className="text-ocean-text/60 hover:text-ocean-text focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary rounded"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast must be used inside ToastProvider');
  return ctx;
}

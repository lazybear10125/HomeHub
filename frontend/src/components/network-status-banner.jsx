import { useEffect, useState } from 'react';
import { RefreshCw, WifiOff } from 'lucide-react';

export function NetworkStatusBanner() {
  const [isOnline, setIsOnline] = useState(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    const handleOnline = () => setIsOnline(true);
    const handleOffline = () => setIsOnline(false);

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  if (isOnline) {
    return null;
  }

  return (
    <div
      role="status"
      aria-live="polite"
      className="flex flex-wrap items-center justify-between gap-2 border-b border-amber-300 bg-amber-50 px-4 py-2 text-xs text-amber-900"
    >
      <div className="flex items-center gap-2 font-medium">
        <WifiOff className="h-4 w-4 shrink-0 text-amber-700" />
        <span>
          Mất kết nối Internet. Vui lòng kiểm tra Wi-Fi hoặc dữ liệu di động (4G/5G).
        </span>
      </div>
      <button
        type="button"
        onClick={() => {
          if (typeof navigator !== 'undefined' && navigator.onLine) {
            setIsOnline(true);
            window.dispatchEvent(new Event('online'));
          }
        }}
        className="inline-flex items-center gap-1 rounded-lg border border-amber-300 bg-white px-2.5 py-1 text-[11px] font-semibold text-amber-800 hover:bg-amber-100"
      >
        <RefreshCw className="h-3 w-3" />
        Kiểm tra lại
      </button>
    </div>
  );
}

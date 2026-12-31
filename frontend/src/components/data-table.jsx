import { ChevronLeft, ChevronRight, Search } from 'lucide-react';
import { Button, EmptyState, ErrorState, LoadingState } from './ui';

export function paginateItems(items = [], page = 0, pageSize = 10) {
  const list = Array.isArray(items) ? items : [];
  const totalElements = list.length;
  const totalPages = Math.max(1, Math.ceil(totalElements / pageSize));
  const safePage = Math.min(Math.max(0, Number(page) || 0), totalPages - 1);
  const start = safePage * pageSize;
  return {
    items: list.slice(start, start + pageSize),
    page: safePage,
    totalPages,
    totalElements,
  };
}

export function SearchFilterBar({
  searchValue,
  onSearchChange,
  searchPlaceholder = 'Tìm kiếm...',
  children,
}) {
  return (
    <div className="flex flex-wrap items-center gap-3 mb-4">
      {onSearchChange && (
        <div className="relative flex-1 min-w-[220px] max-w-sm">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-ocean-text/45" />
          <input
            type="text"
            value={searchValue}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder={searchPlaceholder}
            className="w-full rounded-lg border border-ocean-border/25 bg-white pl-9 pr-3 py-2 text-base sm:text-sm text-ocean-text placeholder:text-ocean-text/45 transition-colors duration-fast focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25"
          />
        </div>
      )}
      {children}
    </div>
  );
}

export function Pagination({ page, totalPages, totalElements, onPageChange }) {
  if (totalPages <= 1) return null;
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-ocean-border/10 pt-4 mt-4 text-sm text-ocean-text/75">
      <span>
        Trang <strong className="text-ocean-text">{page + 1}</strong> / {totalPages} (
        {totalElements} bản ghi)
      </span>
      <div className="flex items-center gap-2 sm:pr-20">
        <Button
          variant="secondary"
          size="sm"
          disabled={page === 0}
          onClick={() => onPageChange(page - 1)}
        >
          <ChevronLeft className="h-4 w-4" />
          Trước
        </Button>
        <Button
          variant="secondary"
          size="sm"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Sau
          <ChevronRight className="h-4 w-4" />
        </Button>
      </div>
    </div>
  );
}

export function DataTable({
  columns,
  data = [],
  loading = false,
  error = null,
  onRetry,
  emptyTitle,
  emptyDescription,
  rowKey = 'id',
  compact = false,
}) {
  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={onRetry} />;
  if (!data || data.length === 0) {
    return <EmptyState title={emptyTitle} description={emptyDescription} />;
  }

  const cellPadding = compact ? 'px-3 py-2.5' : 'px-4 py-3';
  const visibleMobileCols = columns.filter((col) => !col.mobileHidden);
  const primaryCols = visibleMobileCols.filter((col) => col.mobilePrimary);
  const actionCols = visibleMobileCols.filter(
    (col) => col.key === 'actions' || col.key === 'action',
  );
  const detailCols = visibleMobileCols.filter(
    (col) => !col.mobilePrimary && col.key !== 'actions' && col.key !== 'action',
  );

  const renderCell = (col, row) => (col.render ? col.render(row) : (row[col.key] ?? '—'));

  return (
    <>
      <div className="md:hidden space-y-3">
        {data.map((row, idx) => (
          <div
            key={row[rowKey] ?? idx}
            data-hh-mobile-card="true"
            className="rounded-xl border border-ocean-border/15 bg-white p-3.5 shadow-sm space-y-2.5"
          >
            {primaryCols.length > 0 && (
              <div className="border-b border-ocean-border/10 pb-2.5 space-y-1 min-w-0 break-words [&_.whitespace-nowrap]:whitespace-normal">
                {primaryCols.map((col) => (
                  <div key={col.key} className="min-w-0 break-words">
                    {renderCell(col, row)}
                  </div>
                ))}
              </div>
            )}

            {detailCols.length > 0 && (
              <dl className="space-y-2">
                {detailCols.map((col) => (
                  <div
                    key={col.key}
                    className="flex items-start justify-between gap-3 text-sm min-w-0"
                  >
                    <dt className="shrink-0 text-xs font-medium text-ocean-text/60 pt-0.5">
                      {col.title}
                    </dt>
                    <dd className="min-w-0 flex-1 text-right text-ocean-text break-words [&_.whitespace-nowrap]:whitespace-normal [&_.flex]:justify-end [&_.flex]:flex-wrap">
                      {renderCell(col, row)}
                    </dd>
                  </div>
                ))}
              </dl>
            )}

            {actionCols.length > 0 && (
              <div className="flex flex-wrap items-center gap-2 border-t border-ocean-border/10 pt-2.5 [&_button]:min-h-[44px] [&_button]:min-w-[44px] [&_a]:min-h-[44px] [&_a]:min-w-[44px] [&_.flex]:flex-wrap [&_.flex]:justify-start [&_.flex]:gap-2">
                {actionCols.map((col) => (
                  <div key={col.key} className="w-full min-w-0">
                    {renderCell(col, row)}
                  </div>
                ))}
              </div>
            )}
          </div>
        ))}
      </div>

      <div className="hidden md:block w-full overflow-x-auto">
        <table className="w-full divide-y divide-ocean-border/15 text-sm">
          <thead className="bg-ocean-surface">
            <tr>
              {columns.map((col) => (
                <th
                  key={col.key}
                  className={`${cellPadding} text-left text-xs font-semibold uppercase text-ocean-primary-strong ${
                    col.className || ''
                  }`}
                >
                  {col.title}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-ocean-border/10 bg-white">
            {data.map((row, idx) => (
              <tr
                key={row[rowKey] ?? idx}
                className="hover:bg-ocean-surface/60 transition-colors duration-fast"
              >
                {columns.map((col) => (
                  <td
                    key={col.key}
                    className={`${cellPadding} text-ocean-text align-middle ${col.tdClassName || ''}`}
                  >
                    {renderCell(col, row)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

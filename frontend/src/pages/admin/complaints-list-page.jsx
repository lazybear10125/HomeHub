import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bot, Eye, Plus } from 'lucide-react';
import { complaintsApi } from '../../services/endpoints';
import { useDebounce } from '../../hooks/use-debounce';
import {
  COMPLAINT_STATUS_META,
  extractApiError,
  formatDateTime,
  PRIORITY_META,
} from '../../utils/formatters';
import { Badge, buttonVariants, Card, Select } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';

export function ComplaintsListPage({ residentMode = false }) {
  const [items, setItems] = useState([]);
  const [categories, setCategories] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const debouncedKeyword = useDebounce(keyword);
  const basePath = residentMode ? '/resident/complaints' : '/admin/complaints';

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const [res, cats] = await Promise.all([
          complaintsApi.list({
            keyword: debouncedKeyword || undefined,
            status: statusFilter || undefined,
            categoryId: categoryId || undefined,
            page: targetPage,
            size: 10,
          }),
          complaintsApi.categories(),
        ]);
        setItems(res.content || []);
        setPage(res.page);
        setTotalPages(res.totalPages);
        setTotalElements(res.totalElements);
        setCategories(cats || []);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword, statusFilter, categoryId],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            {residentMode ? 'Phản ánh của tôi' : 'Tiếp nhận & Xử lý phản ánh'}
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Theo dõi trạng thái, phân công kỹ thuật viên và lịch sử xử lý sự cố
          </p>
        </div>
        {residentMode && (
          <div className="flex flex-wrap gap-2">
            <Link
              to="/resident/complaints/ai-assistant"
              className={buttonVariants({ variant: 'secondary' })}
            >
              <Bot className="h-4 w-4" /> Gửi phản ánh bằng AI
            </Link>
            <Link to="/resident/complaints/create" className={buttonVariants()}>
              <Plus className="h-4 w-4" /> Gửi phản ánh mới
            </Link>
          </div>
        )}
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm mã phản ánh, tiêu đề, căn hộ..."
        >
          <Select
            value={categoryId}
            onChange={(e) => setCategoryId(e.target.value)}
            className="w-44"
          >
            <option value="">Tất cả danh mục</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </Select>
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Mọi trạng thái</option>
            {Object.entries(COMPLAINT_STATUS_META).map(([k, v]) => (
              <option key={k} value={k}>
                {v.label}
              </option>
            ))}
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'code',
              title: 'Mã phản ánh',
              mobilePrimary: true,
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (c) => (
                <div>
                  <div className="font-semibold text-ocean-primary-strong">{c.code}</div>
                  <div className="text-[11px] text-ocean-text/55">
                    {formatDateTime(c.createdAt)}
                  </div>
                </div>
              ),
            },
            {
              key: 'title',
              title: 'Tiêu đề & Danh mục',
              render: (c) => (
                <div className="md:min-w-[180px]">
                  <div className="font-medium text-ocean-text">{c.title}</div>
                  {c.categoryName && (
                    <div className="text-xs text-ocean-text/60">{c.categoryName}</div>
                  )}
                </div>
              ),
            },
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
            },
            {
              key: 'priority',
              title: 'Ưu tiên',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (c) => {
                const m = PRIORITY_META[c.priority] || { label: c.priority, variant: 'neutral' };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'status',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (c) => {
                const m = COMPLAINT_STATUS_META[c.status] || {
                  label: c.status,
                  variant: 'neutral',
                };
                return <Badge variant={m.variant}>{m.label}</Badge>;
              },
            },
            {
              key: 'currentTechnicianName',
              title: 'Kỹ thuật viên',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (c) => c.currentTechnicianName || '—',
            },
            {
              key: 'actions',
              title: 'Chi tiết',
              className: 'text-right whitespace-nowrap',
              tdClassName: 'text-right whitespace-nowrap',
              render: (c) => (
                <Link
                  to={`${basePath}/${c.id}`}
                  className={buttonVariants({
                    size: 'sm',
                    variant: 'secondary',
                    className: '!px-2 !gap-1',
                  })}
                >
                  <Eye className="h-3.5 w-3.5 shrink-0" /> Xem
                </Link>
              ),
            },
          ]}
        />
        <Pagination
          page={page}
          totalPages={totalPages}
          totalElements={totalElements}
          onPageChange={(p) => load(p)}
        />
      </Card>
    </div>
  );
}

import { useCallback, useEffect, useState } from 'react';
import { usersApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import {
  ACTIVITY_ACTION_LABELS,
  ACTIVITY_ENTITY_LABELS,
  extractApiError,
  formatDateTime,
} from '../../utils/formatters';
import { Button, Card, Input, Select } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';

export function SettingsLogsPage() {
  const toast = useToast();
  const [settings, setSettings] = useState([]);
  const [edits, setEdits] = useState({});
  const [logs, setLogs] = useState([]);
  const [keyword, setKeyword] = useState('');
  const [entityType, setEntityType] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const debouncedKeyword = useDebounce(keyword);

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const [sList, logPage] = await Promise.all([
          usersApi.settings(),
          usersApi.activityLogs({
            keyword: debouncedKeyword || undefined,
            entityType: entityType || undefined,
            from: fromDate || undefined,
            to: toDate || undefined,
            page: targetPage,
            size: 8,
          }),
        ]);
        setSettings(sList || []);
        const map = {};
        (sList || []).forEach((s) => {
          map[s.settingKey] = s.settingValue;
        });
        setEdits(map);
        setLogs(logPage.content || []);
        setPage(logPage.page);
        setTotalPages(logPage.totalPages);
        setTotalElements(logPage.totalElements);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword, entityType, fromDate, toDate],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const handleSaveSetting = async (key) => {
    try {
      await usersApi.updateSetting(key, edits[key]);
      toast.success(`Đã cập nhật ${key}`);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-ocean-text">Cấu hình hệ thống & Nhật ký</h1>
        <p className="text-sm text-ocean-text/65 mt-1">
          Thiết lập tham số vận hành và kiểm tra nhật ký hoạt động
        </p>
      </div>

      <Card title="Cấu hình chung">
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-3">
          {settings.map((s) => (
            <div
              key={s.settingKey}
              className="rounded-lg border border-ocean-border/10 bg-ocean-surface/35 p-3 space-y-2"
            >
              <div>
                <div className="text-xs font-semibold text-ocean-text font-mono">
                  {s.settingKey}
                </div>
                <div className="text-xs text-ocean-text/65">{s.description}</div>
              </div>
              <div className="flex items-center gap-2">
                <div className="flex-1 min-w-0">
                  <Input
                    value={edits[s.settingKey] ?? ''}
                    onChange={(e) => setEdits({ ...edits, [s.settingKey]: e.target.value })}
                  />
                </div>
                <Button size="sm" onClick={() => handleSaveSetting(s.settingKey)}>
                  Lưu
                </Button>
              </div>
            </div>
          ))}
        </div>
      </Card>

      <Card title="Nhật ký hoạt động">
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm tài khoản, hành động, chi tiết..."
        >
          <Select
            value={entityType}
            onChange={(e) => setEntityType(e.target.value)}
            className="w-44"
          >
            <option value="">Mọi đối tượng</option>
            <option value="USER">Tài khoản</option>
            <option value="APARTMENT">Căn hộ</option>
            <option value="RESIDENT">Cư dân</option>
            <option value="INVOICE">Hóa đơn</option>
            <option value="PAYMENT">Thanh toán</option>
            <option value="COMPLAINT">Phản ánh</option>
            <option value="ANNOUNCEMENT">Thông báo</option>
            <option value="BUILDING_DOCUMENT">Tài liệu</option>
            <option value="MAINTENANCE_SCHEDULE">Bảo trì</option>
            <option value="SYSTEM_SETTING">Cấu hình</option>
          </Select>
          <Input
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="w-40"
          />
          <Input
            type="date"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
            className="w-40"
          />
        </SearchFilterBar>

        <DataTable
          compact
          data={logs}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'createdAt',
              title: 'Thời gian',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (l) => formatDateTime(l.createdAt),
            },
            {
              key: 'username',
              title: 'Tài khoản',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (l) => l.username || '—',
            },
            {
              key: 'action',
              title: 'Hành động',
              tdClassName: 'whitespace-nowrap',
              render: (l) => (
                <span className="font-semibold" title={l.action}>
                  {ACTIVITY_ACTION_LABELS[l.action] || l.action}
                </span>
              ),
            },
            {
              key: 'entityType',
              title: 'Đối tượng',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (l) =>
                l.entityType ? ACTIVITY_ENTITY_LABELS[l.entityType] || l.entityType : '—',
            },
            {
              key: 'ipAddress',
              title: 'IP',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap text-xs',
              render: (l) => l.ipAddress || '—',
            },
            { key: 'details', title: 'Chi tiết' },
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

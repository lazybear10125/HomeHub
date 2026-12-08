import { useEffect, useState } from 'react';
import { usersApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime } from '../../utils/formatters';
import { Button, Card, Input } from '../../components/ui';
import { DataTable, Pagination } from '../../components/data-table';

export function SettingsLogsPage() {
  const toast = useToast();
  const [settings, setSettings] = useState([]);
  const [edits, setEdits] = useState({});
  const [logs, setLogs] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const [sList, logPage] = await Promise.all([
        usersApi.settings(),
        usersApi.activityLogs({ page: targetPage, size: 15 }),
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
  };

  useEffect(() => {
    load(0);
  }, []);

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
        <p className="text-sm text-ocean-text/65 mt-1">Thiết lập tham số vận hành và kiểm tra nhật ký hoạt động</p>
      </div>

      <Card title="Cấu hình chung">
        <div className="space-y-3">
          {settings.map((s) => (
            <div key={s.settingKey} className="grid grid-cols-1 md:grid-cols-12 gap-3 items-center border-b border-ocean-border/10 pb-3 last:border-0">
              <div className="md:col-span-4">
                <div className="text-sm font-semibold text-ocean-text">{s.settingKey}</div>
                <div className="text-xs text-ocean-text/65">{s.description}</div>
              </div>
              <div className="md:col-span-6">
                <Input
                  value={edits[s.settingKey] ?? ''}
                  onChange={(e) => setEdits({ ...edits, [s.settingKey]: e.target.value })}
                />
              </div>
              <div className="md:col-span-2 flex justify-end">
                <Button size="sm" onClick={() => handleSaveSetting(s.settingKey)}>Lưu</Button>
              </div>
            </div>
          ))}
        </div>
      </Card>

      <Card title="Nhật ký hoạt động">
        <DataTable
          data={logs}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            { key: 'createdAt', title: 'Thời gian', render: (l) => formatDateTime(l.createdAt) },
            { key: 'username', title: 'Tài khoản', render: (l) => l.username || '—' },
            { key: 'action', title: 'Hành động', render: (l) => <span className="font-semibold">{l.action}</span> },
            { key: 'entityType', title: 'Đối tượng', render: (l) => l.entityType || '—' },
            { key: 'details', title: 'Chi tiết' },
          ]}
        />
        <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={(p) => load(p)} />
      </Card>
    </div>
  );
}

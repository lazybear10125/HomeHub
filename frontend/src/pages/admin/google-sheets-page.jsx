import { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  ArrowDownToLine,
  ArrowLeftRight,
  ArrowUpFromLine,
  CheckCircle2,
  Copy,
  ExternalLink,
  Eye,
  FileSpreadsheet,
  Layers,
  PauseCircle,
  PlayCircle,
  RefreshCw,
  RotateCcw,
  Save,
  Search,
  Settings2,
} from 'lucide-react';
import { googleSheetsApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { extractApiError, formatDateTime, SYNC_SOURCE_LABELS } from '../../utils/formatters';
import {
  Badge,
  Button,
  Card,
  Checkbox,
  ErrorState,
  Input,
  LoadingState,
  Select,
  StatCard,
} from '../../components/ui';
import { DataTable, Pagination } from '../../components/data-table';
import { Modal } from '../../components/modal';

const DIRECTION_LABELS = {
  EXPORT: 'HomeHub → Sheet',
  IMPORT: 'Sheet → HomeHub',
  ENSURE_TABS: 'Khởi tạo Tab',
  CONFLICT_RESOLVE: 'Xử lý xung đột',
};

const SYNC_MODE_LABELS = {
  MANUAL: 'Thủ công',
  MANUAL_ALL: 'Thủ công (Toàn bộ)',
  SCHEDULED: 'Định kỳ theo lịch',
  AUTO_QUEUE: 'Tự động (Outbox)',
  CONFLICT_RESOLVE: 'Xử lý xung đột',
};

export function GoogleSheetsPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isAdmin = hasAnyRole(['ADMIN']);
  const canViewConflicts = hasAnyRole(['ADMIN', 'MANAGER']);

  const [tab, setTab] = useState('OPERATIONS');
  const [overview, setOverview] = useState(null);
  const [conflicts, setConflicts] = useState([]);
  const [logs, setLogs] = useState([]);
  const [logPage, setLogPage] = useState(0);
  const [logTotalPages, setLogTotalPages] = useState(0);
  const [logTotalElements, setLogTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [cfgForm, setCfgForm] = useState({
    enabled: false,
    paused: false,
    spreadsheetId: '',
    spreadsheetName: 'HOMEHUB - BUILDING MANAGEMENT',
    syncMode: 'MANUAL',
    syncIntervalSeconds: 300,
    enabledModules: [],
  });

  const [selectedModule, setSelectedModule] = useState('');
  const [importPreview, setImportPreview] = useState(null);
  const [inspectData, setInspectData] = useState(null);
  const [resolvingConflict, setResolvingConflict] = useState(null);
  const [resolveNote, setResolveNote] = useState('');
  const [busyAction, setBusyAction] = useState('');

  const loadAll = useCallback(
    async (p = 0) => {
      setLoading(true);
      setError('');
      try {
        const [ov, logRes] = await Promise.all([
          googleSheetsApi.overview(),
          googleSheetsApi.logs({ page: p, size: 10 }),
        ]);
        setOverview(ov);
        setLogs(logRes.content || []);
        setLogPage(logRes.page ?? p);
        setLogTotalPages(logRes.totalPages || 0);
        setLogTotalElements(logRes.totalElements || 0);
        setCfgForm({
          enabled: Boolean(ov.enabled),
          paused: Boolean(ov.paused),
          spreadsheetId: ov.spreadsheetId || '',
          spreadsheetName: ov.spreadsheetName || 'HOMEHUB - BUILDING MANAGEMENT',
          syncMode: ov.syncMode || 'MANUAL',
          syncIntervalSeconds: ov.syncIntervalSeconds || 300,
          enabledModules: ov.enabledModules?.length
            ? ov.enabledModules
            : (ov.modules || []).map((m) => m.moduleName),
        });
        const accessible = (ov.modules || []).filter((m) => m.accessibleForCurrentUser);
        if (accessible.length > 0) {
          const preferred = accessible.find((m) => !m.readOnlyFromSheet) || accessible[0];
          setSelectedModule((prev) => prev || preferred.moduleName);
        }
        if (canViewConflicts) {
          const cList = await googleSheetsApi.conflicts().catch(() => []);
          setConflicts(cList || []);
        }
        if (ov.connected) {
          const ins = await googleSheetsApi.inspect().catch(() => null);
          if (ins) setInspectData(ins);
        }
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [canViewConflicts],
  );

  useEffect(() => {
    loadAll(0);
  }, [loadAll]);

  const handleSaveConfig = async (e) => {
    e.preventDefault();
    setBusyAction('SAVE_CONFIG');
    try {
      const updated = await googleSheetsApi.updateConfig(cfgForm);
      setOverview(updated);
      toast.success('Đã lưu cấu hình Google Sheets');
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleTogglePause = async () => {
    setBusyAction('PAUSE');
    try {
      const next = { ...cfgForm, paused: !cfgForm.paused };
      const updated = await googleSheetsApi.updateConfig(next);
      setCfgForm(next);
      setOverview(updated);
      toast.success(next.paused ? 'Đã tạm dừng đồng bộ nền' : 'Đã tiếp tục đồng bộ nền');
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleToggleAutoSync = async () => {
    setBusyAction('AUTO_TOGGLE');
    try {
      const nextMode = cfgForm.syncMode === 'SCHEDULED' ? 'MANUAL' : 'SCHEDULED';
      const next = {
        ...cfgForm,
        enabled: nextMode === 'SCHEDULED' ? true : cfgForm.enabled,
        syncMode: nextMode,
      };
      const updated = await googleSheetsApi.updateConfig(next);
      setCfgForm(next);
      setOverview(updated);
      toast.success(
        nextMode === 'SCHEDULED'
          ? 'Đã bật đồng bộ tự động theo lịch'
          : 'Đã chuyển về đồng bộ thủ công',
      );
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleTestConnection = async () => {
    setBusyAction('TEST');
    try {
      const res = await googleSheetsApi.testConnection();
      setOverview(res);
      toast.success(res.connectionMessage || 'Kết nối Google Sheets thành công');
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleSync = async (moduleName = null, direction = 'EXPORT', fullSync = true) => {
    const busyKey = !fullSync
      ? 'SYNC_INCR'
      : direction === 'BIDIRECTIONAL'
        ? moduleName
          ? 'BIDIR_ONE'
          : 'BIDIR_ALL'
        : moduleName
          ? 'SYNC_ONE'
          : 'SYNC_ALL';
    setBusyAction(busyKey);
    try {
      const results = await googleSheetsApi.sync({ moduleName, fullSync, direction });
      const totalSynced = (results || []).reduce((acc, r) => acc + (r.syncedCount || 0), 0);
      const totalImported = (results || []).reduce((acc, r) => acc + (r.importedCount || 0), 0);
      const totalFailed = (results || []).reduce((acc, r) => acc + (r.failedCount || 0), 0);
      if (totalFailed > 0) {
        toast.info(
          `Đã đồng bộ ${totalSynced} dòng (${totalFailed} module/dòng gặp lỗi hoặc xung đột — xem chi tiết tại Lịch sử)`,
        );
      } else if (direction === 'BIDIRECTIONAL') {
        toast.success(
          `Đồng bộ 2 chiều hoàn tất: nhập ${totalImported} và xuất ${totalSynced} bản ghi`,
        );
      } else {
        toast.success(`Đã đồng bộ ${totalSynced} bản ghi lên Google Sheets`);
      }
      await loadAll(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleInspect = async () => {
    setBusyAction('INSPECT');
    try {
      const data = await googleSheetsApi.inspect();
      setInspectData(data);
      setTab('STRUCTURE');
      toast.success(data.message || 'Đã kiểm tra cấu trúc Google Sheets');
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleEnsureTabs = async () => {
    setBusyAction('ENSURE_TABS');
    try {
      const data = await googleSheetsApi.ensureTabs();
      setInspectData(data);
      setTab('STRUCTURE');
      toast.success('Đã kiểm tra và tạo bổ sung các tab còn thiếu (dữ liệu cũ được giữ nguyên)');
      await loadAll(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleCopyText = async (text, label) => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(`Đã sao chép ${label}`);
    } catch {
      toast.info(text);
    }
  };

  const handleRetryFailed = async () => {
    setBusyAction('RETRY');
    try {
      const res = await googleSheetsApi.retryFailed();
      toast.success(`Đã xử lý lại ${res.processedCount || 0} tác vụ lỗi`);
      await loadAll(logPage);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handlePreviewImport = async () => {
    if (!selectedModule) return;
    setBusyAction('PREVIEW');
    try {
      const preview = await googleSheetsApi.previewImport(selectedModule);
      setImportPreview(preview);
      toast.success(`Đã kiểm tra ${preview.scannedRows} dòng trên Sheet ${preview.sheetName}`);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleApplyImport = async () => {
    if (!selectedModule) return;
    setBusyAction('APPLY');
    try {
      const res = await googleSheetsApi.applyImport(selectedModule);
      setImportPreview(res);
      toast.success(
        `Đã áp dụng ${res.appliedCount} thay đổi (xung đột: ${res.conflictCount}, từ chối: ${res.rejectedCount})`,
      );
      await loadAll(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  const handleResolveConflict = async (resolution) => {
    if (!resolvingConflict) return;
    setBusyAction('RESOLVE');
    try {
      await googleSheetsApi.resolveConflict(resolvingConflict.id, {
        resolution,
        note: resolveNote || null,
      });
      toast.success('Đã xử lý xung đột dữ liệu');
      setResolvingConflict(null);
      setResolveNote('');
      await loadAll(logPage);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setBusyAction('');
    }
  };

  if (loading && !overview)
    return <LoadingState message="Đang tải cấu hình tích hợp Google Sheets..." />;
  if (error && !overview) return <ErrorState message={error} onRetry={() => loadAll(0)} />;
  if (!overview) return null;

  const accessibleModules = (overview.modules || []).filter((m) => m.accessibleForCurrentUser);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Tích hợp Google Sheets</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Đồng bộ hai chiều có kiểm soát (allowlist bảo mật) giữa HomeHub PostgreSQL và Google
            Sheets
          </p>
        </div>
        <div className="flex flex-wrap gap-2 items-center">
          <Badge
            variant={
              overview.connected
                ? 'success'
                : overview.credentialsConfigured
                  ? 'warning'
                  : 'neutral'
            }
          >
            {overview.connected
              ? 'Đã kết nối'
              : overview.credentialsConfigured
                ? 'Chờ kiểm tra'
                : 'Chưa gắn Credentials'}
          </Badge>
          {overview.accessStatus && (
            <Badge
              variant={
                overview.accessStatus === 'EDITOR_VERIFIED'
                  ? 'success'
                  : overview.accessStatus === 'PERMISSION_DENIED' ||
                      overview.accessStatus === 'NOT_FOUND'
                    ? 'danger'
                    : 'warning'
              }
            >
              Quyền:{' '}
              {overview.accessStatus === 'EDITOR_VERIFIED'
                ? 'Đã cấp quyền Editor'
                : overview.accessStatus === 'PERMISSION_DENIED'
                  ? 'Từ chối truy cập (403)'
                  : overview.accessStatus === 'NO_CREDENTIALS'
                    ? 'Thiếu Credentials'
                    : overview.accessStatus === 'NOT_FOUND'
                      ? 'Không tìm thấy Sheet'
                      : 'Chưa xác minh'}
            </Badge>
          )}
          {overview.paused && <Badge variant="warning">Đang tạm dừng</Badge>}
          {isAdmin && (
            <>
              <Button
                size="sm"
                variant="secondary"
                loading={busyAction === 'AUTO_TOGGLE'}
                onClick={handleToggleAutoSync}
              >
                <RefreshCw className="h-4 w-4" />
                {overview.syncMode === 'SCHEDULED' ? 'Tắt đồng bộ tự động' : 'Bật đồng bộ tự động'}
              </Button>
              <Button
                size="sm"
                variant="secondary"
                loading={busyAction === 'PAUSE'}
                onClick={handleTogglePause}
              >
                {overview.paused ? (
                  <PlayCircle className="h-4 w-4" />
                ) : (
                  <PauseCircle className="h-4 w-4" />
                )}
                {overview.paused ? 'Tiếp tục đồng bộ' : 'Tạm dừng'}
              </Button>
            </>
          )}
        </div>
      </div>

      {/* Overview KPIs */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <StatCard label="Bản ghi đã ánh xạ" value={overview.totalSyncedRecords} tone="blue" />
        <StatCard
          label="Module đang bật"
          value={overview.enabledModules?.length || accessibleModules.length}
          tone="emerald"
        />
        <StatCard
          label="Hàng đợi / Lỗi"
          value={`${overview.pendingQueueCount} / ${overview.errorLogCount}`}
          tone="amber"
        />
        <StatCard label="Xung đột chờ xử lý" value={overview.openConflictCount} tone="rose" />
      </div>

      <Card>
        <div className="flex flex-wrap items-center justify-between gap-3 text-sm">
          <div className="space-y-1.5">
            <div className="flex flex-wrap items-center gap-2 font-medium text-ocean-text">
              <FileSpreadsheet className="h-4 w-4 text-ocean-primary" />
              <span>
                Spreadsheet: {overview.spreadsheetName || 'HOMEHUB - BUILDING MANAGEMENT'}
              </span>
              {overview.spreadsheetId && (
                <Badge variant="neutral">ID: {overview.spreadsheetId}</Badge>
              )}
              {overview.spreadsheetIdSource && (
                <Badge variant={overview.spreadsheetIdSource === 'ENV' ? 'info' : 'neutral'}>
                  Nguồn:{' '}
                  {SYNC_SOURCE_LABELS[overview.spreadsheetIdSource] || overview.spreadsheetIdSource}
                </Badge>
              )}
              {overview.spreadsheetUrl && (
                <a
                  href={overview.spreadsheetUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 text-xs text-ocean-primary hover:underline"
                >
                  Mở Google Sheet <ExternalLink className="h-3.5 w-3.5" />
                </a>
              )}
            </div>
            <div className="text-xs text-ocean-text/70">
              Trạng thái: <strong>{overview.connectionMessage}</strong>
              {overview.accessMessage ? ` · Quyền truy cập: ${overview.accessMessage}` : ''} · Chế
              độ: <strong>{SYNC_MODE_LABELS[overview.syncMode] || overview.syncMode}</strong> · Lần
              đồng bộ gần nhất:{' '}
              <strong>
                {overview.lastSyncAt ? formatDateTime(overview.lastSyncAt) : 'Chưa chạy'}
              </strong>
            </div>
            {overview.serviceAccountEmail && (
              <div className="flex flex-wrap items-center gap-2 text-xs text-ocean-text/80">
                <span>
                  Service Account Email (chia sẻ quyền <strong>Editor</strong>):{' '}
                  <code className="px-1.5 py-0.5 rounded bg-ocean-surface font-mono">
                    {overview.serviceAccountEmail}
                  </code>
                </span>
                <button
                  type="button"
                  onClick={() =>
                    handleCopyText(overview.serviceAccountEmail, 'email Service Account')
                  }
                  className="inline-flex items-center gap-1 text-ocean-primary hover:underline"
                >
                  <Copy className="h-3 w-3" /> Sao chép
                </button>
              </div>
            )}
          </div>
          <div className="flex flex-wrap gap-2">
            <Button
              size="sm"
              variant="secondary"
              loading={busyAction === 'INSPECT'}
              onClick={handleInspect}
            >
              <Search className="h-4 w-4" /> Kiểm tra cấu trúc Sheet
            </Button>
            {isAdmin && (
              <>
                <Button
                  size="sm"
                  variant="secondary"
                  loading={busyAction === 'ENSURE_TABS'}
                  onClick={handleEnsureTabs}
                >
                  <Layers className="h-4 w-4" /> Tạo tab còn thiếu
                </Button>
                <Button
                  size="sm"
                  variant="secondary"
                  loading={busyAction === 'TEST'}
                  onClick={handleTestConnection}
                >
                  <CheckCircle2 className="h-4 w-4" /> Kiểm tra kết nối
                </Button>
                <Button
                  size="sm"
                  variant="secondary"
                  loading={busyAction === 'RETRY'}
                  onClick={handleRetryFailed}
                >
                  <RotateCcw className="h-4 w-4" /> Retry hàng đợi lỗi
                </Button>
              </>
            )}
          </div>
        </div>
      </Card>

      {(!overview.credentialsConfigured || !overview.connected) && (
        <Card
          title="Hướng dẫn kết nối Google Service Account"
          subtitle="Hoàn tất các bước sau để bật đồng bộ thật với Google Sheets"
        >
          <ol className="list-decimal list-inside space-y-1.5 text-xs text-ocean-text/85">
            <li>
              Trong <strong>Google Cloud Console</strong>, bật <strong>Google Sheets API</strong> và
              tạo <strong>Service Account</strong> (tải file key JSON).
            </li>
            <li>
              Mở Google Spreadsheet của bạn{' '}
              {overview.spreadsheetUrl ? (
                <a
                  href={overview.spreadsheetUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="text-ocean-primary underline"
                >
                  ({overview.spreadsheetId})
                </a>
              ) : null}{' '}
              → bấm <strong>Share</strong> → thêm email Service Account (<code>client_email</code>{' '}
              trong file JSON) với quyền <strong>Editor</strong>.
            </li>
            <li>
              Cấu hình biến môi trường backend: <code>GOOGLE_SHEETS_SPREADSHEET_ID</code>,{' '}
              <code>GOOGLE_SERVICE_ACCOUNT_JSON</code> (nội dung JSON 1 dòng hoặc đường dẫn tới file
              JSON), và <code>GOOGLE_SHEETS_ENABLED=true</code>.
            </li>
            <li>
              Bấm <strong>Kiểm tra kết nối</strong> và <strong>Tạo tab còn thiếu</strong> — hệ thống
              sẽ chỉ tạo bổ sung tab chưa có, không xóa dữ liệu cũ.
            </li>
          </ol>
        </Card>
      )}

      {/* Navigation Tabs */}
      <div className="flex flex-wrap gap-2">
        {[
          { key: 'OPERATIONS', label: 'Đồng bộ hai chiều' },
          { key: 'STRUCTURE', label: 'Cấu trúc Sheet / Tab' },
          ...(canViewConflicts
            ? [{ key: 'CONFLICTS', label: `Xung đột dữ liệu (${conflicts.length})` }]
            : []),
          { key: 'LOGS', label: `Lịch sử đồng bộ (${logTotalElements})` },
          ...(isAdmin ? [{ key: 'CONFIG', label: 'Cấu hình & Module' }] : []),
        ].map((t) => (
          <Button
            key={t.key}
            size="sm"
            variant={tab === t.key ? 'primary' : 'secondary'}
            onClick={() => setTab(t.key)}
          >
            {t.label}
          </Button>
        ))}
      </div>

      {tab === 'OPERATIONS' && (
        <div className="space-y-5">
          <Card
            title="Đồng bộ dữ liệu (Export / Import theo Allowlist)"
            subtitle="PostgreSQL là nguồn dữ liệu chính; Sheet chỉ cập nhật các trường được cấp phép"
          >
            <div className="flex flex-wrap items-end gap-3 mb-5">
              <div className="w-full sm:w-72">
                <Select
                  label="Chọn module thao tác"
                  value={selectedModule}
                  onChange={(e) => {
                    setSelectedModule(e.target.value);
                    setImportPreview(null);
                  }}
                >
                  {accessibleModules.map((m) => (
                    <option key={m.moduleName} value={m.moduleName}>
                      {m.displayName} (Sheet: {m.sheetName})
                    </option>
                  ))}
                </Select>
              </div>
              <Button
                loading={busyAction === 'SYNC_ONE'}
                onClick={() => handleSync(selectedModule, 'EXPORT', true)}
              >
                <ArrowUpFromLine className="h-4 w-4" /> Đồng bộ module này
              </Button>
              <Button
                variant="secondary"
                loading={busyAction === 'SYNC_INCR'}
                onClick={() => handleSync(selectedModule, 'EXPORT', false)}
              >
                <ArrowUpFromLine className="h-4 w-4" /> Đồng bộ tăng dần
              </Button>
              <Button
                variant="secondary"
                loading={busyAction === 'SYNC_ALL'}
                onClick={() => handleSync(null, 'EXPORT', true)}
              >
                <RefreshCw className="h-4 w-4" /> Đồng bộ toàn bộ module
              </Button>
              <Button
                variant="primary"
                loading={busyAction === 'BIDIR_ONE'}
                onClick={() => handleSync(selectedModule, 'BIDIRECTIONAL', true)}
              >
                <ArrowLeftRight className="h-4 w-4" /> 2 chiều module này
              </Button>
              <Button
                variant="secondary"
                loading={busyAction === 'BIDIR_ALL'}
                onClick={() => handleSync(null, 'BIDIRECTIONAL', true)}
              >
                <ArrowLeftRight className="h-4 w-4" /> 2 chiều toàn bộ
              </Button>
              <Button
                variant="secondary"
                loading={busyAction === 'PREVIEW'}
                onClick={handlePreviewImport}
              >
                <Eye className="h-4 w-4" /> Xem trước Import từ Sheet
              </Button>
              <Button
                variant="success"
                loading={busyAction === 'APPLY'}
                onClick={handleApplyImport}
              >
                <ArrowDownToLine className="h-4 w-4" /> Import về HomeHub
              </Button>
            </div>

            {importPreview && (
              <div className="space-y-3 border-t border-ocean-border/15 pt-4">
                <div className="flex flex-wrap gap-3 text-xs">
                  <Badge variant="info">Đã quét: {importPreview.scannedRows} dòng</Badge>
                  <Badge variant="success">Hợp lệ / Đã áp dụng: {importPreview.appliedCount}</Badge>
                  <Badge variant="warning">Xung đột: {importPreview.conflictCount}</Badge>
                  <Badge variant="danger">
                    Bị từ chối (cấm sửa): {importPreview.rejectedCount}
                  </Badge>
                  <Badge variant="neutral">Không đổi: {importPreview.unchangedCount}</Badge>
                </div>
                <DataTable
                  data={importPreview.rows || []}
                  emptyTitle="Không phát hiện thay đổi nào trên Google Sheets so với HomeHub"
                  columns={[
                    {
                      key: 'stableKey',
                      title: 'Stable ID',
                      render: (r) => <strong>{r.stableKey}</strong>,
                    },
                    { key: 'sheetRowNumber', title: 'Dòng' },
                    {
                      key: 'action',
                      title: 'Trạng thái',
                      render: (r) => (
                        <Badge
                          variant={
                            r.action === 'UPDATE'
                              ? 'success'
                              : r.action === 'CONFLICT'
                                ? 'warning'
                                : 'danger'
                          }
                        >
                          {r.action}
                        </Badge>
                      ),
                    },
                    { key: 'reason', title: 'Chi tiết xử lý' },
                  ]}
                />
              </div>
            )}
          </Card>

          <Card
            title="Ma trận Allowlist theo Module"
            subtitle="Tuyệt đối không đồng bộ mật khẩu, JWT, CCCD/CMND, file hợp đồng và chứng từ riêng tư"
          >
            <DataTable
              data={accessibleModules}
              columns={[
                {
                  key: 'displayName',
                  title: 'Module',
                  render: (m) => <strong>{m.displayName}</strong>,
                },
                { key: 'sheetName', title: 'Tên Sheet' },
                {
                  key: 'readOnlyFromSheet',
                  title: 'Chiều đồng bộ',
                  render: (m) => (
                    <Badge variant={m.readOnlyFromSheet ? 'neutral' : 'info'}>
                      {m.readOnlyFromSheet ? 'Chỉ đọc (HomeHub → Sheet)' : 'Hai chiều có kiểm soát'}
                    </Badge>
                  ),
                },
                {
                  key: 'editableImportFields',
                  title: 'Trường cho phép sửa từ Sheet',
                  render: (m) =>
                    m.editableImportFields?.length
                      ? m.editableImportFields.join(', ')
                      : 'Không cho phép sửa từ Sheet',
                },
                { key: 'mappedRowCount', title: 'Đã ánh xạ' },
              ]}
            />
          </Card>
        </div>
      )}

      {tab === 'STRUCTURE' && (
        <Card
          title="Kiểm tra cấu trúc Sheet / Tab hiện có"
          subtitle="Đối chiếu Spreadsheet với các tab nghiệp vụ HomeHub — không xóa dữ liệu hoặc tab sẵn có"
        >
          {!inspectData ? (
            <div className="flex flex-wrap items-center justify-between gap-3 py-4 text-sm text-ocean-text/75">
              <span>
                Bấm &quot;Kiểm tra cấu trúc Sheet&quot; để đọc danh sách tab, cột và số dòng đang có
                trên Google Spreadsheet.
              </span>
              <Button size="sm" loading={busyAction === 'INSPECT'} onClick={handleInspect}>
                <Search className="h-4 w-4" /> Kiểm tra ngay
              </Button>
            </div>
          ) : (
            <div className="space-y-4">
              <div className="flex flex-wrap gap-2 text-xs">
                <Badge variant="info">Tab hiện có: {inspectData.existingTabCount}</Badge>
                <Badge variant="neutral">Tab chuẩn HomeHub: {inspectData.requiredTabCount}</Badge>
                <Badge variant={inspectData.missingTabCount > 0 ? 'warning' : 'success'}>
                  Còn thiếu: {inspectData.missingTabCount}
                </Badge>
                {inspectData.extraTabs?.length > 0 && (
                  <Badge variant="neutral">
                    Tab riêng được giữ nguyên: {inspectData.extraTabs.join(', ')}
                  </Badge>
                )}
              </div>

              <DataTable
                data={inspectData.modules || []}
                columns={[
                  {
                    key: 'displayName',
                    title: 'Module',
                    render: (m) => <strong>{m.displayName}</strong>,
                  },
                  { key: 'sheetName', title: 'Tên Tab' },
                  {
                    key: 'existsInSpreadsheet',
                    title: 'Trạng thái Tab',
                    render: (m) => (
                      <Badge variant={m.existsInSpreadsheet ? 'success' : 'warning'}>
                        {m.existsInSpreadsheet ? 'Đã có' : 'Chưa có'}
                      </Badge>
                    ),
                  },
                  { key: 'existingRowCount', title: 'Số dòng hiện có' },
                  { key: 'unmappedExistingRowCount', title: 'Dòng chưa ánh xạ (giữ nguyên)' },
                  {
                    key: 'missingHeaders',
                    title: 'Cột còn thiếu',
                    render: (m) =>
                      m.missingHeaders?.length ? m.missingHeaders.join(', ') : 'Đầy đủ',
                  },
                ]}
              />
            </div>
          )}
        </Card>
      )}

      {tab === 'CONFLICTS' && canViewConflicts && (
        <Card
          title="Xung đột dữ liệu hai chiều"
          subtitle="Không tự ý ghi đè khi HomeHub và Google Sheets thay đổi đồng thời"
        >
          <DataTable
            data={conflicts}
            emptyTitle="Không có xung đột nào đang chờ xử lý"
            columns={[
              {
                key: 'stableKey',
                title: 'Khóa đối chiếu',
                render: (c) => <strong>{c.stableKey}</strong>,
              },
              { key: 'moduleName', title: 'Module' },
              { key: 'localVersion', title: 'Version HomeHub' },
              { key: 'remoteVersion', title: 'Version Sheet' },
              {
                key: 'createdAt',
                title: 'Phát hiện lúc',
                render: (c) => formatDateTime(c.createdAt),
              },
              {
                key: 'actions',
                title: 'Thao tác',
                render: (c) =>
                  isAdmin ? (
                    <Button size="sm" onClick={() => setResolvingConflict(c)}>
                      <AlertTriangle className="h-3.5 w-3.5" /> Xử lý xung đột
                    </Button>
                  ) : (
                    <Badge variant="warning">Chờ Admin xử lý</Badge>
                  ),
              },
            ]}
          />
        </Card>
      )}

      {tab === 'LOGS' && (
        <Card title="Lịch sử đồng bộ Google Sheets">
          <DataTable
            data={logs}
            emptyTitle="Chưa có lịch sử đồng bộ"
            columns={[
              { key: 'startedAt', title: 'Thời gian', render: (l) => formatDateTime(l.startedAt) },
              {
                key: 'moduleName',
                title: 'Module',
                render: (l) => <strong>{l.moduleName}</strong>,
              },
              { key: 'sheetName', title: 'Sheet' },
              {
                key: 'direction',
                title: 'Hướng',
                render: (l) => DIRECTION_LABELS[l.direction] || l.direction,
              },
              {
                key: 'syncMode',
                title: 'Chế độ',
                render: (l) => SYNC_MODE_LABELS[l.syncMode] || l.syncMode,
              },
              {
                key: 'counts',
                title: 'Thành công / Lỗi',
                render: (l) => `${l.successCount} / ${l.failedCount}`,
              },
              {
                key: 'status',
                title: 'Kết quả',
                render: (l) => (
                  <Badge
                    variant={
                      l.status === 'SUCCESS'
                        ? 'success'
                        : l.status === 'PARTIAL'
                          ? 'warning'
                          : 'danger'
                    }
                  >
                    {l.status}
                  </Badge>
                ),
              },
              { key: 'errorMessage', title: 'Thông tin lỗi', render: (l) => l.errorMessage || '—' },
            ]}
          />
          <Pagination
            page={logPage}
            totalPages={logTotalPages}
            totalElements={logTotalElements}
            onPageChange={(p) => loadAll(p)}
          />
        </Card>
      )}

      {tab === 'CONFIG' && isAdmin && (
        <Card
          title="Cấu hình kết nối Google Sheets"
          subtitle="Service Account JSON luôn cấu hình qua biến môi trường Render/Server (không nhập secret trên trình duyệt)"
        >
          <form onSubmit={handleSaveConfig} className="space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <Input
                label="Google Spreadsheet ID (mặc định đọc từ ENV GOOGLE_SHEETS_SPREADSHEET_ID)"
                placeholder="Để trống để dùng biến môi trường GOOGLE_SHEETS_SPREADSHEET_ID"
                value={cfgForm.spreadsheetId}
                onChange={(e) => setCfgForm({ ...cfgForm, spreadsheetId: e.target.value })}
              />
              <Input
                label="Tên Spreadsheet hiển thị"
                value={cfgForm.spreadsheetName}
                onChange={(e) => setCfgForm({ ...cfgForm, spreadsheetName: e.target.value })}
              />
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <Select
                label="Chế độ đồng bộ"
                value={cfgForm.syncMode}
                onChange={(e) => setCfgForm({ ...cfgForm, syncMode: e.target.value })}
              >
                <option value="MANUAL">Thủ công (MANUAL)</option>
                <option value="AUTO">Tự động theo Outbox (AUTO)</option>
                <option value="SCHEDULED">Định kỳ theo lịch (SCHEDULED)</option>
              </Select>
              <Input
                label="Chu kỳ đồng bộ (giây)"
                type="number"
                min={30}
                max={86400}
                value={cfgForm.syncIntervalSeconds}
                onChange={(e) =>
                  setCfgForm({ ...cfgForm, syncIntervalSeconds: Number(e.target.value) })
                }
              />
            </div>

            <div className="flex flex-wrap gap-6">
              <Checkbox
                label="Bật tích hợp Google Sheets"
                checked={cfgForm.enabled}
                onChange={(e) => setCfgForm({ ...cfgForm, enabled: e.target.checked })}
              />
              <Checkbox
                label="Tạm dừng hàng đợi đồng bộ nền"
                checked={cfgForm.paused}
                onChange={(e) => setCfgForm({ ...cfgForm, paused: e.target.checked })}
              />
            </div>

            <div className="space-y-2">
              <div className="text-sm font-medium text-ocean-text flex items-center gap-1.5">
                <Settings2 className="h-4 w-4 text-ocean-primary" /> Chọn module tham gia đồng bộ tự
                động
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-2 bg-ocean-surface/60 p-3 rounded-lg">
                {(overview.modules || []).map((m) => (
                  <Checkbox
                    key={m.moduleName}
                    label={m.displayName}
                    checked={cfgForm.enabledModules.includes(m.moduleName)}
                    onChange={(e) => {
                      const next = e.target.checked
                        ? [...cfgForm.enabledModules, m.moduleName]
                        : cfgForm.enabledModules.filter((x) => x !== m.moduleName);
                      setCfgForm({ ...cfgForm, enabledModules: next });
                    }}
                  />
                ))}
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
              <Button type="submit" loading={busyAction === 'SAVE_CONFIG'}>
                <Save className="h-4 w-4" /> Lưu cấu hình
              </Button>
            </div>
          </form>
        </Card>
      )}

      <Modal
        open={Boolean(resolvingConflict)}
        onClose={() => setResolvingConflict(null)}
        title={
          resolvingConflict ? `Xử lý xung đột: ${resolvingConflict.stableKey}` : 'Xử lý xung đột'
        }
        maxWidth="max-w-3xl"
      >
        {resolvingConflict && (
          <div className="space-y-4 text-xs">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="rounded-lg border border-ocean-border/20 p-3 bg-ocean-surface/60">
                <div className="font-semibold text-ocean-primary-strong mb-1">
                  Dữ liệu hiện tại trên HomeHub
                </div>
                <pre className="whitespace-pre-wrap break-all font-mono text-[11px]">
                  {resolvingConflict.localSnapshotJson}
                </pre>
              </div>
              <div className="rounded-lg border border-amber-300 p-3 bg-amber-50/60">
                <div className="font-semibold text-amber-800 mb-1">
                  Dữ liệu đọc từ Google Sheets
                </div>
                <pre className="whitespace-pre-wrap break-all font-mono text-[11px]">
                  {resolvingConflict.remoteSnapshotJson}
                </pre>
              </div>
            </div>

            <Input
              label="Ghi chú xử lý xung đột"
              value={resolveNote}
              onChange={(e) => setResolveNote(e.target.value)}
            />

            <div className="flex flex-wrap justify-end gap-2 pt-2">
              <Button
                size="sm"
                variant="secondary"
                loading={busyAction === 'RESOLVE'}
                onClick={() => handleResolveConflict('DISMISS')}
              >
                Bỏ qua
              </Button>
              <Button
                size="sm"
                variant="primary"
                loading={busyAction === 'RESOLVE'}
                onClick={() => handleResolveConflict('KEEP_HOMEHUB')}
              >
                Giữ dữ liệu HomeHub
              </Button>
              <Button
                size="sm"
                variant="success"
                loading={busyAction === 'RESOLVE'}
                onClick={() => handleResolveConflict('APPLY_SHEET')}
              >
                Áp dụng từ Google Sheets
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}

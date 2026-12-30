import {
  AlertTriangle,
  ArrowDownToLine,
  ArrowLeftRight,
  ArrowUpFromLine,
  Eye,
  RefreshCw,
  Save,
  Search,
} from 'lucide-react';
import { formatDateTime } from '../../../utils/formatters';
import { Badge, Button, Card, Checkbox, Input, Select } from '../../../components/ui';
import { DataTable, Pagination } from '../../../components/data-table';
import { Modal } from '../../../components/modal';

export function GoogleSheetsTabs({
  DIRECTION_LABELS,
  SYNC_MODE_LABELS,
  Settings2,
  accessibleModules,
  busyAction,
  canViewConflicts,
  cfgForm,
  conflicts,
  handleApplyImport,
  handleInspect,
  handlePreviewImport,
  handleResolveConflict,
  handleSaveConfig,
  handleSync,
  importPreview,
  inspectData,
  isAdmin,
  loadAll,
  logPage,
  logTotalElements,
  logTotalPages,
  logs,
  overview,
  resolveNote,
  resolvingConflict,
  selectedModule,
  setCfgForm,
  setImportPreview,
  setResolveNote,
  setResolvingConflict,
  setSelectedModule,
  tab,
}) {
  return (
    <>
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
    </>
  );
}

import { useCallback, useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  CalendarPlus,
  CheckCircle2,
  Edit2,
  Eye,
  FileCheck2,
  FileWarning,
  Plus,
  Search,
  XCircle,
} from 'lucide-react';
import { buildingApi, contractsApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { confirmDanger, confirmAction } from '../../utils/swal';
import { fileAdapter } from '../../platform';
import { extractApiError, formatDate } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, StatCard } from '../../components/ui';
import { DataTable, Pagination } from '../../components/data-table';
import { ContractModals } from './contracts/contract-modals';

const CONTRACT_TYPE_LABELS = {
  SALE: 'Hợp đồng mua bán',
  RENT: 'Hợp đồng thuê',
  OTHER: 'Hợp đồng khác',
};

const CONTRACT_STATUS_META = {
  DRAFT: { label: 'Bản nháp', variant: 'neutral' },
  PENDING: { label: 'Chờ xác minh', variant: 'warning' },
  NEED_MORE_INFO: { label: 'Cần bổ sung', variant: 'warning' },
  ACTIVE: { label: 'Đang hiệu lực', variant: 'success' },
  EXPIRED: { label: 'Đã hết hạn', variant: 'danger' },
  TERMINATED: { label: 'Đã chấm dứt', variant: 'neutral' },
  REJECTED: { label: 'Bị từ chối', variant: 'danger' },
};

const SIGNER_ROLE_LABELS = {
  BUYER: 'Người mua / Chủ sở hữu',
  TENANT: 'Người thuê',
  REPRESENTATIVE: 'Người đại diện',
  OTHER: 'Khác',
};

function renderWarningBadge(contract) {
  if (!contract?.warningLevel) return null;
  if (contract.warningLevel === 'EXPIRED') {
    return <Badge variant="danger">Hết hạn</Badge>;
  }
  if (contract.warningLevel.startsWith('EXPIRING_')) {
    return <Badge variant="warning">Sắp hết hạn ({contract.daysRemaining} ngày)</Badge>;
  }
  if (contract.warningLevel === 'PENDING_VERIFY') {
    return <Badge variant="info">Chưa xác minh</Badge>;
  }
  if (contract.warningLevel === 'REJECTED') {
    return <Badge variant="danger">Bị từ chối</Badge>;
  }
  return null;
}

export function ContractsPage({ residentMode = false }) {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const canManage = !residentMode && hasAnyRole(['ADMIN', 'MANAGER']);

  const [contracts, setContracts] = useState([]);
  const [apartments, setApartments] = useState([]);
  const [residents, setResidents] = useState([]);
  const [alerts, setAlerts] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [filters, setFilters] = useState({
    keyword: '',
    apartmentId: '',
    contractType: '',
    status: '',
    startFrom: '',
    startTo: '',
  });

  const [formOpen, setFormOpen] = useState(false);
  const [editingContract, setEditingContract] = useState(null);
  const [pendingFile, setPendingFile] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({
    contractCode: '',
    contractType: 'SALE',
    apartmentId: '',
    signerResidentId: '',
    signerName: '',
    signerPhone: '',
    signerEmail: '',
    signerIdCard: '',
    signerRole: 'BUYER',
    signedDate: new Date().toISOString().slice(0, 10),
    startDate: new Date().toISOString().slice(0, 10),
    endDate: '',
    contractValue: '',
    alsoResiding: true,
    ownershipPercentage: '100',
    note: '',
    submitForVerification: true,
  });

  const [detail, setDetail] = useState(null);
  const [previewUrl, setPreviewUrl] = useState(null);
  const [previewBlob, setPreviewBlob] = useState(null);
  const [previewMime, setPreviewMime] = useState('');
  const [previewLoading, setPreviewLoading] = useState(false);

  const [reasonModal, setReasonModal] = useState({
    open: false,
    mode: '',
    contractId: null,
    reason: '',
  });
  const [extendModal, setExtendModal] = useState({
    open: false,
    contractId: null,
    newEndDate: '',
    note: '',
  });
  const filtersRef = useRef(filters);
  filtersRef.current = filters;

  const loadData = useCallback(
    async (p = 0) => {
      setLoading(true);
      setError('');
      try {
        if (residentMode) {
          const list = await contractsApi.myContracts();
          setContracts(list || []);
          setTotalElements((list || []).length);
          setTotalPages(1);
        } else {
          const activeFilters = filtersRef.current;
          const [res, alertRes] = await Promise.all([
            contractsApi.list({
              keyword: activeFilters.keyword || undefined,
              apartmentId: activeFilters.apartmentId || undefined,
              contractType: activeFilters.contractType || undefined,
              status: activeFilters.status || undefined,
              startFrom: activeFilters.startFrom || undefined,
              startTo: activeFilters.startTo || undefined,
              page: p,
              size: 10,
            }),
            contractsApi.alertsSummary(),
          ]);
          setContracts(res.content || []);
          setPage(res.page ?? p);
          setTotalPages(res.totalPages || 0);
          setTotalElements(res.totalElements || 0);
          setAlerts(alertRes);
        }
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [residentMode],
  );

  useEffect(() => {
    loadData(0);
    if (!residentMode) {
      Promise.all([
        buildingApi.apartments({ page: 0, size: 200 }).catch(() => ({ content: [] })),
        buildingApi
          .residents({ page: 0, size: 200, status: 'ACTIVE' })
          .catch(() => ({ content: [] })),
      ]).then(([aptPage, resPage]) => {
        setApartments(aptPage?.content || []);
        setResidents(resPage?.content || []);
      });
    }
  }, [residentMode, loadData]);

  useEffect(() => {
    return () => {
      if (previewUrl) window.URL.revokeObjectURL(previewUrl);
    };
  }, [previewUrl]);

  const openCreateModal = () => {
    setEditingContract(null);
    setPendingFile(null);
    setForm({
      contractCode: `HD-${new Date().getFullYear()}-${String(Math.floor(1000 + Math.random() * 9000))}`,
      contractType: 'SALE',
      apartmentId: apartments[0]?.id || '',
      signerResidentId: '',
      signerName: '',
      signerPhone: '',
      signerEmail: '',
      signerIdCard: '',
      signerRole: 'BUYER',
      signedDate: new Date().toISOString().slice(0, 10),
      startDate: new Date().toISOString().slice(0, 10),
      endDate: '',
      contractValue: '',
      alsoResiding: true,
      ownershipPercentage: '100',
      note: '',
      submitForVerification: true,
    });
    setFormOpen(true);
  };

  const openEditModal = (c) => {
    setEditingContract(c);
    setPendingFile(null);
    setForm({
      contractCode: c.contractCode || '',
      contractType: c.contractType || 'SALE',
      apartmentId: c.apartmentId || '',
      signerResidentId: c.signerResidentId || '',
      signerName: c.signerName || '',
      signerPhone: c.signerPhone || '',
      signerEmail: c.signerEmail || '',
      signerIdCard: '',
      signerRole: c.signerRole || 'BUYER',
      signedDate: c.signedDate || '',
      startDate: c.startDate || '',
      endDate: c.endDate || '',
      contractValue: c.contractValue ?? '',
      alsoResiding: c.alsoResiding ?? true,
      ownershipPercentage: c.ownershipPercentage ?? '100',
      note: c.note || '',
      submitForVerification: c.status !== 'DRAFT',
    });
    setFormOpen(true);
  };

  const handleResidentSelect = (resId) => {
    const picked = residents.find((r) => String(r.id) === String(resId));
    setForm((prev) => ({
      ...prev,
      signerResidentId: resId,
      signerName: picked ? picked.fullName : prev.signerName,
      signerPhone: picked ? picked.phone || '' : prev.signerPhone,
      signerEmail: picked ? picked.email || '' : prev.signerEmail,
    }));
  };

  const handleSaveContract = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const payload = {
        contractCode: form.contractCode,
        contractType: form.contractType,
        apartmentId: Number(form.apartmentId),
        signerResidentId: form.signerResidentId ? Number(form.signerResidentId) : null,
        signerName: form.signerName,
        signerPhone: form.signerPhone || null,
        signerEmail: form.signerEmail || null,
        signerIdCard: form.signerIdCard || null,
        signerRole: form.signerRole,
        signedDate: form.signedDate || null,
        startDate: form.startDate,
        endDate: form.endDate || null,
        contractValue: form.contractValue ? Number(form.contractValue) : null,
        alsoResiding: Boolean(form.alsoResiding),
        ownershipPercentage:
          form.contractType === 'SALE' && form.ownershipPercentage
            ? Number(form.ownershipPercentage)
            : null,
        note: form.note || null,
        submitForVerification: Boolean(form.submitForVerification),
      };

      const saved = editingContract
        ? await contractsApi.update(editingContract.id, payload)
        : await contractsApi.create(payload);

      if (pendingFile) {
        await contractsApi.uploadDocument(saved.id, pendingFile);
      }

      toast.success(editingContract ? 'Đã cập nhật hợp đồng' : 'Đã tạo hợp đồng mới');
      setFormOpen(false);
      await loadData(page);
      if (detail?.id === saved.id) {
        openDetail(saved.id);
      }
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const openDetail = async (id) => {
    if (previewUrl) {
      window.URL.revokeObjectURL(previewUrl);
      setPreviewUrl(null);
    }
    setPreviewBlob(null);
    try {
      const data = await contractsApi.get(id);
      setDetail(data);
      if (data.hasDocument) {
        setPreviewLoading(true);
        try {
          const resp = await contractsApi.downloadDocumentBlob(data.id, false);
          const mime =
            data.documentContentType || resp.headers?.['content-type'] || 'application/pdf';
          setPreviewBlob(new Blob([resp.data], { type: mime }));
          const url = window.URL.createObjectURL(resp.data);
          setPreviewUrl(url);
          setPreviewMime(mime);
        } catch {
          setPreviewBlob(null);
          setPreviewUrl(null);
        } finally {
          setPreviewLoading(false);
        }
      }
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleDownloadFile = async (c) => {
    try {
      const resp = await contractsApi.downloadDocumentBlob(c.id, true);
      const mime = c.documentContentType || resp.headers?.['content-type'] || 'application/pdf';
      const result = await fileAdapter.downloadBlobFile({
        blob: resp.data,
        fileName: c.documentFileName || `${c.contractCode}.pdf`,
        contentType: mime,
        openPrompt: fileAdapter.isNativeFileHandler(),
      });
      if (result.mode === 'native' && result.savedToDocuments) {
        toast.success(`Đã lưu hợp đồng vào ${result.savedLocation}`);
      }
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleUploadInDetail = async (file) => {
    if (!file || !detail) return;
    try {
      await contractsApi.uploadDocument(detail.id, file);
      toast.success('Đã tải lên file hợp đồng');
      await openDetail(detail.id);
      await loadData(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleVerify = async (c) => {
    const confirmed = await confirmAction({
      title: `Xác minh hợp đồng ${c.contractCode}?`,
      text:
        c.contractType === 'SALE'
          ? 'Sau khi xác minh, hệ thống sẽ liên kết người mua thành Chủ sở hữu (ApartmentOwner) của căn hộ.'
          : c.contractType === 'RENT'
            ? 'Sau khi xác minh, hệ thống sẽ ghi nhận người thuê cư trú (TENANT) đúng thời hạn hợp đồng và KHÔNG chuyển thành chủ sở hữu.'
            : 'Hợp đồng sẽ chuyển sang trạng thái Đang hiệu lực.',
      confirmText: 'Xác minh ngay',
    });
    if (!confirmed) return;

    try {
      const updated = await contractsApi.verify(c.id, {
        ownershipPercentage: c.ownershipPercentage,
        alsoResiding: c.alsoResiding,
      });
      toast.success(`Đã xác minh hợp đồng ${updated.contractCode}`);
      setDetail(updated);
      await loadData(page);
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const submitReasonAction = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      let updated;
      if (reasonModal.mode === 'REJECT') {
        updated = await contractsApi.reject(reasonModal.contractId, reasonModal.reason);
        toast.success('Đã từ chối hợp đồng');
      } else if (reasonModal.mode === 'MORE_INFO') {
        updated = await contractsApi.requestMoreInfo(reasonModal.contractId, reasonModal.reason);
        toast.success('Đã gửi yêu cầu bổ sung');
      } else if (reasonModal.mode === 'TERMINATE') {
        const ok = await confirmDanger({
          title: 'Xác nhận chấm dứt hợp đồng?',
          text: 'Quan hệ cư trú thuê gắn với hợp đồng này (nếu có) sẽ được kết thúc và giữ nguyên lịch sử.',
          confirmText: 'Chấm dứt hợp đồng',
        });
        if (!ok) {
          setSubmitting(false);
          return;
        }
        updated = await contractsApi.terminate(reasonModal.contractId, reasonModal.reason);
        toast.success('Đã chấm dứt hợp đồng');
      }
      setReasonModal({ open: false, mode: '', contractId: null, reason: '' });
      if (updated) setDetail(updated);
      await loadData(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const submitExtend = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const updated = await contractsApi.extend(extendModal.contractId, {
        newEndDate: extendModal.newEndDate,
        note: extendModal.note || null,
      });
      toast.success('Đã gia hạn hợp đồng');
      setExtendModal({ open: false, contractId: null, newEndDate: '', note: '' });
      setDetail(updated);
      await loadData(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            {residentMode ? 'Hợp đồng căn hộ của tôi' : 'Quản lý hợp đồng căn hộ'}
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            {residentMode
              ? 'Tra cứu hợp đồng mua bán, hợp đồng thuê và bản scan được bảo mật theo căn hộ của bạn'
              : 'Quản lý hợp đồng mua bán, hợp đồng thuê, lưu trữ file bảo mật và đồng bộ quan hệ sở hữu/cư trú'}
          </p>
        </div>
        {canManage && (
          <Button onClick={openCreateModal}>
            <Plus className="h-4 w-4" /> Tạo hợp đồng
          </Button>
        )}
      </div>

      {!residentMode && alerts && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <StatCard
            label="Sắp hết hạn (30/15/7 ngày)"
            value={alerts.expiringWithin30Count}
            tone="amber"
          />
          <StatCard label="Đã hết hạn" value={alerts.expiredCount} tone="rose" />
          <StatCard label="Chưa xác minh" value={alerts.pendingVerifyCount} tone="blue" />
          <StatCard label="Bị từ chối" value={alerts.rejectedCount} tone="rose" />
        </div>
      )}

      {!residentMode && (
        <Card>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              loadData(0);
            }}
            className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-3 items-end"
          >
            <div className="lg:col-span-3">
              <Input
                label="Tìm kiếm"
                placeholder="Mã HĐ, mã căn, người ký..."
                value={filters.keyword}
                onChange={(e) => setFilters({ ...filters, keyword: e.target.value })}
              />
            </div>
            <div className="lg:col-span-2">
              <Select
                label="Căn hộ"
                value={filters.apartmentId}
                onChange={(e) => setFilters({ ...filters, apartmentId: e.target.value })}
              >
                <option value="">Tất cả căn hộ</option>
                {apartments.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.apartmentCode}
                  </option>
                ))}
              </Select>
            </div>
            <div className="lg:col-span-2">
              <Select
                label="Loại hợp đồng"
                value={filters.contractType}
                onChange={(e) => setFilters({ ...filters, contractType: e.target.value })}
              >
                <option value="">Tất cả loại</option>
                {Object.entries(CONTRACT_TYPE_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
            </div>
            <div className="lg:col-span-2">
              <Select
                label="Trạng thái"
                value={filters.status}
                onChange={(e) => setFilters({ ...filters, status: e.target.value })}
              >
                <option value="">Mọi trạng thái</option>
                {Object.entries(CONTRACT_STATUS_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.label}
                  </option>
                ))}
              </Select>
            </div>
            <div className="lg:col-span-2">
              <Input
                label="Bắt đầu từ"
                type="date"
                value={filters.startFrom}
                onChange={(e) => setFilters({ ...filters, startFrom: e.target.value })}
              />
            </div>
            <div className="flex gap-2 lg:col-span-1">
              <Button type="submit" className="w-full !px-3">
                <Search className="h-4 w-4 shrink-0" /> Lọc
              </Button>
            </div>
          </form>
        </Card>
      )}

      <Card>
        <DataTable
          compact
          data={contracts}
          loading={loading}
          error={error}
          onRetry={() => loadData(page)}
          emptyTitle="Chưa có hợp đồng nào"
          columns={[
            {
              key: 'contractCode',
              title: 'Hợp đồng',
              render: (c) => (
                <div className="min-w-0 max-w-[185px]">
                  <div className="flex items-center gap-1">
                    <strong className="whitespace-nowrap text-xs text-ocean-text">
                      {c.contractCode}
                    </strong>
                    <Badge variant="info">{c.apartmentCode}</Badge>
                  </div>
                  <div className="text-xs text-ocean-text/60 truncate mt-0.5">
                    {CONTRACT_TYPE_LABELS[c.contractType] || c.contractType}
                  </div>
                </div>
              ),
            },
            {
              key: 'signerName',
              title: 'Người ký',
              render: (c) => (
                <div className="min-w-0 max-w-[120px]">
                  <div className="font-medium text-ocean-text truncate" title={c.signerName}>
                    {c.signerName}
                  </div>
                  <div className="text-xs text-ocean-text/60 truncate">
                    {SIGNER_ROLE_LABELS[c.signerRole] || c.signerRole}
                  </div>
                </div>
              ),
            },
            {
              key: 'term',
              title: 'Thời hạn',
              tdClassName: 'whitespace-nowrap',
              render: (c) => (
                <div className="text-xs">
                  <div>BĐ: {formatDate(c.startDate)}</div>
                  <div>KT: {c.endDate ? formatDate(c.endDate) : 'Không thời hạn'}</div>
                </div>
              ),
            },
            {
              key: 'status',
              title: 'Trạng thái & Cảnh báo',
              render: (c) => {
                const meta = CONTRACT_STATUS_META[c.status] || {
                  label: c.status,
                  variant: 'neutral',
                };
                return (
                  <div className="flex flex-wrap gap-1 items-center max-w-[150px]">
                    <Badge variant={meta.variant}>{meta.label}</Badge>
                    {renderWarningBadge(c)}
                  </div>
                );
              },
            },
            {
              key: 'verifiedByName',
              title: 'Người xác minh',
              render: (c) => (
                <span
                  className="block max-w-[100px] truncate text-xs"
                  title={c.verifiedByName || ''}
                >
                  {c.verifiedByName || '—'}
                </span>
              ),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (c) => (
                <div className="flex items-center gap-1">
                  <Button
                    size="sm"
                    variant="secondary"
                    className="!px-2 !gap-1"
                    onClick={() => openDetail(c.id)}
                  >
                    <Eye className="h-3.5 w-3.5 shrink-0" /> Chi tiết
                  </Button>
                  {canManage &&
                    ['DRAFT', 'PENDING', 'NEED_MORE_INFO', 'REJECTED'].includes(c.status) && (
                      <Button
                        size="sm"
                        variant="secondary"
                        className="!px-2 !gap-1"
                        onClick={() => openEditModal(c)}
                      >
                        <Edit2 className="h-3.5 w-3.5 shrink-0" /> Sửa
                      </Button>
                    )}
                </div>
              ),
            },
          ]}
        />
        {!residentMode && (
          <Pagination
            page={page}
            totalPages={totalPages}
            totalElements={totalElements}
            onPageChange={(p) => loadData(p)}
          />
        )}
      </Card>

      <ContractModals
        AlertTriangle={AlertTriangle}
        CONTRACT_STATUS_META={CONTRACT_STATUS_META}
        CONTRACT_TYPE_LABELS={CONTRACT_TYPE_LABELS}
        CalendarPlus={CalendarPlus}
        CheckCircle2={CheckCircle2}
        DataTable={DataTable}
        Eye={Eye}
        FileCheck2={FileCheck2}
        FileWarning={FileWarning}
        SIGNER_ROLE_LABELS={SIGNER_ROLE_LABELS}
        XCircle={XCircle}
        apartments={apartments}
        canManage={canManage}
        detail={detail}
        editingContract={editingContract}
        extendModal={extendModal}
        extractApiError={extractApiError}
        fileAdapter={fileAdapter}
        form={form}
        formOpen={formOpen}
        handleDownloadFile={handleDownloadFile}
        handleResidentSelect={handleResidentSelect}
        handleSaveContract={handleSaveContract}
        handleUploadInDetail={handleUploadInDetail}
        handleVerify={handleVerify}
        previewBlob={previewBlob}
        previewLoading={previewLoading}
        previewMime={previewMime}
        previewUrl={previewUrl}
        reasonModal={reasonModal}
        renderWarningBadge={renderWarningBadge}
        residents={residents}
        setDetail={setDetail}
        setExtendModal={setExtendModal}
        setForm={setForm}
        setFormOpen={setFormOpen}
        setPendingFile={setPendingFile}
        setReasonModal={setReasonModal}
        submitExtend={submitExtend}
        submitReasonAction={submitReasonAction}
        submitting={submitting}
        toast={toast}
      />
    </div>
  );
}

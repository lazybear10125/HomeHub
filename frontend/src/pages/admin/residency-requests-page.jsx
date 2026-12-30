import { useCallback, useEffect, useState } from 'react';
import {
  CheckCircle2,
  Clock,
  Download,
  Eye,
  FileWarning,
  Search,
  UserPlus,
  XCircle,
} from 'lucide-react';
import { buildingApi, residencyApi } from '../../services/endpoints';
import { useDebounce } from '../../hooks/use-debounce';
import {
  DOCUMENT_TYPE_LABELS,
  OWNERSHIP_TYPE_LABELS,
  REGISTRATION_CHANNEL_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  extractApiError,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { fileAdapter } from '../../platform';
import { Badge, Button, Card, Input, Select, Textarea } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { Modal } from '../../components/modal';

export function ResidencyRequestsPage() {
  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [requestType, setRequestType] = useState('');
  const [statusFilter, setStatusFilter] = useState('PENDING');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [detail, setDetail] = useState(null);
  const [actionMode, setActionMode] = useState(null); // null | 'REJECT' | 'MORE_INFO'
  const [actionReason, setActionReason] = useState('');
  const [processing, setProcessing] = useState(false);

  const [buildings, setBuildings] = useState([]);
  const [offlineOpen, setOfflineOpen] = useState(false);
  const [offlineLookupMode, setOfflineLookupMode] = useState('CODE'); // 'CODE' | 'LOCATION'
  const [offlineCode, setOfflineCode] = useState('');
  const [offlineFloorInput, setOfflineFloorInput] = useState('');
  const [offlineBuildingId, setOfflineBuildingId] = useState('');
  const [offlineAptNum, setOfflineAptNum] = useState('');
  const [offlineAptInfo, setOfflineAptInfo] = useState(null);
  const [offlineAptLoading, setOfflineAptLoading] = useState(false);
  const [offlineForm, setOfflineForm] = useState({
    fullName: '',
    phone: '',
    email: '',
    idCardNumber: '',
    requestType: 'OWNERSHIP',
    alsoResiding: true,
    ownershipType: 'SOLE',
    ownershipPercentage: '100',
    ownershipCertificateNo: '',
    landlordName: '',
    landlordPhone: '',
    sponsorName: '',
    startDate: new Date().toISOString().slice(0, 10),
    endDate: '',
    note: '',
  });
  const [offlineSubmitting, setOfflineSubmitting] = useState(false);

  const debouncedKeyword = useDebounce(keyword);

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const res = await residencyApi.managerRequests({
          keyword: debouncedKeyword || undefined,
          requestType: requestType || undefined,
          status: statusFilter || undefined,
          page: targetPage,
          size: 10,
        });
        setItems(res.content || []);
        setPage(res.page);
        setTotalPages(res.totalPages);
        setTotalElements(res.totalElements);
      } catch (err) {
        setError(extractApiError(err));
      } finally {
        setLoading(false);
      }
    },
    [debouncedKeyword, requestType, statusFilter],
  );

  useEffect(() => {
    buildingApi
      .buildings()
      .then(setBuildings)
      .catch(() => {});
  }, []);

  useEffect(() => {
    load(0);
  }, [load]);

  const openDetail = async (id) => {
    try {
      setDetail(await residencyApi.managerRequestDetail(id));
      setActionMode(null);
      setActionReason('');
    } catch (err) {
      authToast.error(mapAuthApiError(err));
    }
  };

  const openOfflineModal = () => {
    setOfflineAptInfo(null);
    setOfflineCode('');
    setOfflineFloorInput('');
    setOfflineBuildingId(buildings[0]?.id ? String(buildings[0].id) : '');
    setOfflineAptNum('');
    setOfflineForm({
      fullName: '',
      phone: '',
      email: '',
      idCardNumber: '',
      requestType: 'OWNERSHIP',
      alsoResiding: true,
      ownershipType: 'SOLE',
      ownershipPercentage: '100',
      ownershipCertificateNo: '',
      landlordName: '',
      landlordPhone: '',
      sponsorName: '',
      startDate: new Date().toISOString().slice(0, 10),
      endDate: '',
      note: '',
    });
    setOfflineOpen(true);
  };

  const handleLookupOfflineApartment = async () => {
    setOfflineAptLoading(true);
    setOfflineAptInfo(null);
    try {
      let info;
      if (offlineLookupMode === 'CODE') {
        if (!offlineCode.trim()) {
          authToast.error('Vui lòng nhập mã căn hộ');
          setOfflineAptLoading(false);
          return;
        }
        info = await residencyApi.lookupApartmentByCode(
          offlineCode.trim().toUpperCase(),
          offlineFloorInput ? Number(offlineFloorInput) : undefined,
        );
      } else {
        if (!offlineBuildingId || !offlineFloorInput || !offlineAptNum.trim()) {
          authToast.error('Vui lòng chọn tòa nhà, nhập số tầng và số căn hộ');
          setOfflineAptLoading(false);
          return;
        }
        info = await residencyApi.lookupApartmentByLocation(
          Number(offlineBuildingId),
          Number(offlineFloorInput),
          offlineAptNum.trim(),
        );
      }
      setOfflineAptInfo(info);
      authToast.success(`Đã xác định căn hộ ${info.apartmentCode}`);
    } catch (err) {
      authToast.error(mapAuthApiError(err));
    } finally {
      setOfflineAptLoading(false);
    }
  };

  const handleOfflineSubmit = async (e) => {
    e.preventDefault();
    if (!offlineAptInfo) {
      await authAlert.error({
        title: 'Chưa xác định căn hộ',
        text: 'Vui lòng tra cứu căn hộ hợp lệ trước khi tiếp nhận hồ sơ.',
      });
      return;
    }
    setOfflineSubmitting(true);
    try {
      const payload = {
        apartmentId: offlineAptInfo.id,
        apartmentCode: offlineAptInfo.apartmentCode,
        fullName: offlineForm.fullName.trim(),
        phone: offlineForm.phone.trim(),
        email: offlineForm.email.trim() || undefined,
        idCardNumber: offlineForm.idCardNumber.trim() || undefined,
        requestType: offlineForm.requestType,
        alsoResiding: offlineForm.requestType === 'OWNERSHIP' ? offlineForm.alsoResiding : false,
        ownershipType:
          offlineForm.requestType === 'OWNERSHIP' ? offlineForm.ownershipType : undefined,
        ownershipPercentage:
          offlineForm.requestType === 'OWNERSHIP'
            ? Number(offlineForm.ownershipType === 'SOLE' ? 100 : offlineForm.ownershipPercentage)
            : undefined,
        ownershipCertificateNo: offlineForm.ownershipCertificateNo.trim() || undefined,
        landlordName: offlineForm.landlordName.trim() || undefined,
        landlordPhone: offlineForm.landlordPhone.trim() || undefined,
        sponsorName: offlineForm.sponsorName.trim() || undefined,
        startDate: offlineForm.startDate,
        endDate: offlineForm.endDate || undefined,
        note: offlineForm.note.trim() || undefined,
      };
      const created = await residencyApi.createOfflineRequest(payload);
      setOfflineOpen(false);
      await authAlert.success({
        title: 'Đã tiếp nhận hồ sơ trực tiếp',
        text: `Hồ sơ cho ${created.residentName} tại căn hộ ${created.apartmentCode} đang ở trạng thái Chờ xác minh (PENDING). Vui lòng kiểm tra và phê duyệt để kích hoạt quyền truy cập.`,
      });
      setStatusFilter('PENDING');
      load(0);
    } catch (err) {
      await authAlert.error({
        title: 'Không thể tiếp nhận hồ sơ',
        text: mapAuthApiError(err),
      });
    } finally {
      setOfflineSubmitting(false);
    }
  };

  const handleApprove = async (req) => {
    const confirmed = await authAlert.confirm({
      title: `Phê duyệt hồ sơ căn hộ ${req.apartmentCode}?`,
      text: `Xác nhận phê duyệt yêu cầu ${RESIDENCY_REQUEST_TYPE_LABELS[req.requestType]} của cư dân ${req.residentName}.`,
      confirmButtonText: 'Phê duyệt',
      cancelButtonText: 'Kiểm tra lại',
    });
    if (!confirmed) return;

    setProcessing(true);
    try {
      const updated = await residencyApi.approveRequest(req.id);
      setDetail(updated);
      await authAlert.success({
        title: 'Phê duyệt thành công',
        text: `Đã tạo quan hệ ${RESIDENCY_REQUEST_TYPE_LABELS[req.requestType]} cho ${req.residentName} tại căn hộ ${req.apartmentCode}.`,
      });
      load(page);
    } catch (err) {
      await authAlert.error({
        title: 'Không thể phê duyệt',
        text: mapAuthApiError(err),
      });
    } finally {
      setProcessing(false);
    }
  };

  const handleReasonSubmit = async (e) => {
    e.preventDefault();
    if (!actionReason.trim()) {
      await authAlert.error({
        title: 'Thiếu nội dung lý do',
        text: 'Vui lòng nhập rõ lý do hoặc thông tin cần bổ sung.',
      });
      return;
    }

    setProcessing(true);
    try {
      const updated =
        actionMode === 'MORE_INFO'
          ? await residencyApi.requestMoreInfo(detail.id, actionReason.trim())
          : await residencyApi.rejectRequest(detail.id, actionReason.trim());
      setDetail(updated);
      setActionMode(null);
      await authAlert.success({
        title: actionMode === 'MORE_INFO' ? 'Đã yêu cầu bổ sung thông tin' : 'Đã từ chối hồ sơ',
        text: 'Thông báo kèm ghi chú của Ban quản lý đã được gửi tới cư dân.',
      });
      load(page);
    } catch (err) {
      await authAlert.error({
        title: 'Thao tác thất bại',
        text: mapAuthApiError(err),
      });
    } finally {
      setProcessing(false);
    }
  };

  const handleExpireTenancies = async () => {
    const confirmed = await authAlert.confirm({
      title: 'Kiểm tra hợp đồng thuê hết hạn?',
      text: 'Hệ thống sẽ rà soát các hợp đồng thuê quá hạn và chuyển trạng thái cư trú sang EXPIRED (giữ nguyên lịch sử và quyền sở hữu).',
      confirmButtonText: 'Thực hiện',
    });
    if (!confirmed) return;

    try {
      const res = await residencyApi.expireOverdueTenancies();
      await authAlert.success({
        title: 'Đã cập nhật hợp đồng thuê',
        text: `Có ${res?.expiredCount || 0} hợp đồng thuê quá hạn đã được cập nhật.`,
      });
    } catch (err) {
      await authAlert.error({
        title: 'Lỗi cập nhật',
        text: mapAuthApiError(err),
      });
    }
  };

  const handleDownloadProtectedDocument = async (doc) => {
    try {
      const response = await residencyApi.downloadDocumentBlob(doc.id);
      const contentType =
        doc.contentType || response.headers?.['content-type'] || 'application/pdf';
      const result = await fileAdapter.downloadBlobFile({
        blob: response.data,
        fileName: doc.fileName || `document-${doc.id}`,
        contentType,
        openPrompt: fileAdapter.isNativeFileHandler(),
      });
      if (result.mode === 'native' && result.savedToDocuments) {
        authToast.success(`Đã lưu vào ${result.savedLocation}`);
      }
    } catch (err) {
      await authAlert.error({
        title: 'Không thể tải tài liệu',
        text: mapAuthApiError(err),
      });
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Xác minh hồ sơ cư trú & sở hữu</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Kiểm tra tài liệu pháp lý, phê duyệt hoặc từ chối yêu cầu liên kết căn hộ của cư dân
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" onClick={handleExpireTenancies}>
            <Clock className="h-4 w-4" /> Rà soát HĐ thuê hết hạn
          </Button>
          <Button onClick={openOfflineModal}>
            <UserPlus className="h-4 w-4" /> Tiếp nhận tại văn phòng (OFFLINE)
          </Button>
        </div>
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm tên cư dân, email, SĐT, mã căn hộ..."
        >
          <Select
            value={requestType}
            onChange={(e) => setRequestType(e.target.value)}
            className="w-48"
          >
            <option value="">Tất cả loại yêu cầu</option>
            {Object.entries(RESIDENCY_REQUEST_TYPE_LABELS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </Select>

          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Tất cả trạng thái</option>
            {Object.entries(RESIDENCY_REQUEST_STATUS_META).map(([k, v]) => (
              <option key={k} value={k}>
                {v.label}
              </option>
            ))}
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          data={items}
          emptyTitle="Không có hồ sơ phù hợp"
          emptyDescription="Chưa có yêu cầu liên kết căn hộ nào khớp với bộ lọc hiện tại."
          columns={[
            {
              key: 'residentName',
              title: 'Cư dân',
              render: (r) => (
                <div>
                  <div className="font-semibold text-ocean-text">{r.residentName}</div>
                  <div className="text-xs text-ocean-text/60">
                    {r.residentPhone} {r.residentEmail ? `· ${r.residentEmail}` : ''}
                  </div>
                </div>
              ),
            },
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              render: (r) => (
                <div>
                  <div className="font-semibold">{r.apartmentCode}</div>
                  <div className="text-xs text-ocean-text/60">{r.floorName}</div>
                </div>
              ),
            },
            {
              key: 'requestType',
              title: 'Loại hồ sơ',
              render: (r) => (
                <div>
                  <div className="font-medium">{RESIDENCY_REQUEST_TYPE_LABELS[r.requestType]}</div>
                  <div className="text-xs text-ocean-text/60">
                    {r.requestType === 'OWNERSHIP'
                      ? `${r.alsoResiding ? 'Sở hữu + cư trú' : 'Chỉ sở hữu'} · ${r.ownershipPercentage ?? 100}%`
                      : r.requestType === 'TENANCY'
                        ? `${formatDate(r.startDate)} → ${formatDate(r.endDate)}`
                        : `Từ ${formatDate(r.startDate)}${r.sponsorName ? ` · BL: ${r.sponsorName}` : ''}`}
                  </div>
                  <div className="text-[11px] text-ocean-primary mt-0.5">
                    {REGISTRATION_CHANNEL_LABELS[r.channel] || r.channel || 'Trực tuyến'}
                  </div>
                </div>
              ),
            },
            {
              key: 'documents',
              title: 'Tài liệu',
              render: (r) => `${r.documents?.length || 0} tệp`,
            },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (r) => {
                const meta = RESIDENCY_REQUEST_STATUS_META[r.status] || {
                  label: r.status,
                  variant: 'neutral',
                };
                return <Badge variant={meta.variant}>{meta.label}</Badge>;
              },
            },
            {
              key: 'submittedAt',
              title: 'Ngày gửi',
              render: (r) => formatDateTime(r.submittedAt),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (r) => (
                <Button
                  size="sm"
                  variant="secondary"
                  className="!px-2 !gap-1"
                  onClick={() => openDetail(r.id)}
                >
                  <Eye className="h-3.5 w-3.5 shrink-0" /> Kiểm tra
                </Button>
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

      {/* Modal: Review Detail */}
      <Modal
        open={Boolean(detail)}
        onClose={() => setDetail(null)}
        title={`Hồ sơ xác minh — ${detail?.apartmentCode || ''}`}
        maxWidth="max-w-3xl"
      >
        {detail && (
          <div className="space-y-5 text-sm">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-4">
              <div className="space-y-1">
                <div className="text-xs uppercase font-semibold text-ocean-text/60">
                  Thông tin người đăng ký
                </div>
                <div>
                  <strong>{detail.residentName}</strong>
                </div>
                <div className="text-xs text-ocean-text/75">
                  SĐT: {detail.residentPhone} · Email: {detail.residentEmail || '—'}
                </div>
                <div className="text-xs text-ocean-text/75">
                  CCCD khai báo:{' '}
                  {detail.idCardNumber || detail.residentIdCardNumber || 'Chưa cung cấp'}
                </div>
              </div>

              <div className="space-y-1">
                <div className="text-xs uppercase font-semibold text-ocean-text/60">
                  Thông tin căn hộ & quan hệ
                </div>
                <div>
                  Căn hộ <strong>{detail.apartmentCode}</strong> (
                  {detail.buildingName ? `${detail.buildingName} · ` : ''}
                  {detail.floorName})
                </div>
                <div className="text-xs text-ocean-text/75">
                  Loại: <strong>{RESIDENCY_REQUEST_TYPE_LABELS[detail.requestType]}</strong>
                  {detail.requestType === 'OWNERSHIP' &&
                    ` (${OWNERSHIP_TYPE_LABELS[detail.ownershipType] || 'Chủ sở hữu'} · ${detail.ownershipPercentage ?? 100}%)`}
                </div>
                <div className="text-xs text-ocean-text/75">
                  Kênh đăng ký:{' '}
                  <strong>{REGISTRATION_CHANNEL_LABELS[detail.channel] || 'Trực tuyến'}</strong>
                  {detail.createdByName ? ` · Người lập: ${detail.createdByName}` : ''}
                </div>
                <div className="text-xs text-ocean-text/75">
                  Từ ngày: {formatDate(detail.startDate)}
                  {detail.endDate ? ` · Đến: ${formatDate(detail.endDate)}` : ''}
                </div>
                {detail.sponsorName && (
                  <div className="text-xs text-ocean-text/75">
                    Chủ hộ bảo lãnh: <strong>{detail.sponsorName}</strong>
                  </div>
                )}
                {detail.requestType === 'OWNERSHIP' && (
                  <div className="text-xs text-ocean-text/75">
                    Sinh sống tại căn hộ:{' '}
                    <strong>{detail.alsoResiding ? 'Có' : 'Không (chỉ đứng tên sở hữu)'}</strong>
                  </div>
                )}
                {detail.landlordName && (
                  <div className="text-xs text-ocean-text/75">
                    Bên cho thuê: {detail.landlordName}{' '}
                    {detail.landlordPhone ? `(${detail.landlordPhone})` : ''}
                  </div>
                )}
                {detail.ownershipCertificateNo && (
                  <div className="text-xs text-ocean-text/75">
                    Số GCN / HĐMB: {detail.ownershipCertificateNo}
                  </div>
                )}
              </div>
            </div>

            {detail.note && (
              <div className="rounded-lg border border-ocean-border/15 px-3.5 py-2.5 text-xs text-ocean-text/80">
                <strong>Ghi chú cư dân:</strong> {detail.note}
              </div>
            )}

            {detail.rejectionReason && (
              <div className="rounded-lg border border-semantic-danger/30 bg-red-50 px-3.5 py-2.5 text-xs text-semantic-danger">
                <strong>Lý do từ chối trước đó:</strong> {detail.rejectionReason}
              </div>
            )}

            <div>
              <h4 className="font-semibold text-ocean-text mb-2">
                Tài liệu xác minh ({detail.documents?.length || 0})
              </h4>
              {detail.documents?.length > 0 ? (
                <div className="space-y-2">
                  {detail.documents.map((doc) => (
                    <div
                      key={doc.id}
                      className="flex items-center justify-between gap-3 rounded-lg border border-ocean-border/15 px-3 py-2"
                    >
                      <div className="min-w-0">
                        <div className="font-medium truncate">{doc.fileName}</div>
                        <div className="text-xs text-ocean-text/60">
                          {DOCUMENT_TYPE_LABELS[doc.documentType] || doc.documentType} ·{' '}
                          {Math.max(1, Math.round((doc.fileSize || 0) / 1024))} KB · Tải lên{' '}
                          {formatDateTime(doc.uploadedAt)}
                        </div>
                      </div>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => handleDownloadProtectedDocument(doc)}
                      >
                        <Download className="h-3.5 w-3.5" /> Xem / Tải
                      </Button>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-ocean-text/60">Chưa có tài liệu đính kèm nào.</p>
              )}
            </div>

            {detail.logs?.length > 0 && (
              <div>
                <h4 className="font-semibold text-ocean-text mb-2">Lịch sử xử lý</h4>
                <div className="space-y-1.5 max-h-40 overflow-y-auto">
                  {detail.logs.map((l) => (
                    <div
                      key={l.id}
                      className="text-xs border-l-2 border-ocean-primary/40 pl-2.5 py-0.5"
                    >
                      <span className="font-medium">{l.details}</span>
                      <span className="text-ocean-text/55">
                        {' '}
                        · {l.actorName} ({formatDateTime(l.createdAt)})
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {detail.status === 'PENDING' && !actionMode && (
              <div className="flex flex-wrap justify-end gap-2 pt-4 border-t border-ocean-border/10">
                <Button
                  variant="secondary"
                  disabled={processing}
                  onClick={() => {
                    setActionMode('MORE_INFO');
                    setActionReason('');
                  }}
                >
                  <FileWarning className="h-4 w-4" /> Yêu cầu bổ sung
                </Button>
                <Button
                  variant="danger"
                  disabled={processing}
                  onClick={() => {
                    setActionMode('REJECT');
                    setActionReason('');
                  }}
                >
                  <XCircle className="h-4 w-4" /> Từ chối
                </Button>
                <Button
                  variant="success"
                  loading={processing}
                  onClick={() => handleApprove(detail)}
                >
                  <CheckCircle2 className="h-4 w-4" /> Phê duyệt hồ sơ
                </Button>
              </div>
            )}

            {detail.status === 'NEED_MORE_INFO' && !actionMode && (
              <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
                <Button
                  variant="danger"
                  disabled={processing}
                  onClick={() => {
                    setActionMode('REJECT');
                    setActionReason('');
                  }}
                >
                  <XCircle className="h-4 w-4" /> Từ chối hồ sơ
                </Button>
              </div>
            )}

            {(detail.status === 'PENDING' || detail.status === 'NEED_MORE_INFO') && actionMode && (
              <form
                onSubmit={handleReasonSubmit}
                className="space-y-3 pt-4 border-t border-ocean-border/10"
              >
                <Textarea
                  label={
                    actionMode === 'MORE_INFO'
                      ? 'Thông tin/tài liệu yêu cầu cư dân bổ sung (bắt buộc)'
                      : 'Lý do từ chối (bắt buộc)'
                  }
                  required
                  placeholder={
                    actionMode === 'MORE_INFO'
                      ? 'Ví dụ: Vui lòng tải lên thêm bản chụp trang có số căn hộ trên HĐMB hoặc CCCD rõ nét...'
                      : 'Nêu rõ giấy tờ không hợp lệ hoặc lý do từ chối...'
                  }
                  value={actionReason}
                  onChange={(e) => setActionReason(e.target.value)}
                />
                <div className="flex justify-end gap-2">
                  <Button variant="secondary" onClick={() => setActionMode(null)}>
                    Quay lại
                  </Button>
                  <Button
                    type="submit"
                    variant={actionMode === 'MORE_INFO' ? 'primary' : 'danger'}
                    loading={processing}
                  >
                    {actionMode === 'MORE_INFO' ? 'Gửi yêu cầu bổ sung' : 'Xác nhận từ chối'}
                  </Button>
                </div>
              </form>
            )}
          </div>
        )}
      </Modal>

      {/* Modal: Offline Direct Registration */}
      <Modal
        open={offlineOpen}
        onClose={() => setOfflineOpen(false)}
        title="Tiếp nhận đăng ký cư dân trực tiếp tại Ban quản lý (OFFLINE)"
        maxWidth="max-w-3xl"
      >
        <form onSubmit={handleOfflineSubmit} className="space-y-4">
          <div className="rounded-xl border border-ocean-border/20 bg-ocean-surface/40 p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold uppercase text-ocean-text/70">
                1. Xác định căn hộ
              </span>
              <div className="flex gap-2">
                <Button
                  type="button"
                  size="sm"
                  variant={offlineLookupMode === 'CODE' ? 'primary' : 'secondary'}
                  onClick={() => setOfflineLookupMode('CODE')}
                >
                  Tìm theo mã căn hộ
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant={offlineLookupMode === 'LOCATION' ? 'primary' : 'secondary'}
                  onClick={() => setOfflineLookupMode('LOCATION')}
                >
                  Tìm theo Tòa / Tầng / Số căn
                </Button>
              </div>
            </div>

            {offlineLookupMode === 'CODE' ? (
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 items-end">
                <Input
                  label="Mã căn hộ"
                  placeholder="VD: A1205"
                  value={offlineCode}
                  onChange={(e) => setOfflineCode(e.target.value.toUpperCase())}
                />
                <Input
                  label="Số tầng (tùy chọn)"
                  type="number"
                  placeholder="VD: 12"
                  value={offlineFloorInput}
                  onChange={(e) => setOfflineFloorInput(e.target.value)}
                />
                <Button
                  type="button"
                  loading={offlineAptLoading}
                  onClick={handleLookupOfflineApartment}
                >
                  <Search className="h-4 w-4" /> Tìm căn hộ
                </Button>
              </div>
            ) : (
              <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 items-end">
                <Select
                  label="Tòa nhà"
                  value={offlineBuildingId}
                  onChange={(e) => setOfflineBuildingId(e.target.value)}
                >
                  <option value="">Chọn tòa</option>
                  {buildings.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.name} ({b.code})
                    </option>
                  ))}
                </Select>
                <Input
                  label="Tầng"
                  type="number"
                  placeholder="VD: 12"
                  value={offlineFloorInput}
                  onChange={(e) => setOfflineFloorInput(e.target.value)}
                />
                <Input
                  label="Số căn hộ"
                  placeholder="VD: 05"
                  value={offlineAptNum}
                  onChange={(e) => setOfflineAptNum(e.target.value)}
                />
                <Button
                  type="button"
                  loading={offlineAptLoading}
                  onClick={handleLookupOfflineApartment}
                >
                  <Search className="h-4 w-4" /> Tra cứu
                </Button>
              </div>
            )}

            {offlineAptInfo && (
              <div className="rounded-lg border border-semantic-success/30 bg-emerald-50/70 px-3 py-2 text-xs text-ocean-text">
                Căn hộ đã chọn: <strong>{offlineAptInfo.apartmentCode}</strong> —{' '}
                {offlineAptInfo.buildingName || 'Tòa nhà'} · {offlineAptInfo.floorName} · Số căn{' '}
                {offlineAptInfo.apartmentNumber} · {offlineAptInfo.area} m²
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Họ và tên cư dân"
              required
              value={offlineForm.fullName}
              onChange={(e) => setOfflineForm((f) => ({ ...f, fullName: e.target.value }))}
            />
            <Input
              label="Số điện thoại"
              required
              placeholder="0901234567"
              value={offlineForm.phone}
              onChange={(e) => setOfflineForm((f) => ({ ...f, phone: e.target.value }))}
            />
            <Input
              label="Email (nếu có)"
              type="email"
              value={offlineForm.email}
              onChange={(e) => setOfflineForm((f) => ({ ...f, email: e.target.value }))}
            />
            <Input
              label="Số CCCD / CMND"
              value={offlineForm.idCardNumber}
              onChange={(e) => setOfflineForm((f) => ({ ...f, idCardNumber: e.target.value }))}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <Select
              label="Loại quan hệ"
              value={offlineForm.requestType}
              onChange={(e) => setOfflineForm((f) => ({ ...f, requestType: e.target.value }))}
            >
              <option value="OWNERSHIP">Đăng ký quyền sở hữu</option>
              <option value="TENANCY">Đăng ký thuê căn hộ</option>
              <option value="FAMILY_MEMBER">Thành viên gia đình</option>
            </Select>
            <Input
              label="Ngày bắt đầu"
              type="date"
              required
              value={offlineForm.startDate}
              onChange={(e) => setOfflineForm((f) => ({ ...f, startDate: e.target.value }))}
            />
            {offlineForm.requestType === 'TENANCY' && (
              <Input
                label="Ngày kết thúc hợp đồng"
                type="date"
                required
                value={offlineForm.endDate}
                onChange={(e) => setOfflineForm((f) => ({ ...f, endDate: e.target.value }))}
              />
            )}
          </div>

          {offlineForm.requestType === 'OWNERSHIP' && (
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
              <Select
                label="Hình thức sở hữu"
                value={offlineForm.ownershipType}
                onChange={(e) =>
                  setOfflineForm((f) => ({
                    ...f,
                    ownershipType: e.target.value,
                    ownershipPercentage: e.target.value === 'SOLE' ? '100' : '50',
                  }))
                }
              >
                <option value="SOLE">Chủ sở hữu duy nhất</option>
                <option value="CO_OWNER">Đồng sở hữu</option>
              </Select>
              <Input
                label="Tỷ lệ sở hữu (%)"
                type="number"
                step="0.01"
                disabled={offlineForm.ownershipType === 'SOLE'}
                value={offlineForm.ownershipPercentage}
                onChange={(e) =>
                  setOfflineForm((f) => ({ ...f, ownershipPercentage: e.target.value }))
                }
              />
              <Input
                label="Số GCN / Hợp đồng mua bán"
                value={offlineForm.ownershipCertificateNo}
                onChange={(e) =>
                  setOfflineForm((f) => ({ ...f, ownershipCertificateNo: e.target.value }))
                }
              />
              <label className="sm:col-span-3 flex items-center gap-2 text-xs text-ocean-text">
                <input
                  type="checkbox"
                  checked={offlineForm.alsoResiding}
                  onChange={(e) =>
                    setOfflineForm((f) => ({ ...f, alsoResiding: e.target.checked }))
                  }
                />
                Chủ sở hữu trực tiếp cư trú tại căn hộ này
              </label>
            </div>
          )}

          {offlineForm.requestType === 'TENANCY' && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <Input
                label="Tên bên cho thuê"
                value={offlineForm.landlordName}
                onChange={(e) => setOfflineForm((f) => ({ ...f, landlordName: e.target.value }))}
              />
              <Input
                label="SĐT bên cho thuê"
                value={offlineForm.landlordPhone}
                onChange={(e) => setOfflineForm((f) => ({ ...f, landlordPhone: e.target.value }))}
              />
            </div>
          )}

          {offlineForm.requestType === 'FAMILY_MEMBER' && (
            <Input
              label="Tên chủ sở hữu / chủ hộ bảo lãnh"
              value={offlineForm.sponsorName}
              onChange={(e) => setOfflineForm((f) => ({ ...f, sponsorName: e.target.value }))}
            />
          )}

          <Textarea
            label="Ghi chú tiếp nhận tại quầy"
            placeholder="Thông tin giấy tờ đã đối chiếu bản gốc tại văn phòng BQL..."
            value={offlineForm.note}
            onChange={(e) => setOfflineForm((f) => ({ ...f, note: e.target.value }))}
          />

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button type="button" variant="secondary" onClick={() => setOfflineOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={offlineSubmitting}>
              Lưu hồ sơ chờ xác minh
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

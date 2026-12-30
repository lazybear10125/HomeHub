import { useCallback, useEffect, useState } from 'react';
import { Clock, Eye, UserPlus } from 'lucide-react';
import { buildingApi, residencyApi } from '../../services/endpoints';
import { useDebounce } from '../../hooks/use-debounce';
import {
  REGISTRATION_CHANNEL_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  extractApiError,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { fileAdapter } from '../../platform';
import { Badge, Button, Card, Select } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { ResidencyAdminModals } from './residency-requests/residency-admin-modals';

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

      <ResidencyAdminModals
        actionMode={actionMode}
        actionReason={actionReason}
        buildings={buildings}
        detail={detail}
        handleApprove={handleApprove}
        handleDownloadProtectedDocument={handleDownloadProtectedDocument}
        handleLookupOfflineApartment={handleLookupOfflineApartment}
        handleOfflineSubmit={handleOfflineSubmit}
        handleReasonSubmit={handleReasonSubmit}
        offlineAptInfo={offlineAptInfo}
        offlineAptLoading={offlineAptLoading}
        offlineAptNum={offlineAptNum}
        offlineBuildingId={offlineBuildingId}
        offlineCode={offlineCode}
        offlineFloorInput={offlineFloorInput}
        offlineForm={offlineForm}
        offlineLookupMode={offlineLookupMode}
        offlineOpen={offlineOpen}
        offlineSubmitting={offlineSubmitting}
        processing={processing}
        setActionMode={setActionMode}
        setActionReason={setActionReason}
        setDetail={setDetail}
        setOfflineAptNum={setOfflineAptNum}
        setOfflineBuildingId={setOfflineBuildingId}
        setOfflineCode={setOfflineCode}
        setOfflineFloorInput={setOfflineFloorInput}
        setOfflineForm={setOfflineForm}
        setOfflineLookupMode={setOfflineLookupMode}
        setOfflineOpen={setOfflineOpen}
      />
    </div>
  );
}

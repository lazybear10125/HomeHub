import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  Check,
  CheckCircle2,
  Download,
  Eye,
  FileUp,
  HelpCircle,
  Home,
  KeyRound,
  Plus,
  RefreshCw,
  Search,
  UserPlus,
  Users,
  XCircle,
} from 'lucide-react';
import { buildingApi, residencyApi } from '../../services/endpoints';
import {
  APARTMENT_STATUS_META,
  DOCUMENT_TYPE_LABELS,
  INVITATION_STATUS_META,
  OWNERSHIP_TYPE_LABELS,
  REGISTRATION_CHANNEL_LABELS,
  RELATIONSHIP_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  RESIDENCY_STATUS_META,
  extractApiError,
  formatDate,
  formatDateTime,
} from '../../utils/formatters';
import { authAlert, authToast, mapAuthApiError } from '../../utils/swal';
import { fileAdapter } from '../../platform';
import {
  Badge,
  Button,
  Card,
  Checkbox,
  EmptyState,
  ErrorState,
  Input,
  LoadingState,
  Select,
  Textarea,
} from '../../components/ui';
import { DataTable } from '../../components/data-table';
import { Modal } from '../../components/modal';

const REQUEST_TYPE_OPTIONS = [
  {
    value: 'OWNERSHIP',
    roleCode: 'OWNER',
    label: 'Chủ sở hữu (OWNER)',
    desc: 'Khai báo quyền sở hữu căn hộ (có thể chọn có sinh sống trực tiếp hay không).',
    icon: Home,
    defaultDocType: 'PURCHASE_CONTRACT',
  },
  {
    value: 'TENANCY',
    roleCode: 'TENANT',
    label: 'Người thuê (TENANT)',
    desc: 'Khai báo thời hạn thuê và gửi hồ sơ xác minh đến Ban quản lý.',
    icon: KeyRound,
    defaultDocType: 'RENTAL_CONTRACT',
  },
  {
    value: 'FAMILY_MEMBER',
    roleCode: 'MEMBER',
    label: 'Thành viên gia đình (MEMBER)',
    desc: 'Đăng ký cư trú cùng chủ hộ/người thuê mà không cần hợp đồng đứng tên riêng.',
    icon: Users,
    defaultDocType: 'FAMILY_CONFIRMATION',
  },
];

const todayIso = () => new Date().toISOString().slice(0, 10);

const initialRequestForm = (type = 'OWNERSHIP') => ({
  apartmentCode: '',
  floorNumber: '',
  requestType: type,
  alsoResiding: false,
  ownershipType: 'SOLE',
  ownershipPercentage: '100',
  ownershipCertificateNo: '',
  landlordName: '',
  landlordPhone: '',
  sponsorName: '',
  startDate: todayIso(),
  endDate: '',
  idCardNumber: '',
  note: '',
  documentType:
    REQUEST_TYPE_OPTIONS.find((o) => o.value === type)?.defaultDocType || 'OTHER',
  file: null,
});

export function ResidentApartmentPage() {
  const [searchParams] = useSearchParams();
  const [overviews, setOverviews] = useState([]);
  const [requests, setRequests] = useState([]);
  const [invitations, setInvitations] = useState([]);
  const [buildings, setBuildings] = useState([]);
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Create / Resubmit Request Modal
  const [requestModalOpen, setRequestModalOpen] = useState(false);
  const [editingRejectedReq, setEditingRejectedReq] = useState(null);
  const [reqForm, setReqForm] = useState(initialRequestForm());
  const [submittingReq, setSubmittingReq] = useState(false);

  // Apartment Code Lookup + Forgot Code state
  const [lookupApt, setLookupApt] = useState(null);
  const [lookupError, setLookupError] = useState('');
  const [lookingUp, setLookingUp] = useState(false);
  const [forgotCodeOpen, setForgotCodeOpen] = useState(false);
  const [forgotBuildingId, setForgotBuildingId] = useState('');
  const [forgotFloorNumber, setForgotFloorNumber] = useState('');
  const [forgotApartmentNumber, setForgotApartmentNumber] = useState('');
  const [lookingUpLocation, setLookingUpLocation] = useState(false);

  // Request Detail Modal
  const [detailRequest, setDetailRequest] = useState(null);

  // Upload Document Modal
  const [uploadTargetReq, setUploadTargetReq] = useState(null);
  const [uploadDocType, setUploadDocType] = useState('PURCHASE_CONTRACT');
  const [uploadFile, setUploadFile] = useState(null);
  const [uploadingDoc, setUploadingDoc] = useState(false);

  // Invite Family Member Modal
  const [inviteApt, setInviteApt] = useState(null);
  const [inviteForm, setInviteForm] = useState({
    inviteeName: '',
    inviteeEmail: '',
    inviteePhone: '',
    relationshipType: 'MEMBER',
    startDate: todayIso(),
    note: '',
  });
  const [submittingInvite, setSubmittingInvite] = useState(false);

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [ov, reqs, invs, prof, bList] = await Promise.all([
        residencyApi.myApartmentsOverview(),
        residencyApi.myRequests(),
        residencyApi.myInvitations(),
        buildingApi.myResidentProfile(),
        buildingApi.buildings().catch(() => []),
      ]);
      setOverviews(ov || []);
      setRequests(reqs || []);
      setInvitations(invs || []);
      setProfile(prof);
      setBuildings(bList || []);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  useEffect(() => {
    const typeParam = searchParams.get('type');
    if (
      typeParam &&
      ['OWNERSHIP', 'TENANCY', 'FAMILY_MEMBER'].includes(typeParam)
    ) {
      openCreateRequest(typeParam);
    }
  }, [searchParams]);

  const openCreateRequest = (type = 'OWNERSHIP') => {
    setEditingRejectedReq(null);
    setLookupApt(null);
    setLookupError('');
    setForgotCodeOpen(false);
    setForgotBuildingId(buildings[0]?.id ? String(buildings[0].id) : '');
    setForgotFloorNumber('');
    setForgotApartmentNumber('');
    setReqForm({
      ...initialRequestForm(type),
      idCardNumber: profile?.idCardNumber || '',
    });
    setRequestModalOpen(true);
  };

  const openResubmitModal = (req) => {
    setEditingRejectedReq(req);
    setLookupApt({
      id: req.apartmentId,
      apartmentCode: req.apartmentCode,
      buildingName: req.buildingName,
      floorNumber: req.floorNumber,
      floorName: req.floorName,
      apartmentNumber: req.apartmentNumber,
    });
    setLookupError('');
    setForgotCodeOpen(false);
    setReqForm({
      apartmentCode: req.apartmentCode,
      floorNumber: req.floorNumber ? String(req.floorNumber) : '',
      requestType: req.requestType,
      alsoResiding: Boolean(req.alsoResiding),
      ownershipType: req.ownershipType || 'SOLE',
      ownershipPercentage: req.ownershipPercentage != null ? String(req.ownershipPercentage) : '100',
      ownershipCertificateNo: req.ownershipCertificateNo || '',
      landlordName: req.landlordName || '',
      landlordPhone: req.landlordPhone || '',
      sponsorName: req.sponsorName || '',
      startDate: req.startDate || todayIso(),
      endDate: req.endDate || '',
      idCardNumber: req.idCardNumber || profile?.idCardNumber || '',
      note: req.note || '',
      documentType:
        REQUEST_TYPE_OPTIONS.find((o) => o.value === req.requestType)?.defaultDocType ||
        'OTHER',
      file: null,
    });
    setRequestModalOpen(true);
  };

  const handleLookupApartment = async (codeOverride, floorOverride) => {
    const code = (codeOverride ?? reqForm.apartmentCode).trim().toUpperCase();
    const rawFloor = floorOverride ?? reqForm.floorNumber;
    const floorNum = rawFloor ? Number(rawFloor) : null;
    if (!code) {
      setLookupApt(null);
      setLookupError('Vui lòng nhập mã căn hộ do Ban quản lý cung cấp.');
      return null;
    }
    if (!floorNum || !Number.isInteger(floorNum) || floorNum < 1) {
      setLookupApt(null);
      setLookupError('Vui lòng nhập số tầng để đối chiếu chính xác căn hộ.');
      return null;
    }
    setLookingUp(true);
    setLookupError('');
    try {
      const found = await residencyApi.lookupApartmentByCode(code, floorNum);
      setLookupApt(found);
      setReqForm((prev) => ({
        ...prev,
        apartmentCode: found.apartmentCode,
        floorNumber: String(found.floorNumber),
      }));
      return found;
    } catch (err) {
      setLookupApt(null);
      setLookupError(
        mapAuthApiError(
          err,
          `Không tìm thấy căn hộ "${code}" ở tầng ${floorNum}. Vui lòng kiểm tra lại.`,
        ),
      );
      return null;
    } finally {
      setLookingUp(false);
    }
  };

  const handleLookupByLocation = async () => {
    if (!forgotBuildingId || !forgotFloorNumber || !forgotApartmentNumber.trim()) {
      setLookupError('Vui lòng chọn tòa nhà, nhập số tầng và số căn hộ để tra cứu.');
      return;
    }
    setLookingUpLocation(true);
    setLookupError('');
    try {
      const found = await residencyApi.lookupApartmentByLocation(
        Number(forgotBuildingId),
        Number(forgotFloorNumber),
        forgotApartmentNumber.trim(),
      );
      setLookupApt(found);
      setReqForm((prev) => ({
        ...prev,
        apartmentCode: found.apartmentCode,
        floorNumber: String(found.floorNumber),
      }));
      setForgotCodeOpen(false);
      authToast.success(`Đã tìm thấy mã căn hộ: ${found.apartmentCode}`);
    } catch (err) {
      setLookupApt(null);
      setLookupError(mapAuthApiError(err, 'Không tìm thấy căn hộ theo vị trí đã chọn.'));
    } finally {
      setLookingUpLocation(false);
    }
  };

  const handleSubmitRequest = async (e) => {
    e.preventDefault();

    let verifiedApt = lookupApt;
    if (!editingRejectedReq) {
      const normalizedCode = reqForm.apartmentCode.trim().toUpperCase();
      const floorNum = reqForm.floorNumber ? Number(reqForm.floorNumber) : null;
      if (!normalizedCode || !floorNum) {
        setLookupError('Vui lòng nhập đầy đủ Mã căn hộ và Số tầng.');
        return;
      }
      if (
        !verifiedApt ||
        verifiedApt.apartmentCode !== normalizedCode ||
        Number(verifiedApt.floorNumber) !== floorNum
      ) {
        verifiedApt = await handleLookupApartment(normalizedCode, floorNum);
        if (!verifiedApt) {
          return;
        }
      }
    }

    if (reqForm.requestType === 'TENANCY') {
      if (!reqForm.endDate || reqForm.endDate < reqForm.startDate) {
        await authAlert.error({
          title: 'Thời hạn thuê không hợp lệ',
          text: 'Ngày kết thúc thuê phải sau hoặc bằng ngày bắt đầu.',
        });
        return;
      }
    }

    setSubmittingReq(true);
    try {
      const ownershipPctPayload =
        reqForm.requestType === 'OWNERSHIP'
          ? Number(reqForm.ownershipType === 'SOLE' ? 100 : reqForm.ownershipPercentage)
          : null;
      let saved;
      if (editingRejectedReq) {
        saved = await residencyApi.resubmitRequest(editingRejectedReq.id, {
          alsoResiding: reqForm.alsoResiding,
          ownershipType:
            reqForm.requestType === 'OWNERSHIP' ? reqForm.ownershipType : null,
          ownershipPercentage: ownershipPctPayload,
          ownershipCertificateNo:
            reqForm.requestType === 'OWNERSHIP' ? (reqForm.ownershipCertificateNo.trim() || null) : null,
          landlordName: reqForm.landlordName.trim() || null,
          landlordPhone: reqForm.landlordPhone.trim() || null,
          sponsorName: reqForm.sponsorName.trim() || null,
          startDate: reqForm.startDate,
          endDate: reqForm.endDate || null,
          idCardNumber: reqForm.idCardNumber.trim() || null,
          note: reqForm.note.trim() || null,
        });
      } else {
        saved = await residencyApi.submitRequest({
          apartmentCode: verifiedApt.apartmentCode,
          floorNumber: Number(reqForm.floorNumber),
          requestType: reqForm.requestType,
          alsoResiding: reqForm.alsoResiding,
          ownershipType:
            reqForm.requestType === 'OWNERSHIP' ? reqForm.ownershipType : null,
          ownershipPercentage: ownershipPctPayload,
          ownershipCertificateNo:
            reqForm.requestType === 'OWNERSHIP' ? (reqForm.ownershipCertificateNo.trim() || null) : null,
          landlordName: reqForm.landlordName.trim() || null,
          landlordPhone: reqForm.landlordPhone.trim() || null,
          sponsorName: reqForm.sponsorName.trim() || null,
          startDate: reqForm.startDate,
          endDate: reqForm.endDate || null,
          idCardNumber: reqForm.idCardNumber.trim() || null,
          note: reqForm.note.trim() || null,
        });
      }

      if (reqForm.file && saved?.id) {
        await residencyApi.uploadDocument(
          saved.id,
          reqForm.documentType,
          reqForm.file,
        );
      }

      setRequestModalOpen(false);
      await authAlert.success({
        title: editingRejectedReq
          ? 'Đã gửi lại hồ sơ'
          : 'Đã gửi yêu cầu liên kết căn hộ',
        text: `Yêu cầu cho căn hộ ${verifiedApt?.apartmentCode || editingRejectedReq?.apartmentCode} đang chờ Ban quản lý xác minh và phê duyệt.`,
      });
      load();
    } catch (err) {
      await authAlert.error({
        title: 'Không thể gửi yêu cầu',
        text: mapAuthApiError(err, 'Gửi yêu cầu thất bại'),
      });
    } finally {
      setSubmittingReq(false);
    }
  };

  const handleOpenDetail = async (id) => {
    try {
      setDetailRequest(await residencyApi.getRequest(id));
    } catch (err) {
      authToast.error(mapAuthApiError(err));
    }
  };

  const handleCancelRequest = async (req) => {
    const confirmed = await authAlert.confirm({
      title: 'Hủy yêu cầu liên kết căn hộ?',
      text: `Bạn chắc chắn muốn hủy yêu cầu cho căn hộ ${req.apartmentCode}?`,
      confirmButtonText: 'Hủy yêu cầu',
      cancelButtonText: 'Giữ lại',
    });
    if (!confirmed) return;

    try {
      await residencyApi.cancelRequest(req.id);
      authToast.success('Đã hủy yêu cầu liên kết căn hộ');
      load();
    } catch (err) {
      await authAlert.error({
        title: 'Không thể hủy yêu cầu',
        text: mapAuthApiError(err),
      });
    }
  };

  const openUploadModal = (req) => {
    setUploadTargetReq(req);
    setUploadDocType(
      REQUEST_TYPE_OPTIONS.find((o) => o.value === req.requestType)?.defaultDocType ||
        'OTHER',
    );
    setUploadFile(null);
  };

  const handleUploadDocument = async (e) => {
    e.preventDefault();
    if (!uploadFile) {
      await authAlert.error({
        title: 'Chưa chọn tệp',
        text: 'Vui lòng chọn tệp PDF hoặc ảnh JPG/PNG/WEBP (tối đa 5MB).',
      });
      return;
    }
    setUploadingDoc(true);
    try {
      await residencyApi.uploadDocument(
        uploadTargetReq.id,
        uploadDocType,
        uploadFile,
      );
      setUploadTargetReq(null);
      authToast.success('Đã tải lên tài liệu xác minh');
      if (detailRequest?.id === uploadTargetReq.id) {
        setDetailRequest(await residencyApi.getRequest(uploadTargetReq.id));
      }
      load();
    } catch (err) {
      await authAlert.error({
        title: 'Tải tài liệu thất bại',
        text: mapAuthApiError(err),
      });
    } finally {
      setUploadingDoc(false);
    }
  };

  const handleDownloadProtectedDocument = async (doc) => {
    try {
      const response = await residencyApi.downloadDocumentBlob(doc.id);
      const contentType = doc.contentType || response.headers?.['content-type'] || 'application/pdf';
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
        title: 'Không thể mở tài liệu',
        text: mapAuthApiError(err),
      });
    }
  };

  const handleCreateInvitation = async (e) => {
    e.preventDefault();
    setSubmittingInvite(true);
    try {
      await residencyApi.createInvitation({
        apartmentId: inviteApt.apartmentId,
        inviteeName: inviteForm.inviteeName.trim(),
        inviteeEmail: inviteForm.inviteeEmail.trim() || null,
        inviteePhone: inviteForm.inviteePhone.trim(),
        relationshipType: inviteForm.relationshipType,
        startDate: inviteForm.startDate,
        note: inviteForm.note.trim() || null,
      });
      setInviteApt(null);
      await authAlert.success({
        title: 'Đã gửi lời mời thành viên',
        text: 'Thành viên được mời có thể đăng nhập bằng email/SĐT để xác nhận tham gia căn hộ và gửi Ban quản lý phê duyệt.',
      });
      load();
    } catch (err) {
      await authAlert.error({
        title: 'Không thể gửi lời mời',
        text: mapAuthApiError(err),
      });
    } finally {
      setSubmittingInvite(false);
    }
  };

  const handleAcceptInvitation = async (inv) => {
    const confirmed = await authAlert.confirm({
      title: `Tham gia căn hộ ${inv.apartmentCode}?`,
      text: `Xác nhận lời mời từ ${inv.invitedByName}. Hệ thống sẽ gửi yêu cầu đến Ban quản lý để xác minh cuối cùng.`,
      confirmButtonText: 'Xác nhận tham gia',
    });
    if (!confirmed) return;

    try {
      await residencyApi.acceptInvitation(inv.id);
      await authAlert.success({
        title: 'Đã gửi hồ sơ chờ duyệt',
        text: 'Ban quản lý sẽ kiểm tra và phê duyệt quan hệ cư trú của bạn.',
      });
      load();
    } catch (err) {
      await authAlert.error({
        title: 'Không thể xác nhận lời mời',
        text: mapAuthApiError(err),
      });
    }
  };

  const handleCancelInvitation = async (inv) => {
    const confirmed = await authAlert.confirm({
      title: 'Hủy lời mời thành viên?',
      text: `Hủy lời mời dành cho ${inv.inviteeName} tại căn hộ ${inv.apartmentCode}?`,
      confirmButtonText: 'Hủy lời mời',
    });
    if (!confirmed) return;

    try {
      await residencyApi.cancelInvitation(inv.id);
      authToast.success('Đã hủy lời mời');
      load();
    } catch (err) {
      authToast.error(mapAuthApiError(err));
    }
  };

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  const incomingInvites = invitations.filter((i) => i.incomingForCurrentUser);
  const sentInvites = invitations.filter((i) => !i.incomingForCurrentUser);
  const lookupStatusMeta = lookupApt
    ? APARTMENT_STATUS_META[lookupApt.status] || {
        label: lookupApt.status,
        variant: 'neutral',
      }
    : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">
            Căn hộ & Quan hệ cư trú
          </h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Nhập mã căn hộ do Ban quản lý cung cấp để gửi yêu cầu liên kết sở hữu, thuê hoặc thành viên gia đình
          </p>
        </div>
        <Button onClick={() => openCreateRequest('OWNERSHIP')}>
          <Plus className="h-4 w-4" /> Liên kết căn hộ bằng mã
        </Button>
      </div>

      {/* Incoming invitations */}
      {incomingInvites.length > 0 && (
        <Card
          title="Lời mời tham gia căn hộ dành cho bạn"
          subtitle="Xác nhận lời mời từ chủ hộ để gửi yêu cầu Ban quản lý phê duyệt"
        >
          <DataTable
            data={incomingInvites}
            columns={[
              {
                key: 'apartmentCode',
                title: 'Mã căn hộ',
                render: (i) => (
                  <div>
                    <div className="font-semibold">{i.apartmentCode}</div>
                    <div className="text-xs text-ocean-text/60">{i.floorName}</div>
                  </div>
                ),
              },
              { key: 'invitedByName', title: 'Người mời' },
              {
                key: 'relationshipType',
                title: 'Vai trò',
                render: (i) => RELATIONSHIP_LABELS[i.relationshipType],
              },
              {
                key: 'status',
                title: 'Trạng thái',
                render: (i) => {
                  const meta = INVITATION_STATUS_META[i.status] || {
                    label: i.status,
                    variant: 'neutral',
                  };
                  return <Badge variant={meta.variant}>{meta.label}</Badge>;
                },
              },
              {
                key: 'actions',
                title: 'Thao tác',
                render: (i) =>
                  i.status === 'PENDING' ? (
                    <Button size="sm" onClick={() => handleAcceptInvitation(i)}>
                      <Check className="h-3.5 w-3.5" /> Xác nhận tham gia
                    </Button>
                  ) : (
                    <span className="text-xs text-ocean-text/55">—</span>
                  ),
              },
            ]}
          />
        </Card>
      )}

      {/* Verified Apartments */}
      {overviews.length === 0 ? (
        <Card>
          <EmptyState
            title="Chưa có căn hộ được xác minh"
            description="Nhập mã căn hộ do Ban quản lý cung cấp để gửi yêu cầu liên kết. Bạn chỉ xem được dữ liệu chi tiết sau khi Ban quản lý phê duyệt."
          />
          <div className="flex justify-center pb-4">
            <Button onClick={() => openCreateRequest('OWNERSHIP')}>
              <Plus className="h-4 w-4" /> Nhập mã căn hộ ngay
            </Button>
          </div>
        </Card>
      ) : (
        overviews.map((ov) => {
          const st = APARTMENT_STATUS_META[ov.apartmentStatus] || {
            label: ov.apartmentStatus,
            variant: 'neutral',
          };
          return (
            <Card
              key={ov.apartmentId}
              title={`Căn hộ ${ov.apartmentCode} — ${ov.floorName}`}
              subtitle={`Diện tích ${ov.area} m² · ${ov.roomCount} phòng`}
              action={
                <div className="flex flex-wrap items-center gap-2">
                  {ov.isOwner && <Badge variant="primary">Chủ sở hữu</Badge>}
                  {ov.isResident && <Badge variant="info">Đang cư trú</Badge>}
                  <Badge variant={st.variant}>{st.label}</Badge>
                  {ov.canInviteMembers && (
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => {
                        setInviteApt(ov);
                        setInviteForm({
                          inviteeName: '',
                          inviteeEmail: '',
                          inviteePhone: '',
                          relationshipType: 'MEMBER',
                          startDate: todayIso(),
                          note: '',
                        });
                      }}
                    >
                      <UserPlus className="h-3.5 w-3.5" /> Mời thành viên
                    </Button>
                  )}
                </div>
              }
            >
              <div className="space-y-5">
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                  <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/35 p-4 space-y-2">
                    <div className="text-xs font-semibold uppercase text-ocean-text/65">
                      Quan hệ sở hữu của tôi
                    </div>
                    {ov.myOwnerships?.length > 0 ? (
                      ov.myOwnerships.map((own) => (
                        <div key={own.id} className="text-sm space-y-1">
                          <div className="flex items-center justify-between">
                            <span className="font-medium text-ocean-text">
                              {OWNERSHIP_TYPE_LABELS[own.ownershipType] || own.ownershipType} ({own.ownershipPercentage ?? 100}%)
                            </span>
                            <Badge variant={own.active ? 'success' : 'neutral'}>
                              {own.active ? 'Đang sở hữu' : 'Đã kết thúc'}
                            </Badge>
                          </div>
                          <div className="text-xs text-ocean-text/70">
                            Từ ngày: {formatDate(own.startDate)}
                            {own.endDate ? ` · Đến: ${formatDate(own.endDate)}` : ''}
                            {own.ownershipCertificateNo ? ` · Số sổ: ${own.ownershipCertificateNo}` : ''}
                          </div>
                        </div>
                      ))
                    ) : (
                      <p className="text-xs text-ocean-text/60">
                        Không có quan hệ sở hữu tại căn hộ này.
                      </p>
                    )}
                  </div>

                  <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/35 p-4 space-y-2">
                    <div className="text-xs font-semibold uppercase text-ocean-text/65">
                      Quan hệ cư trú của tôi
                    </div>
                    {ov.myResidencies?.length > 0 ? (
                      ov.myResidencies.map((res) => {
                        const resStatus =
                          RESIDENCY_STATUS_META[res.status] || {
                            label: res.active ? 'Đang cư trú' : 'Đã kết thúc',
                            variant: res.active ? 'success' : 'neutral',
                          };
                        return (
                          <div key={res.id} className="text-sm space-y-1">
                            <div className="flex items-center justify-between">
                              <span className="font-medium text-ocean-text">
                                {RELATIONSHIP_LABELS[res.relationshipType]}
                              </span>
                              <Badge variant={resStatus.variant}>{resStatus.label}</Badge>
                            </div>
                            <div className="text-xs text-ocean-text/70">
                              Từ ngày: {formatDate(res.startDate)}
                              {res.endDate ? ` · Hạn: ${formatDate(res.endDate)}` : ''}
                              {res.landlordName ? ` · Bên cho thuê: ${res.landlordName}` : ''}
                            </div>
                          </div>
                        );
                      })
                    ) : (
                      <p className="text-xs text-ocean-text/60">
                        Bạn đang sở hữu nhưng không trực tiếp sinh sống tại căn hộ này.
                      </p>
                    )}
                  </div>
                </div>

                <div>
                  <h4 className="text-sm font-semibold text-ocean-text mb-2">
                    Thành viên đang cư trú tại căn hộ ({ov.activeResidents?.length || 0})
                  </h4>
                  <DataTable
                    data={ov.activeResidents || []}
                    emptyTitle="Chưa có cư dân sinh sống"
                    emptyDescription="Căn hộ hiện chưa có thành viên đăng ký cư trú."
                    columns={[
                      { key: 'residentName', title: 'Họ tên' },
                      { key: 'residentPhone', title: 'Điện thoại' },
                      {
                        key: 'relationshipType',
                        title: 'Vai trò',
                        render: (r) => RELATIONSHIP_LABELS[r.relationshipType],
                      },
                      {
                        key: 'startDate',
                        title: 'Ngày bắt đầu',
                        render: (r) => formatDate(r.startDate),
                      },
                      {
                        key: 'endDate',
                        title: 'Hạn thuê',
                        render: (r) => formatDate(r.endDate),
                      },
                    ]}
                  />
                </div>
              </div>
            </Card>
          );
        })
      )}

      {/* My Residency Requests */}
      <Card
        title="Yêu cầu liên kết căn hộ của tôi"
        subtitle="Theo dõi trạng thái xác minh, bổ sung giấy tờ hoặc gửi lại hồ sơ bị từ chối"
        action={
          <Button
            size="sm"
            variant="secondary"
            onClick={() => openCreateRequest('OWNERSHIP')}
          >
            <Plus className="h-3.5 w-3.5" /> Yêu cầu mới
          </Button>
        }
      >
        <DataTable
          data={requests}
          emptyTitle="Chưa có yêu cầu nào"
          emptyDescription="Khi bạn gửi yêu cầu theo mã căn hộ, trạng thái xác minh sẽ hiển thị tại đây."
          columns={[
            {
              key: 'apartmentCode',
              title: 'Mã căn hộ',
              render: (r) => (
                <div>
                  <div className="font-semibold">{r.apartmentCode}</div>
                  <div className="text-xs text-ocean-text/60">{r.floorName}</div>
                </div>
              ),
            },
            {
              key: 'requestType',
              title: 'Loại quan hệ',
              render: (r) => (
                <div>
                  <div className="font-medium">
                    {RESIDENCY_REQUEST_TYPE_LABELS[r.requestType]} ({r.relationshipType})
                  </div>
                  {r.requestType === 'OWNERSHIP' && (
                    <div className="text-xs text-ocean-text/60">
                      {r.alsoResiding ? 'Có sinh sống tại căn hộ' : 'Chỉ sở hữu (không cư trú)'}
                    </div>
                  )}
                  {r.requestType === 'TENANCY' && (
                    <div className="text-xs text-ocean-text/60">
                      {formatDate(r.startDate)} → {formatDate(r.endDate)}
                    </div>
                  )}
                </div>
              ),
            },
            {
              key: 'status',
              title: 'Trạng thái',
              render: (r) => {
                const meta = RESIDENCY_REQUEST_STATUS_META[r.status] || {
                  label: r.status,
                  variant: 'neutral',
                };
                return (
                  <div className="space-y-1">
                    <Badge variant={meta.variant}>{meta.label}</Badge>
                    {(r.status === 'REJECTED' || r.status === 'NEED_MORE_INFO') && r.rejectionReason && (
                      <div className={`text-xs max-w-xs ${r.status === 'NEED_MORE_INFO' ? 'text-amber-700' : 'text-semantic-danger'}`}>
                        {r.status === 'NEED_MORE_INFO' ? 'Yêu cầu bổ sung:' : 'Lý do:'} {r.rejectionReason}
                      </div>
                    )}
                  </div>
                );
              },
            },
            {
              key: 'documents',
              title: 'Tài liệu',
              render: (r) => `${r.documents?.length || 0} tệp`,
            },
            {
              key: 'submittedAt',
              title: 'Ngày gửi',
              render: (r) => formatDateTime(r.submittedAt),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              render: (r) => (
                <div className="flex flex-wrap gap-1.5">
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => handleOpenDetail(r.id)}
                  >
                    <Eye className="h-3.5 w-3.5" /> Chi tiết
                  </Button>
                  {(r.status === 'PENDING' || r.status === 'REJECTED' || r.status === 'NEED_MORE_INFO') && (
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => openUploadModal(r)}
                    >
                      <FileUp className="h-3.5 w-3.5" /> Tài liệu
                    </Button>
                  )}
                  {(r.status === 'REJECTED' || r.status === 'NEED_MORE_INFO') && (
                    <Button size="sm" onClick={() => openResubmitModal(r)}>
                      <RefreshCw className="h-3.5 w-3.5" /> Gửi lại
                    </Button>
                  )}
                  {(r.status === 'PENDING' || r.status === 'NEED_MORE_INFO') && (
                    <Button
                      size="sm"
                      variant="danger"
                      onClick={() => handleCancelRequest(r)}
                    >
                      <XCircle className="h-3.5 w-3.5" /> Hủy
                    </Button>
                  )}
                </div>
              ),
            },
          ]}
        />
      </Card>

      {/* Sent Invitations */}
      {sentInvites.length > 0 && (
        <Card title="Lời mời thành viên đã gửi">
          <DataTable
            data={sentInvites}
            columns={[
              { key: 'apartmentCode', title: 'Mã căn hộ' },
              { key: 'inviteeName', title: 'Người được mời' },
              { key: 'inviteePhone', title: 'Điện thoại' },
              {
                key: 'relationshipType',
                title: 'Vai trò',
                render: (i) => RELATIONSHIP_LABELS[i.relationshipType],
              },
              {
                key: 'status',
                title: 'Trạng thái',
                render: (i) => {
                  const meta = INVITATION_STATUS_META[i.status] || {
                    label: i.status,
                    variant: 'neutral',
                  };
                  return <Badge variant={meta.variant}>{meta.label}</Badge>;
                },
              },
              {
                key: 'actions',
                title: 'Thao tác',
                render: (i) =>
                  i.status === 'PENDING' ? (
                    <Button
                      size="sm"
                      variant="danger"
                      onClick={() => handleCancelInvitation(i)}
                    >
                      Hủy lời mời
                    </Button>
                  ) : (
                    '—'
                  ),
              },
            ]}
          />
        </Card>
      )}

      {/* Residency History */}
      {profile && profile.residencies?.length > 0 && (
        <Card title="Lịch sử cư trú của tôi">
          <DataTable
            data={profile.residencies}
            columns={[
              {
                key: 'apartmentCode',
                title: 'Mã căn hộ',
                render: (r) => <strong>{r.apartmentCode}</strong>,
              },
              {
                key: 'relationshipType',
                title: 'Vai trò',
                render: (r) => RELATIONSHIP_LABELS[r.relationshipType],
              },
              {
                key: 'startDate',
                title: 'Từ ngày',
                render: (r) => formatDate(r.startDate),
              },
              {
                key: 'endDate',
                title: 'Đến ngày',
                render: (r) => formatDate(r.endDate),
              },
              {
                key: 'status',
                title: 'Trạng thái',
                render: (r) => {
                  const meta =
                    RESIDENCY_STATUS_META[r.status] || {
                      label: r.active ? 'Đang ở' : 'Đã kết thúc',
                      variant: r.active ? 'success' : 'neutral',
                    };
                  return <Badge variant={meta.variant}>{meta.label}</Badge>;
                },
              },
            ]}
          />
        </Card>
      )}

      {/* Modal: Create / Resubmit Request */}
      <Modal
        open={requestModalOpen}
        onClose={() => setRequestModalOpen(false)}
        title={
          editingRejectedReq
            ? `Bổ sung & gửi lại hồ sơ căn hộ ${editingRejectedReq.apartmentCode}`
            : 'Gửi yêu cầu liên kết căn hộ'
        }
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleSubmitRequest} className="space-y-4">
          {!editingRejectedReq && (
            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <label className="block text-sm font-medium text-ocean-text">
                  Mã căn hộ & Số tầng (để xác thực đúng căn hộ)
                  <span className="text-semantic-danger ml-0.5">*</span>
                </label>
                <button
                  type="button"
                  onClick={() => setForgotCodeOpen((prev) => !prev)}
                  className="inline-flex items-center gap-1 text-xs font-medium text-ocean-primary hover:underline"
                >
                  <HelpCircle className="h-3.5 w-3.5" />
                  {forgotCodeOpen ? 'Đóng hướng dẫn tra cứu' : 'Bạn không nhớ mã căn hộ?'}
                </button>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-12 gap-2">
                <div className="sm:col-span-5">
                  <input
                    type="text"
                    value={reqForm.apartmentCode}
                    onChange={(e) => {
                      const nextCode = e.target.value.toUpperCase();
                      setReqForm((prev) => ({ ...prev, apartmentCode: nextCode }));
                      if (lookupApt && lookupApt.apartmentCode !== nextCode.trim()) {
                        setLookupApt(null);
                      }
                      if (lookupError) setLookupError('');
                    }}
                    placeholder="Mã căn hộ (VD: A1205)"
                    className="w-full rounded-lg border border-ocean-border/25 bg-white px-3 py-2 text-sm text-ocean-text placeholder:text-ocean-text/45 focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25 uppercase"
                  />
                </div>
                <div className="sm:col-span-3">
                  <input
                    type="number"
                    min="1"
                    value={reqForm.floorNumber}
                    onChange={(e) => {
                      const nextFloor = e.target.value;
                      setReqForm((prev) => ({ ...prev, floorNumber: nextFloor }));
                      if (lookupApt && String(lookupApt.floorNumber) !== nextFloor) {
                        setLookupApt(null);
                      }
                      if (lookupError) setLookupError('');
                    }}
                    placeholder="Số tầng (VD: 12)"
                    className="w-full rounded-lg border border-ocean-border/25 bg-white px-3 py-2 text-sm text-ocean-text placeholder:text-ocean-text/45 focus:border-ocean-primary focus:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary/25"
                  />
                </div>
                <div className="sm:col-span-4">
                  <Button
                    type="button"
                    variant="secondary"
                    className="w-full"
                    loading={lookingUp}
                    onClick={() => handleLookupApartment()}
                  >
                    <Search className="h-4 w-4" /> Kiểm tra căn hộ
                  </Button>
                </div>
              </div>

              {forgotCodeOpen && (
                <div className="rounded-xl border border-ocean-primary/25 bg-ocean-surface/50 p-3.5 space-y-3 text-xs">
                  <div className="font-semibold text-ocean-text">
                    Hướng dẫn & Tra cứu nhanh khi không nhớ mã căn hộ
                  </div>
                  <p className="text-ocean-text/75 leading-relaxed">
                    Bạn có thể kiểm tra mã căn hộ trên Hợp đồng mua bán/thuê, Thông báo phí hàng tháng, hoặc chọn chính xác Tòa nhà + Tầng + Số căn hộ bên dưới (nếu vẫn gặp khó khăn, vui lòng liên hệ Văn phòng Ban quản lý để được hỗ trợ).
                  </p>
                  <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 items-end">
                    <Select
                      label="Tòa nhà"
                      value={forgotBuildingId}
                      onChange={(e) => setForgotBuildingId(e.target.value)}
                    >
                      <option value="">Chọn tòa</option>
                      {buildings.map((b) => (
                        <option key={b.id} value={b.id}>{b.name} ({b.code})</option>
                      ))}
                    </Select>
                    <Input
                      label="Số tầng"
                      type="number"
                      min="1"
                      placeholder="VD: 12"
                      value={forgotFloorNumber}
                      onChange={(e) => setForgotFloorNumber(e.target.value)}
                    />
                    <Input
                      label="Số căn hộ"
                      placeholder="VD: 05"
                      value={forgotApartmentNumber}
                      onChange={(e) => setForgotApartmentNumber(e.target.value)}
                    />
                    <Button
                      type="button"
                      size="sm"
                      loading={lookingUpLocation}
                      onClick={handleLookupByLocation}
                    >
                      Tìm mã căn hộ
                    </Button>
                  </div>
                </div>
              )}

              {lookupApt && (
                <div className="rounded-lg border border-semantic-success/30 bg-green-50/70 p-3 text-xs text-ocean-text space-y-1.5">
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 font-semibold text-semantic-success">
                      <CheckCircle2 className="h-4 w-4" />
                      Đã xác nhận căn hộ {lookupApt.apartmentCode}
                    </span>
                    <Badge variant={lookupStatusMeta.variant}>
                      {lookupStatusMeta.label}
                    </Badge>
                  </div>
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-ocean-text/80">
                    <div>
                      Tòa nhà: <strong>{lookupApt.buildingName || '—'}</strong>
                    </div>
                    <div>
                      Tầng: <strong>{lookupApt.floorName}</strong>
                    </div>
                    <div>
                      Số căn: <strong>{lookupApt.apartmentNumber || '—'}</strong>
                    </div>
                    <div>
                      Diện tích: <strong>{lookupApt.area} m²</strong>
                    </div>
                  </div>
                </div>
              )}

              {lookupError && (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-lg border border-semantic-danger/30 bg-red-50 px-3 py-2 text-xs text-semantic-danger"
                >
                  <AlertCircle className="h-4 w-4 mt-0.5 shrink-0" />
                  <span>{lookupError}</span>
                </div>
              )}
            </div>
          )}

          {!editingRejectedReq && (
            <div className="space-y-2">
              <span className="block text-sm font-medium text-ocean-text">
                Chọn loại quan hệ với căn hộ
              </span>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                {REQUEST_TYPE_OPTIONS.map((opt) => {
                  const Icon = opt.icon;
                  const active = reqForm.requestType === opt.value;
                  return (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() =>
                        setReqForm((prev) => ({
                          ...prev,
                          requestType: opt.value,
                          documentType: opt.defaultDocType,
                        }))
                      }
                      className={`text-left rounded-xl border p-3 transition-colors ${
                        active
                          ? 'border-ocean-primary bg-ocean-surface text-ocean-primary-strong'
                          : 'border-ocean-border/20 bg-white hover:bg-ocean-surface/50'
                      }`}
                    >
                      <Icon className="h-4 w-4 text-ocean-primary mb-1.5" />
                      <div className="text-xs font-semibold">{opt.label}</div>
                      <div className="text-[11px] text-ocean-text/65 mt-0.5 leading-snug">
                        {opt.desc}
                      </div>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {reqForm.requestType === 'OWNERSHIP' && (
            <div className="space-y-3 rounded-lg border border-ocean-border/15 bg-ocean-surface/30 p-3.5">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <Select
                  label="Hình thức sở hữu"
                  value={reqForm.ownershipType}
                  onChange={(e) =>
                    setReqForm((prev) => ({
                      ...prev,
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
                  min="0.01"
                  max="100"
                  disabled={reqForm.ownershipType === 'SOLE'}
                  value={reqForm.ownershipPercentage}
                  onChange={(e) =>
                    setReqForm((prev) => ({
                      ...prev,
                      ownershipPercentage: e.target.value,
                    }))
                  }
                />
              </div>
              <Input
                label="Số Giấy chứng nhận / Sổ hồng (nếu có)"
                placeholder="VD: CS 123456"
                value={reqForm.ownershipCertificateNo}
                onChange={(e) =>
                  setReqForm((prev) => ({
                    ...prev,
                    ownershipCertificateNo: e.target.value,
                  }))
                }
              />
              <Checkbox
                label="Tôi cũng trực tiếp sinh sống tại căn hộ này"
                checked={reqForm.alsoResiding}
                onChange={(e) =>
                  setReqForm((prev) => ({
                    ...prev,
                    alsoResiding: e.target.checked,
                  }))
                }
              />
            </div>
          )}

          {reqForm.requestType === 'FAMILY_MEMBER' && (
            <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/30 p-3.5">
              <Input
                label="Tên chủ sở hữu / chủ hộ bảo lãnh (nếu có)"
                placeholder="VD: Nguyễn Văn An"
                value={reqForm.sponsorName}
                onChange={(e) =>
                  setReqForm((prev) => ({ ...prev, sponsorName: e.target.value }))
                }
              />
            </div>
          )}

          {reqForm.requestType === 'TENANCY' && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 rounded-lg border border-ocean-border/15 bg-ocean-surface/30 p-3.5">
              <Input
                label="Tên bên cho thuê (tùy chọn)"
                placeholder="Nguyễn Văn Chủ Nhà"
                value={reqForm.landlordName}
                onChange={(e) =>
                  setReqForm((prev) => ({ ...prev, landlordName: e.target.value }))
                }
              />
              <Input
                label="SĐT bên cho thuê (tùy chọn)"
                placeholder="0901234567"
                value={reqForm.landlordPhone}
                onChange={(e) =>
                  setReqForm((prev) => ({ ...prev, landlordPhone: e.target.value }))
                }
              />
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label={
                reqForm.requestType === 'OWNERSHIP'
                  ? 'Ngày bắt đầu sở hữu'
                  : reqForm.requestType === 'TENANCY'
                  ? 'Ngày bắt đầu thuê'
                  : 'Ngày bắt đầu cư trú'
              }
              type="date"
              required
              value={reqForm.startDate}
              onChange={(e) =>
                setReqForm((prev) => ({ ...prev, startDate: e.target.value }))
              }
            />

            {reqForm.requestType === 'TENANCY' ? (
              <Input
                label="Ngày kết thúc thuê"
                type="date"
                required
                value={reqForm.endDate}
                onChange={(e) =>
                  setReqForm((prev) => ({ ...prev, endDate: e.target.value }))
                }
              />
            ) : (
              <Input
                label="Số CCCD/CMND (tùy chọn để đối chiếu)"
                placeholder="001090001122"
                value={reqForm.idCardNumber}
                onChange={(e) =>
                  setReqForm((prev) => ({ ...prev, idCardNumber: e.target.value }))
                }
              />
            )}
          </div>

          {reqForm.requestType === 'TENANCY' && (
            <Input
              label="Số CCCD/CMND người thuê (tùy chọn)"
              placeholder="001090001122"
              value={reqForm.idCardNumber}
              onChange={(e) =>
                setReqForm((prev) => ({ ...prev, idCardNumber: e.target.value }))
              }
            />
          )}

          <Textarea
            label="Thông tin bổ sung cho Ban quản lý"
            placeholder={
              reqForm.requestType === 'FAMILY_MEMBER'
                ? 'Ghi rõ họ tên chủ hộ và quan hệ gia đình (VD: Con của chủ hộ Nguyễn Văn A)...'
                : 'Thông tin xác minh thêm (nếu có)...'
            }
            value={reqForm.note}
            onChange={(e) =>
              setReqForm((prev) => ({ ...prev, note: e.target.value }))
            }
          />

          <div className="rounded-lg border border-dashed border-ocean-border/30 p-3.5 space-y-3">
            <div className="text-xs font-semibold text-ocean-text">
              Giấy tờ minh chứng đính kèm (nếu có — PDF/JPG/PNG/WEBP, tối đa 5MB)
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <Select
                label="Loại tài liệu"
                value={reqForm.documentType}
                onChange={(e) =>
                  setReqForm((prev) => ({ ...prev, documentType: e.target.value }))
                }
              >
                {Object.entries(DOCUMENT_TYPE_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </Select>
              <div className="space-y-2">
                <label className="block text-sm font-medium text-ocean-text">
                  Chọn tệp tài liệu
                </label>
                <input
                  type="file"
                  accept=".pdf,image/jpeg,image/png,image/webp"
                  onChange={(e) =>
                    setReqForm((prev) => ({
                      ...prev,
                      file: e.target.files?.[0] || null,
                    }))
                  }
                  className="block w-full text-xs text-ocean-text file:mr-3 file:rounded-lg file:border file:border-ocean-border/20 file:bg-ocean-surface file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-ocean-primary-strong hover:file:bg-ocean-surface-muted"
                />
              </div>
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button
              variant="secondary"
              onClick={() => setRequestModalOpen(false)}
            >
              Hủy
            </Button>
            <Button type="submit" loading={submittingReq}>
              {editingRejectedReq ? 'Gửi lại hồ sơ' : 'Gửi yêu cầu xác minh'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Modal: Request Detail */}
      <Modal
        open={Boolean(detailRequest)}
        onClose={() => setDetailRequest(null)}
        title={`Chi tiết hồ sơ căn hộ ${detailRequest?.apartmentCode || ''}`}
        maxWidth="max-w-2xl"
      >
        {detailRequest && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-2 gap-3 rounded-lg bg-ocean-surface/40 p-3.5 border border-ocean-border/15">
              <div>
                <span className="text-ocean-text/65">Mã căn hộ:</span>{' '}
                <strong>{detailRequest.apartmentCode}</strong> ({detailRequest.floorName})
              </div>
              <div>
                <span className="text-ocean-text/65">Trạng thái:</span>{' '}
                <Badge
                  variant={
                    RESIDENCY_REQUEST_STATUS_META[detailRequest.status]?.variant ||
                    'neutral'
                  }
                >
                  {RESIDENCY_REQUEST_STATUS_META[detailRequest.status]?.label ||
                    detailRequest.status}
                </Badge>
              </div>
              <div>
                <span className="text-ocean-text/65">Loại quan hệ:</span>{' '}
                <strong>
                  {RESIDENCY_REQUEST_TYPE_LABELS[detailRequest.requestType]} (
                  {detailRequest.relationshipType})
                </strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Kênh đăng ký:</span>{' '}
                <strong>{REGISTRATION_CHANNEL_LABELS[detailRequest.channel] || 'Trực tuyến'}</strong>
              </div>
              <div>
                <span className="text-ocean-text/65">Từ ngày:</span>{' '}
                <strong>{formatDate(detailRequest.startDate)}</strong>
                {detailRequest.endDate ? ` → ${formatDate(detailRequest.endDate)}` : ''}
              </div>
              {detailRequest.requestType === 'OWNERSHIP' && (
                <div>
                  <span className="text-ocean-text/65">Tỷ lệ sở hữu:</span>{' '}
                  <strong>{detailRequest.ownershipPercentage ?? 100}%</strong>
                </div>
              )}
              {detailRequest.sponsorName && (
                <div>
                  <span className="text-ocean-text/65">Chủ hộ bảo lãnh:</span>{' '}
                  <strong>{detailRequest.sponsorName}</strong>
                </div>
              )}
              {detailRequest.landlordName && (
                <div>
                  <span className="text-ocean-text/65">Bên cho thuê:</span>{' '}
                  <strong>{detailRequest.landlordName}</strong>
                </div>
              )}
            </div>

            {detailRequest.rejectionReason && (
              <div
                className={`rounded-lg border p-3 text-xs ${
                  detailRequest.status === 'NEED_MORE_INFO'
                    ? 'border-amber-300 bg-amber-50 text-amber-800'
                    : 'border-semantic-danger/30 bg-red-50 text-semantic-danger'
                }`}
              >
                <strong>
                  {detailRequest.status === 'NEED_MORE_INFO'
                    ? 'Yêu cầu bổ sung từ Ban quản lý:'
                    : 'Lý do từ chối:'}
                </strong>{' '}
                {detailRequest.rejectionReason}
              </div>
            )}

            <div>
              <div className="flex items-center justify-between mb-2">
                <h4 className="font-semibold text-ocean-text">Tài liệu xác minh</h4>
                {(detailRequest.status === 'PENDING' ||
                  detailRequest.status === 'REJECTED' ||
                  detailRequest.status === 'NEED_MORE_INFO') && (
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => openUploadModal(detailRequest)}
                  >
                    <FileUp className="h-3.5 w-3.5" /> Tải thêm
                  </Button>
                )}
              </div>
              {detailRequest.documents?.length > 0 ? (
                <div className="space-y-2">
                  {detailRequest.documents.map((doc) => (
                    <div
                      key={doc.id}
                      className="flex items-center justify-between gap-3 rounded-lg border border-ocean-border/15 px-3 py-2"
                    >
                      <div className="min-w-0">
                        <div className="font-medium truncate">{doc.fileName}</div>
                        <div className="text-xs text-ocean-text/60">
                          {DOCUMENT_TYPE_LABELS[doc.documentType] || doc.documentType} ·{' '}
                          {Math.max(1, Math.round((doc.fileSize || 0) / 1024))} KB
                        </div>
                      </div>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => handleDownloadProtectedDocument(doc)}
                      >
                        <Download className="h-3.5 w-3.5" /> Tải về
                      </Button>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-ocean-text/60">Chưa có tài liệu nào được tải lên.</p>
              )}
            </div>

            {detailRequest.logs?.length > 0 && (
              <div>
                <h4 className="font-semibold text-ocean-text mb-2">Lịch sử xử lý</h4>
                <div className="space-y-1.5 max-h-40 overflow-y-auto">
                  {detailRequest.logs.map((l) => (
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
          </div>
        )}
      </Modal>

      {/* Modal: Upload Additional Document */}
      <Modal
        open={Boolean(uploadTargetReq)}
        onClose={() => setUploadTargetReq(null)}
        title={`Tải tài liệu cho hồ sơ ${uploadTargetReq?.apartmentCode || ''}`}
      >
        <form onSubmit={handleUploadDocument} className="space-y-4">
          <Select
            label="Loại tài liệu"
            value={uploadDocType}
            onChange={(e) => setUploadDocType(e.target.value)}
          >
            {Object.entries(DOCUMENT_TYPE_LABELS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </Select>

          <div className="space-y-2">
            <label className="block text-sm font-medium text-ocean-text">
              Chọn tệp (PDF, JPG, PNG, WEBP — tối đa 5MB)
            </label>
            <input
              type="file"
              accept=".pdf,image/jpeg,image/png,image/webp"
              onChange={(e) => setUploadFile(e.target.files?.[0] || null)}
              className="block w-full text-xs text-ocean-text file:mr-3 file:rounded-lg file:border file:border-ocean-border/20 file:bg-ocean-surface file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-ocean-primary-strong"
            />
          </div>

          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button
              variant="secondary"
              onClick={() => setUploadTargetReq(null)}
            >
              Đóng
            </Button>
            <Button type="submit" loading={uploadingDoc}>
              Tải lên
            </Button>
          </div>
        </form>
      </Modal>

      {/* Modal: Invite Family Member */}
      <Modal
        open={Boolean(inviteApt)}
        onClose={() => setInviteApt(null)}
        title={`Mời thành viên tham gia căn hộ ${inviteApt?.apartmentCode || ''}`}
      >
        <form onSubmit={handleCreateInvitation} className="space-y-4">
          <Input
            label="Họ tên thành viên"
            required
            placeholder="Nguyễn Thị B"
            value={inviteForm.inviteeName}
            onChange={(e) =>
              setInviteForm((p) => ({ ...p, inviteeName: e.target.value }))
            }
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Số điện thoại"
              required
              placeholder="0901234567"
              value={inviteForm.inviteePhone}
              onChange={(e) =>
                setInviteForm((p) => ({ ...p, inviteePhone: e.target.value }))
              }
            />
            <Input
              label="Email (nếu có)"
              type="email"
              placeholder="member@example.com"
              value={inviteForm.inviteeEmail}
              onChange={(e) =>
                setInviteForm((p) => ({ ...p, inviteeEmail: e.target.value }))
              }
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Select
              label="Vai trò cư trú"
              value={inviteForm.relationshipType}
              onChange={(e) =>
                setInviteForm((p) => ({ ...p, relationshipType: e.target.value }))
              }
            >
              <option value="MEMBER">Thành viên gia đình</option>
              <option value="TENANT">Người thuê</option>
            </Select>
            <Input
              label="Ngày bắt đầu cư trú"
              type="date"
              required
              value={inviteForm.startDate}
              onChange={(e) =>
                setInviteForm((p) => ({ ...p, startDate: e.target.value }))
              }
            />
          </div>
          <Textarea
            label="Ghi chú"
            placeholder="VD: Vợ/chồng/con/ông bà cư trú tại căn hộ..."
            value={inviteForm.note}
            onChange={(e) =>
              setInviteForm((p) => ({ ...p, note: e.target.value }))
            }
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setInviteApt(null)}>
              Hủy
            </Button>
            <Button type="submit" loading={submittingInvite}>
              Gửi lời mời
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

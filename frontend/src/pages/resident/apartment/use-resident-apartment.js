import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Home, KeyRound, Users } from 'lucide-react';
import { buildingApi, residencyApi } from '../../../services/endpoints';
import { APARTMENT_STATUS_META, extractApiError } from '../../../utils/formatters';
import { authAlert, authToast, mapAuthApiError } from '../../../utils/swal';
import { fileAdapter } from '../../../platform';

export const REQUEST_TYPE_OPTIONS = [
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
  documentType: REQUEST_TYPE_OPTIONS.find((o) => o.value === type)?.defaultDocType || 'OTHER',
  file: null,
});

export function useResidentApartment() {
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

  const openCreateRequest = useCallback(
    (type = 'OWNERSHIP') => {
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
    },
    [buildings, profile?.idCardNumber],
  );

  useEffect(() => {
    const typeParam = searchParams.get('type');
    if (typeParam && ['OWNERSHIP', 'TENANCY', 'FAMILY_MEMBER'].includes(typeParam)) {
      openCreateRequest(typeParam);
    }
  }, [searchParams, openCreateRequest]);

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
      ownershipPercentage:
        req.ownershipPercentage != null ? String(req.ownershipPercentage) : '100',
      ownershipCertificateNo: req.ownershipCertificateNo || '',
      landlordName: req.landlordName || '',
      landlordPhone: req.landlordPhone || '',
      sponsorName: req.sponsorName || '',
      startDate: req.startDate || todayIso(),
      endDate: req.endDate || '',
      idCardNumber: req.idCardNumber || profile?.idCardNumber || '',
      note: req.note || '',
      documentType:
        REQUEST_TYPE_OPTIONS.find((o) => o.value === req.requestType)?.defaultDocType || 'OTHER',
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
          ownershipType: reqForm.requestType === 'OWNERSHIP' ? reqForm.ownershipType : null,
          ownershipPercentage: ownershipPctPayload,
          ownershipCertificateNo:
            reqForm.requestType === 'OWNERSHIP'
              ? reqForm.ownershipCertificateNo.trim() || null
              : null,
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
          ownershipType: reqForm.requestType === 'OWNERSHIP' ? reqForm.ownershipType : null,
          ownershipPercentage: ownershipPctPayload,
          ownershipCertificateNo:
            reqForm.requestType === 'OWNERSHIP'
              ? reqForm.ownershipCertificateNo.trim() || null
              : null,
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
        await residencyApi.uploadDocument(saved.id, reqForm.documentType, reqForm.file);
      }

      setRequestModalOpen(false);
      await authAlert.success({
        title: editingRejectedReq ? 'Đã gửi lại hồ sơ' : 'Đã gửi yêu cầu liên kết căn hộ',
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
      REQUEST_TYPE_OPTIONS.find((o) => o.value === req.requestType)?.defaultDocType || 'OTHER',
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
      await residencyApi.uploadDocument(uploadTargetReq.id, uploadDocType, uploadFile);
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

  const incomingInvites = invitations.filter((i) => i.incomingForCurrentUser);
  const sentInvites = invitations.filter((i) => !i.incomingForCurrentUser);
  const lookupStatusMeta = lookupApt
    ? APARTMENT_STATUS_META[lookupApt.status] || {
        label: lookupApt.status,
        variant: 'neutral',
      }
    : null;

  return {
    buildings,
    detailRequest,
    editingRejectedReq,
    error,
    forgotApartmentNumber,
    forgotBuildingId,
    forgotCodeOpen,
    forgotFloorNumber,
    handleAcceptInvitation,
    handleCancelInvitation,
    handleCancelRequest,
    handleCreateInvitation,
    handleDownloadProtectedDocument,
    handleLookupApartment,
    handleLookupByLocation,
    handleOpenDetail,
    handleSubmitRequest,
    handleUploadDocument,
    incomingInvites,
    inviteApt,
    inviteForm,
    load,
    loading,
    lookingUp,
    lookingUpLocation,
    lookupApt,
    lookupError,
    lookupStatusMeta,
    openCreateRequest,
    openResubmitModal,
    openUploadModal,
    overviews,
    profile,
    reqForm,
    requestModalOpen,
    requests,
    sentInvites,
    setDetailRequest,
    setForgotApartmentNumber,
    setForgotBuildingId,
    setForgotCodeOpen,
    setForgotFloorNumber,
    setInviteApt,
    setInviteForm,
    setLookupApt,
    setLookupError,
    setReqForm,
    setRequestModalOpen,
    setUploadDocType,
    setUploadFile,
    setUploadTargetReq,
    submittingInvite,
    submittingReq,
    todayIso,
    uploadDocType,
    uploadTargetReq,
    uploadingDoc,
  };
}

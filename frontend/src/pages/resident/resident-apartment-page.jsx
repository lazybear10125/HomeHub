import { CheckCircle2, Plus } from 'lucide-react';
import { REGISTRATION_CHANNEL_LABELS } from '../../utils/formatters';
import { Button, ErrorState, LoadingState } from '../../components/ui';
import { ResidencyRequestModals } from './apartment/residency-request-modals';
import { VerifiedApartmentsSection } from './apartment/verified-apartments-section';
import { ResidencyRequestsSection } from './apartment/residency-requests-section';
import { REQUEST_TYPE_OPTIONS, useResidentApartment } from './apartment/use-resident-apartment';

export function ResidentApartmentPage() {
  const {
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
  } = useResidentApartment();

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Căn hộ & Quan hệ cư trú</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Nhập mã căn hộ do Ban quản lý cung cấp để gửi yêu cầu liên kết sở hữu, thuê hoặc thành
            viên gia đình
          </p>
        </div>
        <Button onClick={() => openCreateRequest('OWNERSHIP')}>
          <Plus className="h-4 w-4" /> Liên kết căn hộ bằng mã
        </Button>
      </div>

      <VerifiedApartmentsSection
        openCreateRequest={openCreateRequest}
        overviews={overviews}
        setInviteApt={setInviteApt}
        setInviteForm={setInviteForm}
        todayIso={todayIso}
      />
      <ResidencyRequestsSection
        Plus={Plus}
        handleAcceptInvitation={handleAcceptInvitation}
        handleCancelInvitation={handleCancelInvitation}
        handleCancelRequest={handleCancelRequest}
        handleOpenDetail={handleOpenDetail}
        incomingInvites={incomingInvites}
        openCreateRequest={openCreateRequest}
        openResubmitModal={openResubmitModal}
        openUploadModal={openUploadModal}
        profile={profile}
        requests={requests}
        sentInvites={sentInvites}
      />
      <ResidencyRequestModals
        CheckCircle2={CheckCircle2}
        REGISTRATION_CHANNEL_LABELS={REGISTRATION_CHANNEL_LABELS}
        REQUEST_TYPE_OPTIONS={REQUEST_TYPE_OPTIONS}
        buildings={buildings}
        detailRequest={detailRequest}
        editingRejectedReq={editingRejectedReq}
        forgotApartmentNumber={forgotApartmentNumber}
        forgotBuildingId={forgotBuildingId}
        forgotCodeOpen={forgotCodeOpen}
        forgotFloorNumber={forgotFloorNumber}
        handleCreateInvitation={handleCreateInvitation}
        handleDownloadProtectedDocument={handleDownloadProtectedDocument}
        handleLookupApartment={handleLookupApartment}
        handleLookupByLocation={handleLookupByLocation}
        handleSubmitRequest={handleSubmitRequest}
        handleUploadDocument={handleUploadDocument}
        inviteApt={inviteApt}
        inviteForm={inviteForm}
        lookingUp={lookingUp}
        lookingUpLocation={lookingUpLocation}
        lookupApt={lookupApt}
        lookupError={lookupError}
        lookupStatusMeta={lookupStatusMeta}
        openUploadModal={openUploadModal}
        reqForm={reqForm}
        requestModalOpen={requestModalOpen}
        setDetailRequest={setDetailRequest}
        setForgotApartmentNumber={setForgotApartmentNumber}
        setForgotBuildingId={setForgotBuildingId}
        setForgotCodeOpen={setForgotCodeOpen}
        setForgotFloorNumber={setForgotFloorNumber}
        setInviteApt={setInviteApt}
        setInviteForm={setInviteForm}
        setLookupApt={setLookupApt}
        setLookupError={setLookupError}
        setReqForm={setReqForm}
        setRequestModalOpen={setRequestModalOpen}
        setUploadDocType={setUploadDocType}
        setUploadFile={setUploadFile}
        setUploadTargetReq={setUploadTargetReq}
        submittingInvite={submittingInvite}
        submittingReq={submittingReq}
        uploadDocType={uploadDocType}
        uploadTargetReq={uploadTargetReq}
        uploadingDoc={uploadingDoc}
      />
    </div>
  );
}

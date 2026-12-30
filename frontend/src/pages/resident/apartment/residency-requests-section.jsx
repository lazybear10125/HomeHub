import { Check, Eye, FileUp, RefreshCw, XCircle } from 'lucide-react';
import {
  INVITATION_STATUS_META,
  RELATIONSHIP_LABELS,
  RESIDENCY_REQUEST_STATUS_META,
  RESIDENCY_REQUEST_TYPE_LABELS,
  RESIDENCY_STATUS_META,
  formatDate,
  formatDateTime,
} from '../../../utils/formatters';
import { Badge, Button, Card } from '../../../components/ui';
import { DataTable } from '../../../components/data-table';

export function ResidencyRequestsSection({
  Plus,
  handleAcceptInvitation,
  handleCancelInvitation,
  handleCancelRequest,
  handleOpenDetail,
  incomingInvites,
  openCreateRequest,
  openResubmitModal,
  openUploadModal,
  profile,
  requests,
  sentInvites,
}) {
  return (
    <>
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

      {/* My Residency Requests */}
      <Card
        title="Yêu cầu liên kết căn hộ của tôi"
        subtitle="Theo dõi trạng thái xác minh, bổ sung giấy tờ hoặc gửi lại hồ sơ bị từ chối"
        action={
          <Button size="sm" variant="secondary" onClick={() => openCreateRequest('OWNERSHIP')}>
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
                    {(r.status === 'REJECTED' || r.status === 'NEED_MORE_INFO') &&
                      r.rejectionReason && (
                        <div
                          className={`text-xs max-w-xs ${r.status === 'NEED_MORE_INFO' ? 'text-amber-700' : 'text-semantic-danger'}`}
                        >
                          {r.status === 'NEED_MORE_INFO' ? 'Yêu cầu bổ sung:' : 'Lý do:'}{' '}
                          {r.rejectionReason}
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
                  <Button size="sm" variant="secondary" onClick={() => handleOpenDetail(r.id)}>
                    <Eye className="h-3.5 w-3.5" /> Chi tiết
                  </Button>
                  {(r.status === 'PENDING' ||
                    r.status === 'REJECTED' ||
                    r.status === 'NEED_MORE_INFO') && (
                    <Button size="sm" variant="secondary" onClick={() => openUploadModal(r)}>
                      <FileUp className="h-3.5 w-3.5" /> Tài liệu
                    </Button>
                  )}
                  {(r.status === 'REJECTED' || r.status === 'NEED_MORE_INFO') && (
                    <Button size="sm" onClick={() => openResubmitModal(r)}>
                      <RefreshCw className="h-3.5 w-3.5" /> Gửi lại
                    </Button>
                  )}
                  {(r.status === 'PENDING' || r.status === 'NEED_MORE_INFO') && (
                    <Button size="sm" variant="danger" onClick={() => handleCancelRequest(r)}>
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
                    <Button size="sm" variant="danger" onClick={() => handleCancelInvitation(i)}>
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
                  const meta = RESIDENCY_STATUS_META[r.status] || {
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
    </>
  );
}

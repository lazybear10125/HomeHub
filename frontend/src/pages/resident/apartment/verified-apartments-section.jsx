import { Plus, UserPlus } from 'lucide-react';
import {
  APARTMENT_STATUS_META,
  OWNERSHIP_TYPE_LABELS,
  RELATIONSHIP_LABELS,
  RESIDENCY_STATUS_META,
  formatDate,
} from '../../../utils/formatters';
import { Badge, Button, Card, EmptyState } from '../../../components/ui';
import { DataTable } from '../../../components/data-table';

export function VerifiedApartmentsSection({
  openCreateRequest,
  overviews,
  setInviteApt,
  setInviteForm,
  todayIso,
}) {
  return (
    <>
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
                              {OWNERSHIP_TYPE_LABELS[own.ownershipType] || own.ownershipType} (
                              {own.ownershipPercentage ?? 100}%)
                            </span>
                            <Badge variant={own.active ? 'success' : 'neutral'}>
                              {own.active ? 'Đang sở hữu' : 'Đã kết thúc'}
                            </Badge>
                          </div>
                          <div className="text-xs text-ocean-text/70">
                            Từ ngày: {formatDate(own.startDate)}
                            {own.endDate ? ` · Đến: ${formatDate(own.endDate)}` : ''}
                            {own.ownershipCertificateNo
                              ? ` · Số sổ: ${own.ownershipCertificateNo}`
                              : ''}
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
                        const resStatus = RESIDENCY_STATUS_META[res.status] || {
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
    </>
  );
}

import { useEffect, useState } from 'react';
import { buildingApi } from '../../services/endpoints';
import { APARTMENT_STATUS_META, extractApiError, formatDate, RELATIONSHIP_LABELS } from '../../utils/formatters';
import { Badge, Card, EmptyState, ErrorState, LoadingState } from '../../components/ui';
import { DataTable } from '../../components/DataTable';

export function ResidentApartmentPage() {
  const [apartments, setApartments] = useState([]);
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [apts, prof] = await Promise.all([
        buildingApi.myApartments(),
        buildingApi.myResidentProfile(),
      ]);
      setApartments(apts || []);
      setProfile(prof);
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-ocean-text">Thông tin căn hộ & Cư trú</h1>
        <p className="text-sm text-ocean-text/65 mt-1">Chi tiết căn hộ đang cư trú và thành viên cùng hộ</p>
      </div>

      {apartments.length === 0 ? (
        <Card>
          <EmptyState title="Chưa có căn hộ" description="Tài khoản của bạn chưa được gắn vào căn hộ nào." />
        </Card>
      ) : (
        apartments.map((apt) => {
          const st = APARTMENT_STATUS_META[apt.status] || { label: apt.status, variant: 'neutral' };
          return (
            <Card
              key={apt.id}
              title={`Căn hộ ${apt.apartmentCode} — ${apt.floorName}`}
              action={<Badge variant={st.variant}>{st.label}</Badge>}
            >
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-sm mb-5">
                <div><span className="text-ocean-text/65">Diện tích:</span> <strong>{apt.area} m²</strong></div>
                <div><span className="text-ocean-text/65">Số phòng:</span> <strong>{apt.roomCount}</strong></div>
                <div><span className="text-ocean-text/65">Số thành viên:</span> <strong>{apt.activeResidentCount}</strong></div>
                <div><span className="text-ocean-text/65">Ghi chú:</span> <strong>{apt.note || '—'}</strong></div>
              </div>
              <DataTable
                data={(apt.activeResidents || []).filter((r) => r.active)}
                columns={[
                  { key: 'residentName', title: 'Họ tên' },
                  { key: 'residentPhone', title: 'Điện thoại' },
                  { key: 'relationshipType', title: 'Vai trò', render: (r) => RELATIONSHIP_LABELS[r.relationshipType] },
                  { key: 'startDate', title: 'Ngày vào ở', render: (r) => formatDate(r.startDate) },
                ]}
              />
            </Card>
          );
        })
      )}

      {profile && (
        <Card title="Lịch sử cư trú của tôi">
          <DataTable
            data={profile.residencies || []}
            columns={[
              { key: 'apartmentCode', title: 'Căn hộ', render: (r) => <strong>{r.apartmentCode}</strong> },
              { key: 'relationshipType', title: 'Vai trò', render: (r) => RELATIONSHIP_LABELS[r.relationshipType] },
              { key: 'startDate', title: 'Từ ngày', render: (r) => formatDate(r.startDate) },
              { key: 'endDate', title: 'Đến ngày', render: (r) => formatDate(r.endDate) },
              {
                key: 'active',
                title: 'Trạng thái',
                render: (r) => <Badge variant={r.active ? 'success' : 'neutral'}>{r.active ? 'Đang ở' : 'Đã chuyển'}</Badge>,
              },
            ]}
          />
        </Card>
      )}
    </div>
  );
}

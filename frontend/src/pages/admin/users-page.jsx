import { useCallback, useEffect, useState } from 'react';
import { Edit2, KeyRound, Lock, Plus, Shield, Unlock } from 'lucide-react';
import { usersApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { extractApiError, formatDateTime, ROLE_LABELS } from '../../utils/formatters';
import { Badge, Button, Card, Checkbox, Input, Select } from '../../components/ui';
import { DataTable, Pagination, SearchFilterBar } from '../../components/data-table';
import { ConfirmDialog, Modal } from '../../components/modal';

const ALL_ROLES = ['ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN', 'RESIDENT'];

export function UsersPage() {
  const toast = useToast();
  const [items, setItems] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [keyword, setKeyword] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({
    username: '',
    password: '',
    fullName: '',
    email: '',
    phone: '',
    roles: ['RESIDENT'],
  });
  const [submitting, setSubmitting] = useState(false);

  const [roleModalUser, setRoleModalUser] = useState(null);
  const [selectedRoles, setSelectedRoles] = useState([]);
  const [statusConfirmUser, setStatusConfirmUser] = useState(null);
  const [editUser, setEditUser] = useState(null);
  const [editForm, setEditForm] = useState({ fullName: '', email: '', phone: '' });
  const [resetLinkModal, setResetLinkModal] = useState(null);

  const debouncedKeyword = useDebounce(keyword);

  const load = useCallback(
    async (targetPage = 0) => {
      setLoading(true);
      setError('');
      try {
        const res = await usersApi.list({
          keyword: debouncedKeyword || undefined,
          role: roleFilter || undefined,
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
    [debouncedKeyword, roleFilter, statusFilter],
  );

  useEffect(() => {
    load(0);
  }, [load]);

  const handleCreate = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await usersApi.create(form);
      toast.success('Tạo tài khoản thành công');
      setCreateOpen(false);
      setForm({
        username: '',
        password: '',
        fullName: '',
        email: '',
        phone: '',
        roles: ['RESIDENT'],
      });
      load(0);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleRole = (role, list, setter) => {
    if (list.includes(role)) {
      if (list.length === 1) return;
      setter(list.filter((r) => r !== role));
    } else {
      setter([...list, role]);
    }
  };

  const handleSaveRoles = async () => {
    setSubmitting(true);
    try {
      await usersApi.assignRoles(roleModalUser.id, selectedRoles);
      toast.success('Cập nhật vai trò thành công');
      setRoleModalUser(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleStatus = async () => {
    const nextStatus = statusConfirmUser.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE';
    setSubmitting(true);
    try {
      await usersApi.updateStatus(statusConfirmUser.id, nextStatus);
      toast.success(nextStatus === 'LOCKED' ? 'Đã khóa tài khoản' : 'Đã mở khóa tài khoản');
      setStatusConfirmUser(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveEditUser = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await usersApi.update(editUser.id, editForm);
      toast.success('Đã cập nhật thông tin tài khoản');
      setEditUser(null);
      load(page);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSendReset = async (u) => {
    try {
      const res = await usersApi.sendReset(u.id);
      if (res?.emailSent) {
        toast.success(`Đã gửi email đặt lại mật khẩu tới ${u.email}`);
      } else if (res?.resetLink) {
        setResetLinkModal({ username: u.username, resetLink: res.resetLink });
      }
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Tài khoản & Phân quyền</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Quản lý tài khoản người dùng, gán vai trò và khóa/mở khóa
          </p>
        </div>
        <Button onClick={() => setCreateOpen(true)}>
          <Plus className="h-4 w-4" /> Thêm tài khoản
        </Button>
      </div>

      <Card>
        <SearchFilterBar
          searchValue={keyword}
          onSearchChange={setKeyword}
          searchPlaceholder="Tìm username, họ tên, email..."
        >
          <Select
            value={roleFilter}
            onChange={(e) => setRoleFilter(e.target.value)}
            className="w-44"
          >
            <option value="">Tất cả vai trò</option>
            {ALL_ROLES.map((r) => (
              <option key={r} value={r}>
                {ROLE_LABELS[r]}
              </option>
            ))}
          </Select>
          <Select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="w-40"
          >
            <option value="">Mọi trạng thái</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="LOCKED">Đã khóa</option>
          </Select>
        </SearchFilterBar>

        <DataTable
          compact
          data={items}
          loading={loading}
          error={error}
          onRetry={() => load(page)}
          columns={[
            {
              key: 'username',
              title: 'Tài khoản',
              render: (u) => (
                <div className="min-w-0 max-w-[260px]">
                  <div className="flex items-baseline gap-1.5 min-w-0">
                    <span
                      className="font-semibold text-ocean-text truncate"
                      title={u.fullName || u.username}
                    >
                      {u.fullName || u.username}
                    </span>
                    <span
                      className="text-xs text-ocean-text/55 truncate max-w-[120px] shrink-0"
                      title={u.username}
                    >
                      @{u.username}
                    </span>
                  </div>
                  <div className="text-xs text-ocean-text/60 truncate" title={u.email || ''}>
                    {u.email || '—'}
                  </div>
                </div>
              ),
            },
            {
              key: 'roles',
              title: 'Vai trò',
              render: (u) => (
                <div className="flex flex-wrap gap-1 max-w-[155px]">
                  {(u.roles || []).map((r) => (
                    <Badge key={r} variant="primary">
                      {ROLE_LABELS[r] || r}
                    </Badge>
                  ))}
                </div>
              ),
            },
            {
              key: 'status',
              title: 'Trạng thái',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (u) => (
                <Badge variant={u.status === 'ACTIVE' ? 'success' : 'danger'}>
                  {u.status === 'ACTIVE' ? 'Hoạt động' : 'Đã khóa'}
                </Badge>
              ),
            },
            {
              key: 'lastLoginAt',
              title: 'Đăng nhập gần nhất',
              tdClassName: 'whitespace-nowrap text-xs text-ocean-text/75',
              render: (u) => formatDateTime(u.lastLoginAt),
            },
            {
              key: 'actions',
              title: 'Thao tác',
              className: 'text-right whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (u) => (
                <div className="flex items-center justify-end gap-1">
                  <Button
                    size="sm"
                    variant="ghost"
                    className="!px-2"
                    title="Sửa thông tin"
                    onClick={() => {
                      setEditUser(u);
                      setEditForm({
                        fullName: u.fullName || '',
                        email: u.email || '',
                        phone: u.phone || '',
                      });
                    }}
                  >
                    <Edit2 className="h-3.5 w-3.5" />
                  </Button>
                  <Button
                    size="sm"
                    variant="ghost"
                    className="!px-2"
                    title="Đặt lại mật khẩu"
                    onClick={() => handleSendReset(u)}
                  >
                    <KeyRound className="h-3.5 w-3.5" />
                  </Button>
                  <Button
                    size="sm"
                    variant="secondary"
                    className="!px-2 !gap-1"
                    onClick={() => {
                      setRoleModalUser(u);
                      setSelectedRoles(u.roles || []);
                    }}
                  >
                    <Shield className="h-3.5 w-3.5 shrink-0" /> Quyền
                  </Button>
                  <Button
                    size="sm"
                    variant={u.status === 'ACTIVE' ? 'danger' : 'success'}
                    className="!px-2 !gap-1"
                    onClick={() => setStatusConfirmUser(u)}
                  >
                    {u.status === 'ACTIVE' ? (
                      <Lock className="h-3.5 w-3.5 shrink-0" />
                    ) : (
                      <Unlock className="h-3.5 w-3.5 shrink-0" />
                    )}
                    {u.status === 'ACTIVE' ? 'Khóa' : 'Mở'}
                  </Button>
                </div>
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

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Tạo tài khoản mới">
        <form onSubmit={handleCreate} className="space-y-4">
          <Input
            label="Tên đăng nhập"
            required
            value={form.username}
            onChange={(e) => setForm({ ...form, username: e.target.value })}
          />
          <Input
            label="Mật khẩu"
            type="password"
            required
            minLength={6}
            value={form.password}
            onChange={(e) => setForm({ ...form, password: e.target.value })}
          />
          <Input
            label="Họ và tên"
            required
            value={form.fullName}
            onChange={(e) => setForm({ ...form, fullName: e.target.value })}
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Email"
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
            />
            <Input
              label="Số điện thoại"
              value={form.phone}
              onChange={(e) => setForm({ ...form, phone: e.target.value })}
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-ocean-text/85 mb-2">Vai trò</label>
            <div className="flex flex-wrap gap-3">
              {ALL_ROLES.map((r) => (
                <Checkbox
                  key={r}
                  label={ROLE_LABELS[r]}
                  checked={form.roles.includes(r)}
                  onChange={() =>
                    handleToggleRole(r, form.roles, (roles) => setForm({ ...form, roles }))
                  }
                />
              ))}
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-4 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setCreateOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Tạo tài khoản
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(roleModalUser)}
        onClose={() => setRoleModalUser(null)}
        title={`Phân quyền: ${roleModalUser?.username || ''}`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setRoleModalUser(null)}>
              Hủy
            </Button>
            <Button onClick={handleSaveRoles} loading={submitting}>
              Lưu quyền
            </Button>
          </>
        }
      >
        <div className="space-y-3">
          {ALL_ROLES.map((r) => (
            <div key={r} className="block">
              <Checkbox
                label={`${ROLE_LABELS[r]} (${r})`}
                checked={selectedRoles.includes(r)}
                onChange={() => handleToggleRole(r, selectedRoles, setSelectedRoles)}
              />
            </div>
          ))}
        </div>
      </Modal>

      <ConfirmDialog
        open={Boolean(statusConfirmUser)}
        onClose={() => setStatusConfirmUser(null)}
        onConfirm={handleToggleStatus}
        loading={submitting}
        variant={statusConfirmUser?.status === 'ACTIVE' ? 'danger' : 'success'}
        title={statusConfirmUser?.status === 'ACTIVE' ? 'Khóa tài khoản' : 'Mở khóa tài khoản'}
        message={`Bạn có chắc muốn ${statusConfirmUser?.status === 'ACTIVE' ? 'khóa' : 'mở khóa'} tài khoản "${statusConfirmUser?.username}"?`}
      />

      <Modal
        open={Boolean(editUser)}
        onClose={() => setEditUser(null)}
        title={`Sửa tài khoản: ${editUser?.username || ''}`}
      >
        <form onSubmit={handleSaveEditUser} className="space-y-4">
          <Input
            label="Họ và tên"
            required
            value={editForm.fullName}
            onChange={(e) => setEditForm({ ...editForm, fullName: e.target.value })}
          />
          <Input
            label="Email"
            type="email"
            value={editForm.email}
            onChange={(e) => setEditForm({ ...editForm, email: e.target.value })}
          />
          <Input
            label="Số điện thoại"
            value={editForm.phone}
            onChange={(e) => setEditForm({ ...editForm, phone: e.target.value })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setEditUser(null)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Lưu thay đổi
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(resetLinkModal)}
        onClose={() => setResetLinkModal(null)}
        title={`Liên kết đặt lại mật khẩu (${resetLinkModal?.username || ''})`}
      >
        <div className="space-y-3 text-sm">
          <p className="text-ocean-text/75">
            Gửi liên kết dùng một lần này để người dùng tự thiết lập mật khẩu mới:
          </p>
          <input
            readOnly
            value={resetLinkModal?.resetLink || ''}
            onClick={(e) => e.target.select()}
            className="w-full rounded-lg border border-ocean-border/25 bg-ocean-surface px-3 py-2 text-xs font-mono"
          />
          <div className="flex justify-end gap-2">
            <Button
              size="sm"
              onClick={() => {
                navigator.clipboard?.writeText(resetLinkModal?.resetLink || '');
                toast.success('Đã sao chép liên kết');
              }}
            >
              Sao chép liên kết
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}

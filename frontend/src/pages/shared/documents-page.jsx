import { useCallback, useEffect, useState } from 'react';
import { Download, FileText, Plus, Trash2 } from 'lucide-react';
import { documentsApi } from '../../services/endpoints';
import { useAuth } from '../../contexts/auth-context';
import { useToast } from '../../contexts/toast-context';
import { fileAdapter } from '../../platform';
import { extractApiError, formatDateTime } from '../../utils/formatters';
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
import { Modal } from '../../components/modal';
import { paginateItems, Pagination } from '../../components/data-table';

const DOC_CATEGORY_LABELS = {
  REGULATION: 'Nội quy tòa nhà',
  GUIDE: 'Hướng dẫn cư dân',
  FORM: 'Biểu mẫu đăng ký',
  NOTICE: 'Văn bản thông báo',
};

export function DocumentsPage() {
  const toast = useToast();
  const { hasAnyRole } = useAuth();
  const isStaff = hasAnyRole(['ADMIN', 'MANAGER']);

  const [docs, setDocs] = useState([]);
  const [docPage, setDocPage] = useState(0);
  const [categoryFilter, setCategoryFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [uploadOpen, setUploadOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({
    title: '',
    category: 'REGULATION',
    description: '',
    contentSummary: '',
    published: true,
    file: null,
  });

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setDocs(await documentsApi.list(categoryFilter ? { category: categoryFilter } : undefined));
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [categoryFilter]);

  useEffect(() => {
    setDocPage(0);
    load();
  }, [load]);

  const handleUpload = async (e) => {
    e.preventDefault();
    if (!form.file) {
      toast.error('Vui lòng chọn tệp PDF hoặc hình ảnh');
      return;
    }
    setSubmitting(true);
    try {
      await documentsApi.upload(form);
      toast.success('Đã tải lên tài liệu');
      setUploadOpen(false);
      setForm({
        title: '',
        category: 'REGULATION',
        description: '',
        contentSummary: '',
        published: true,
        file: null,
      });
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleDownload = async (doc) => {
    try {
      const resp = await documentsApi.downloadBlob(doc.id);
      const contentType = resp.headers?.['content-type'] || doc.contentType || 'application/pdf';
      const result = await fileAdapter.downloadBlobFile({
        blob: resp.data,
        fileName: doc.fileName || `tai-lieu-${doc.id}`,
        contentType,
        openPrompt: fileAdapter.isNativeFileHandler(),
      });
      if (result.mode === 'native' && result.savedToDocuments) {
        toast.success(`Đã lưu tài liệu vào ${result.savedLocation}`);
      }
    } catch (err) {
      toast.error(extractApiError(err, 'Không thể tải tài liệu'));
    }
  };

  const handleDelete = async (doc) => {
    try {
      await documentsApi.remove(doc.id);
      toast.success('Đã xóa tài liệu');
      load();
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Tài liệu & Nội quy tòa nhà</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Kho lưu trữ nội quy vận hành, quy định PCCC và biểu mẫu cho cư dân
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Select
            value={categoryFilter}
            onChange={(e) => setCategoryFilter(e.target.value)}
            className="w-48"
          >
            <option value="">Tất cả phân loại</option>
            {Object.entries(DOC_CATEGORY_LABELS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </Select>
          {isStaff && (
            <Button onClick={() => setUploadOpen(true)}>
              <Plus className="h-4 w-4" /> Tải tài liệu lên
            </Button>
          )}
        </div>
      </div>

      {loading ? (
        <LoadingState />
      ) : error ? (
        <ErrorState message={error} onRetry={load} />
      ) : docs.length === 0 ? (
        <Card>
          <EmptyState title="Chưa có tài liệu nào" />
        </Card>
      ) : (
        (() => {
          const pagedDocs = paginateItems(docs, docPage, 6);
          return (
            <div className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {pagedDocs.items.map((doc) => (
                  <Card key={doc.id}>
                    <div className="flex items-start justify-between gap-3">
                      <div className="space-y-1">
                        <div className="flex items-center gap-2">
                          <FileText className="h-4 w-4 text-ocean-primary shrink-0" />
                          <h3 className="font-semibold text-ocean-text">{doc.title}</h3>
                        </div>
                        <div className="flex flex-wrap gap-1.5">
                          <Badge variant="info">
                            {DOC_CATEGORY_LABELS[doc.category] || doc.category}
                          </Badge>
                          {!doc.published && <Badge variant="warning">Nội bộ</Badge>}
                        </div>
                        {doc.description && (
                          <p className="text-sm text-ocean-text/75 pt-1">{doc.description}</p>
                        )}
                        {doc.contentSummary && (
                          <div className="mt-2 rounded-lg bg-ocean-surface p-2.5 text-xs text-ocean-text/80 whitespace-pre-line">
                            {doc.contentSummary}
                          </div>
                        )}
                        <div className="text-xs text-ocean-text/55 pt-1">
                          {doc.fileName} · {formatDateTime(doc.createdAt)}
                        </div>
                      </div>
                      <div className="flex flex-col gap-1.5 shrink-0">
                        <Button size="sm" variant="secondary" onClick={() => handleDownload(doc)}>
                          <Download className="h-3.5 w-3.5" /> Tải
                        </Button>
                        {isStaff && (
                          <Button size="sm" variant="ghost" onClick={() => handleDelete(doc)}>
                            <Trash2 className="h-3.5 w-3.5 text-semantic-danger" />
                          </Button>
                        )}
                      </div>
                    </div>
                  </Card>
                ))}
              </div>
              <Pagination
                page={pagedDocs.page}
                totalPages={pagedDocs.totalPages}
                totalElements={pagedDocs.totalElements}
                onPageChange={setDocPage}
              />
            </div>
          );
        })()
      )}

      <Modal
        open={uploadOpen}
        onClose={() => setUploadOpen(false)}
        title="Tải lên tài liệu / nội quy"
      >
        <form onSubmit={handleUpload} className="space-y-4">
          <Input
            label="Tiêu đề tài liệu"
            required
            value={form.title}
            onChange={(e) => setForm({ ...form, title: e.target.value })}
          />
          <Select
            label="Phân loại"
            value={form.category}
            onChange={(e) => setForm({ ...form, category: e.target.value })}
          >
            {Object.entries(DOC_CATEGORY_LABELS).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </Select>
          <Input
            label="Mô tả ngắn"
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
          />
          <Textarea
            label="Tóm tắt nội dung chính (hỗ trợ trợ lý AI giải đáp cư dân)"
            rows={3}
            value={form.contentSummary}
            onChange={(e) => setForm({ ...form, contentSummary: e.target.value })}
          />
          <div>
            <label className="block text-sm font-medium text-ocean-text mb-1">
              Tệp đính kèm (PDF/JPG/PNG/WEBP)
            </label>
            <input
              type="file"
              accept="application/pdf,image/jpeg,image/png,image/webp"
              onChange={(e) => setForm({ ...form, file: e.target.files?.[0] || null })}
              className="text-sm"
            />
          </div>
          <Checkbox
            label="Công khai cho cư dân xem"
            checked={form.published}
            onChange={(e) => setForm({ ...form, published: e.target.checked })}
          />
          <div className="flex justify-end gap-2 pt-3 border-t border-ocean-border/10">
            <Button variant="secondary" onClick={() => setUploadOpen(false)}>
              Hủy
            </Button>
            <Button type="submit" loading={submitting}>
              Tải lên
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

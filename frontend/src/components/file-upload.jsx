import { useRef, useState } from 'react';
import { Camera, Upload, X, Eye } from 'lucide-react';
import { filesApi } from '../services/endpoints';
import { extractApiError, resolveMediaUrl } from '../utils/formatters';
import { useToast } from '../contexts/toast-context';
import { mediaAdapter } from '../platform';
import { ImagePreviewModal } from './modal';

export function FileUpload({
  files = [],
  onChange,
  maxFiles = 5,
  stage = 'REPORT',
  label = 'Đính kèm hình ảnh',
}) {
  const [uploading, setUploading] = useState(false);
  const [previewUrl, setPreviewUrl] = useState(null);
  const inputRef = useRef(null);
  const toast = useToast();
  const isNative = mediaAdapter.isNativeMediaSupported();

  const processFiles = async (selected) => {
    if (!selected || selected.length === 0) return;
    if (files.length + selected.length > maxFiles) {
      toast.error(`Chỉ được tải lên tối đa ${maxFiles} ảnh`);
      return;
    }

    setUploading(true);
    try {
      const uploaded = [];
      for (const file of selected) {
        if (!['image/jpeg', 'image/jpg', 'image/png', 'image/webp'].includes(file.type)) {
          toast.error(`Tệp "${file.name}" không đúng định dạng ảnh (JPG/PNG/WEBP)`);
          continue;
        }
        if (file.size > 5 * 1024 * 1024) {
          toast.error(`Tệp "${file.name}" vượt quá 5MB`);
          continue;
        }
        const res = await filesApi.uploadImage(file);
        uploaded.push({
          fileUrl: res.url,
          fileName: res.fileName,
          fileType: res.contentType,
          fileSize: res.size,
          attachmentStage: stage,
        });
      }
      if (uploaded.length > 0) {
        onChange([...files, ...uploaded]);
        toast.success(`Đã tải lên ${uploaded.length} ảnh`);
      }
    } catch (err) {
      toast.error(extractApiError(err, 'Tải ảnh thất bại'));
    } finally {
      setUploading(false);
    }
  };

  const handleSelect = async (e) => {
    const selected = Array.from(e.target.files || []);
    e.target.value = '';
    await processFiles(selected);
  };

  const handleNativeCapture = async (preferCamera) => {
    if (uploading) return;
    const remaining = maxFiles - files.length;
    if (remaining <= 0) {
      toast.error(`Chỉ được tải lên tối đa ${maxFiles} ảnh`);
      return;
    }
    try {
      if (preferCamera) {
        const captured = await mediaAdapter.captureOrPickSingleImage({ preferCamera: true });
        if (captured) await processFiles([captured]);
      } else {
        const picked = await mediaAdapter.pickMultipleImages({ limit: remaining });
        if (picked && picked.length > 0) await processFiles(picked);
      }
    } catch (err) {
      toast.error(extractApiError(err, 'Không thể truy cập Camera hoặc Thư viện ảnh'));
    }
  };

  const removeAt = (idx) => {
    onChange(files.filter((_, i) => i !== idx));
  };

  return (
    <div className="space-y-2">
      <label className="block text-sm font-medium text-ocean-text">{label}</label>
      {isNative ? (
        <div className="grid grid-cols-2 gap-2.5">
          <button
            type="button"
            disabled={uploading}
            onClick={() => handleNativeCapture(true)}
            className="flex items-center justify-center gap-2 rounded-lg border border-ocean-border/25 bg-ocean-surface px-3 py-3.5 text-xs font-medium text-ocean-primary-strong hover:bg-ocean-surface-muted disabled:opacity-60"
          >
            <Camera className="h-4 w-4 text-ocean-primary" />
            <span>{uploading ? 'Đang xử lý...' : 'Chụp ảnh mới'}</span>
          </button>
          <button
            type="button"
            disabled={uploading}
            onClick={() => handleNativeCapture(false)}
            className="flex items-center justify-center gap-2 rounded-lg border border-ocean-border/25 bg-ocean-surface px-3 py-3.5 text-xs font-medium text-ocean-primary-strong hover:bg-ocean-surface-muted disabled:opacity-60"
          >
            <Upload className="h-4 w-4 text-ocean-primary" />
            <span>{uploading ? 'Đang tải...' : 'Thư viện ảnh'}</span>
          </button>
        </div>
      ) : (
        <label className="flex cursor-pointer items-center justify-center gap-2 rounded-lg border-2 border-dashed border-ocean-border/25 bg-ocean-surface px-4 py-4 text-sm text-ocean-primary-strong hover:border-ocean-primary hover:bg-ocean-surface-muted/60 transition-colors duration-fast">
          <Upload className="h-4 w-4 text-ocean-primary" />
          <span>{uploading ? 'Đang tải lên...' : 'Chọn ảnh JPG, PNG, WEBP (tối đa 5MB/ảnh)'}</span>
          <input
            ref={inputRef}
            type="file"
            accept="image/jpeg,image/png,image/webp"
            multiple
            disabled={uploading}
            onChange={handleSelect}
            className="hidden"
          />
        </label>
      )}

      {files.length > 0 && (
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-1">
          {files.map((item, idx) => (
            <div
              key={idx}
              className="group relative rounded-lg border border-ocean-border/15 overflow-hidden bg-ocean-surface"
            >
              <img
                src={resolveMediaUrl(item.fileUrl)}
                alt={item.fileName}
                className="h-24 w-full object-cover"
              />
              <div className="absolute top-1.5 right-1.5 flex items-center gap-1.5 sm:opacity-0 sm:group-hover:opacity-100 sm:group-focus-within:opacity-100 transition-opacity duration-fast">
                <button
                  type="button"
                  onClick={() => setPreviewUrl(resolveMediaUrl(item.fileUrl))}
                  aria-label="Xem ảnh"
                  className="rounded-full border border-ocean-border/20 bg-white p-1.5 text-ocean-text hover:bg-ocean-surface focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
                >
                  <Eye className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => removeAt(idx)}
                  aria-label="Xóa ảnh"
                  className="rounded-full bg-semantic-danger p-1.5 text-white hover:bg-red-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      <ImagePreviewModal imageUrl={previewUrl} onClose={() => setPreviewUrl(null)} />
    </div>
  );
}

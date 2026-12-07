import { useState } from 'react';
import { Upload, X, Eye } from 'lucide-react';
import { filesApi } from '../services/endpoints';
import { extractApiError } from '../utils/formatters';
import { useToast } from '../contexts/ToastContext';
import { ImagePreviewModal } from './Modal';

export function FileUpload({ files = [], onChange, maxFiles = 5, stage = 'REPORT', label = 'Đính kèm hình ảnh' }) {
  const [uploading, setUploading] = useState(false);
  const [previewUrl, setPreviewUrl] = useState(null);
  const toast = useToast();

  const handleSelect = async (e) => {
    const selected = Array.from(e.target.files || []);
    e.target.value = '';
    if (selected.length === 0) return;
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

  const removeAt = (idx) => {
    onChange(files.filter((_, i) => i !== idx));
  };

  return (
    <div className="space-y-2">
      <label className="block text-sm font-medium text-slate-700">{label}</label>
      <label className="flex cursor-pointer items-center justify-center gap-2 rounded-lg border-2 border-dashed border-slate-300 bg-slate-50 px-4 py-4 text-sm text-slate-600 hover:border-blue-400 hover:bg-blue-50/40 transition-colors">
        <Upload className="h-4 w-4 text-blue-600" />
        <span>{uploading ? 'Đang tải lên...' : 'Chọn ảnh JPG, PNG, WEBP (tối đa 5MB/ảnh)'}</span>
        <input
          type="file"
          accept="image/jpeg,image/png,image/webp"
          multiple
          disabled={uploading}
          onChange={handleSelect}
          className="hidden"
        />
      </label>

      {files.length > 0 && (
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-1">
          {files.map((item, idx) => (
            <div key={idx} className="group relative rounded-lg border border-slate-200 overflow-hidden bg-slate-100">
              <img src={item.fileUrl} alt={item.fileName} className="h-24 w-full object-cover" />
              <div className="absolute inset-0 bg-slate-900/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center gap-2">
                <button
                  type="button"
                  onClick={() => setPreviewUrl(item.fileUrl)}
                  className="rounded-full bg-white p-1.5 text-slate-700 hover:bg-slate-100"
                >
                  <Eye className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={() => removeAt(idx)}
                  className="rounded-full bg-rose-600 p-1.5 text-white hover:bg-rose-700"
                >
                  <X className="h-4 w-4" />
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

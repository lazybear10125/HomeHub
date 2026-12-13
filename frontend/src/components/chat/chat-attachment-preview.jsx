import { useEffect, useState } from 'react';
import { Download, Eye, FileText, Loader2, X, ZoomIn } from 'lucide-react';
import { chatApi } from '../../services/endpoints';
import { fileAdapter } from '../../platform';
import { formatFileSize, getFileExtensionBadge } from '../../utils/chat-helpers';

function ChatImageAttachment({ attachment }) {
  const [objectUrl, setObjectUrl] = useState(null);
  const [imageBlob, setImageBlob] = useState(null);
  const [error, setError] = useState(false);
  const [lightboxOpen, setLightboxOpen] = useState(false);

  useEffect(() => {
    let active = true;
    let createdUrl = null;
    setError(false);

    chatApi
      .downloadAttachmentBlob(attachment.id)
      .then((res) => {
        if (!active) return;
        setImageBlob(res.data);
        createdUrl = URL.createObjectURL(res.data);
        setObjectUrl(createdUrl);
      })
      .catch(() => {
        if (active) setError(true);
      });

    return () => {
      active = false;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [attachment.id]);

  const handleDownloadImage = async () => {
    if (!imageBlob && !objectUrl) return;
    try {
      await fileAdapter.downloadBlobFile({
        blob: imageBlob,
        fileName: attachment.fileName || 'homehub-image.jpg',
        contentType: attachment.contentType || 'image/jpeg',
      });
    } catch {
      // Ignore user cancellation
    }
  };

  if (error) {
    return (
      <div className="rounded-lg border border-red-200 bg-red-50/80 px-2.5 py-1.5 text-xs text-red-700">
        Không thể tải ảnh: {attachment.fileName}
      </div>
    );
  }

  if (!objectUrl) {
    return (
      <div className="flex h-28 w-44 items-center justify-center rounded-lg border border-ocean-border/15 bg-slate-100 text-xs text-ocean-text/60">
        <Loader2 className="mr-1.5 h-4 w-4 animate-spin" />
        Đang tải ảnh...
      </div>
    );
  }

  return (
    <>
      <button
        type="button"
        onClick={() => setLightboxOpen(true)}
        className="group relative block overflow-hidden rounded-lg border border-ocean-border/15 bg-slate-100 text-left focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary"
      >
        <img
          src={objectUrl}
          alt={attachment.fileName}
          className="max-h-48 max-w-[230px] object-cover transition-transform group-hover:scale-[1.02]"
        />
        <span className="absolute bottom-1.5 right-1.5 inline-flex items-center gap-1 rounded-full bg-black/55 px-2 py-0.5 text-[10px] text-white opacity-0 transition-opacity group-hover:opacity-100">
          <ZoomIn className="h-3 w-3" />
          Phóng to
        </span>
      </button>

      {lightboxOpen && (
        <div
          className="fixed inset-0 z-[9500] flex items-center justify-center bg-black/75 p-4"
          onClick={() => setLightboxOpen(false)}
        >
          <div
            className="relative max-h-[90vh] max-w-[90vw]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="absolute -right-2 -top-2 flex items-center gap-1.5">
              <button
                type="button"
                onClick={handleDownloadImage}
                title="Tải ảnh xuống"
                aria-label="Tải ảnh xuống"
                className="rounded-full bg-white p-1.5 text-slate-800 shadow-lg hover:bg-slate-100"
              >
                <Download className="h-4 w-4" />
              </button>
              <button
                type="button"
                data-hh-modal-close="true"
                onClick={() => setLightboxOpen(false)}
                aria-label="Đóng ảnh xem lớn"
                className="rounded-full bg-white p-1.5 text-slate-800 shadow-lg hover:bg-slate-100"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <img
              src={objectUrl}
              alt={attachment.fileName}
              className="max-h-[85vh] max-w-[85vw] rounded-lg object-contain bg-white"
            />
            <div className="mt-2 text-center text-xs text-white/90">
              {attachment.fileName} ({formatFileSize(attachment.fileSize)})
            </div>
          </div>
        </div>
      )}
    </>
  );
}

function ChatFileAttachment({ attachment, isMine }) {
  const [downloading, setDownloading] = useState(false);
  const [previewUrl, setPreviewUrl] = useState(null);
  const [downloadError, setDownloadError] = useState('');

  const extBadge = getFileExtensionBadge(attachment.fileName, attachment.contentType);
  const isPdf =
    extBadge === 'PDF' ||
    String(attachment.contentType || '').toLowerCase().includes('pdf');

  useEffect(() => {
    return () => {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  const handleDownload = async () => {
    if (downloading) return;
    setDownloading(true);
    setDownloadError('');
    try {
      const res = await chatApi.downloadAttachmentBlob(attachment.id);
      await fileAdapter.downloadBlobFile({
        blob: res.data,
        fileName: attachment.fileName || 'tai-lieu',
        contentType: attachment.contentType || 'application/octet-stream',
      });
    } catch (err) {
      setDownloadError(err?.message || 'Không thể tải tệp');
    } finally {
      setDownloading(false);
    }
  };

  const handlePreviewPdf = async (e) => {
    e.stopPropagation();
    if (downloading || !isPdf) return;
    setDownloading(true);
    setDownloadError('');
    try {
      const res = await chatApi.downloadAttachmentBlob(attachment.id);
      const blob = new Blob([res.data], { type: 'application/pdf' });
      if (fileAdapter.isNativeFileHandler()) {
        await fileAdapter.openBlobFile({
          blob,
          fileName: attachment.fileName || 'tai-lieu.pdf',
          contentType: 'application/pdf',
        });
        return;
      }
      const url = URL.createObjectURL(blob);
      setPreviewUrl(url);
    } catch (err) {
      setDownloadError(err?.message || 'Không thể xem trước PDF');
    } finally {
      setDownloading(false);
    }
  };

  return (
    <>
      <div
        className={`flex w-full max-w-[260px] items-center gap-2 rounded-lg border px-2.5 py-2 text-left text-xs transition-colors ${
          isMine
            ? 'border-white/25 bg-white/15 text-white'
            : 'border-ocean-border/20 bg-white text-ocean-text'
        }`}
      >
        <div
          className={`flex h-8 w-8 shrink-0 flex-col items-center justify-center rounded-md text-[9px] font-bold ${
            isMine ? 'bg-white/20 text-white' : 'bg-ocean-primary/10 text-ocean-primary'
          }`}
        >
          <FileText className="h-3.5 w-3.5" />
          <span>{extBadge}</span>
        </div>

        <div className="min-w-0 flex-1">
          <div className="truncate font-medium" title={attachment.fileName}>
            {attachment.fileName}
          </div>
          <div className={`text-[10px] ${isMine ? 'text-white/75' : 'text-ocean-text/60'}`}>
            {extBadge} • {formatFileSize(attachment.fileSize)}
          </div>
          {downloadError && <div className="text-[10px] text-red-300">{downloadError}</div>}
        </div>

        <div className="flex shrink-0 items-center gap-1">
          {isPdf && (
            <button
              type="button"
              onClick={handlePreviewPdf}
              disabled={downloading}
              title="Xem trước PDF"
              className={`rounded p-1 transition-colors ${
                isMine ? 'hover:bg-white/20' : 'hover:bg-ocean-surface'
              }`}
            >
              <Eye className="h-3.5 w-3.5" />
            </button>
          )}
          <button
            type="button"
            onClick={handleDownload}
            disabled={downloading}
            title="Tải xuống"
            className={`rounded p-1 transition-colors ${
              isMine ? 'hover:bg-white/20' : 'hover:bg-ocean-surface'
            }`}
          >
            {downloading ? (
              <Loader2 className="h-3.5 w-3.5 animate-spin" />
            ) : (
              <Download className="h-3.5 w-3.5" />
            )}
          </button>
        </div>
      </div>

      {previewUrl && (
        <div
          className="fixed inset-0 z-[9500] flex items-center justify-center bg-black/75 p-4"
          onClick={() => {
            URL.revokeObjectURL(previewUrl);
            setPreviewUrl(null);
          }}
        >
          <div
            className="flex h-[88vh] w-full max-w-4xl flex-col overflow-hidden rounded-xl bg-white shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between border-b border-ocean-border/15 px-4 py-2.5">
              <div className="truncate text-xs font-semibold text-ocean-text">
                {attachment.fileName} ({formatFileSize(attachment.fileSize)})
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleDownload}
                  className="inline-flex items-center gap-1 rounded-lg border border-ocean-border/20 px-2.5 py-1 text-xs font-medium text-ocean-text hover:bg-ocean-surface"
                >
                  <Download className="h-3.5 w-3.5" />
                  Tải về
                </button>
                <button
                  type="button"
                  data-hh-modal-close="true"
                  onClick={() => {
                    URL.revokeObjectURL(previewUrl);
                    setPreviewUrl(null);
                  }}
                  className="rounded-lg p-1 text-ocean-text/60 hover:bg-slate-100 hover:text-ocean-text"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>
            <iframe
              src={previewUrl}
              title={attachment.fileName}
              className="flex-1 w-full border-0"
            />
          </div>
        </div>
      )}
    </>
  );
}

export function ChatAttachmentList({ attachments = [], isMine = false }) {
  if (!attachments || attachments.length === 0) return null;

  return (
    <div className="mt-1.5 flex flex-col gap-1.5">
      {attachments.map((att) =>
        att.attachmentKind === 'IMAGE' ? (
          <ChatImageAttachment key={att.id} attachment={att} />
        ) : (
          <ChatFileAttachment key={att.id} attachment={att} isMine={isMine} />
        )
      )}
    </div>
  );
}

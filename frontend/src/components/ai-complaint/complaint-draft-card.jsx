import { useEffect, useState } from 'react';
import { AlertTriangle, Check, CheckCircle2, FileEdit, Info, Pencil, Sparkles } from 'lucide-react';
import { PRIORITY_META } from '../../utils/formatters';
import { Badge, Button, Card, Input, Select, Textarea } from '../ui';
import { FileUpload } from '../file-upload';

export function ComplaintDraftCard({
  draft,
  apartments = [],
  categories = [],
  attachments = [],
  safetyWarning = null,
  readyForReview = false,
  submitting = false,
  validationErrors = {},
  onChangeField,
  onChangeAttachments,
  onConfirm,
  onFallbackToForm,
}) {
  const [isEditing, setIsEditing] = useState(true);
  const hasErrors = Object.values(validationErrors).some(Boolean);

  useEffect(() => {
    if (readyForReview && !hasErrors) {
      setIsEditing(false);
    }
  }, [readyForReview, hasErrors]);

  useEffect(() => {
    if (hasErrors) {
      setIsEditing(true);
    }
  }, [hasErrors]);

  const selectedApartment = apartments.find((a) => String(a.id) === String(draft.apartmentId));
  const selectedCategory = categories.find((c) => String(c.id) === String(draft.categoryId));
  const priorityMeta = PRIORITY_META[draft.priority || 'MEDIUM'] || PRIORITY_META.MEDIUM;
  const aiPriorityLabel = draft.aiSuggestedPriority
    ? PRIORITY_META[draft.aiSuggestedPriority]?.label || draft.aiSuggestedPriority
    : null;

  const showSummaryMode = readyForReview && !isEditing && !hasErrors;

  return (
    <Card
      title={
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2 min-w-0">
            <span>Bản xem trước phản ánh</span>
            <Badge variant="info">
              <Sparkles className="h-3 w-3 mr-1" />
              Đề xuất bởi AI
            </Badge>
          </div>
          {readyForReview && (
            <Button
              type="button"
              size="sm"
              variant="secondary"
              disabled={submitting}
              onClick={() => setIsEditing((prev) => !prev)}
            >
              {isEditing ? (
                <>
                  <Check className="h-3.5 w-3.5" /> Xem tóm tắt
                </>
              ) : (
                <>
                  <Pencil className="h-3.5 w-3.5" /> Chỉnh sửa
                </>
              )}
            </Button>
          )}
        </div>
      }
      subtitle="Thông tin dưới đây là gợi ý từ HomeHub AI. Bạn có thể chỉnh sửa trực tiếp trước khi xác nhận gửi."
      className={`min-w-0 ${readyForReview ? 'ring-2 ring-ocean-primary/25' : ''}`}
    >
      <div className="space-y-4 min-w-0">
        {safetyWarning && (
          <div className="rounded-lg border border-semantic-danger/40 bg-red-50 p-3 text-xs text-red-800 flex items-start gap-2 break-words">
            <AlertTriangle className="h-4 w-4 text-semantic-danger shrink-0 mt-0.5" />
            <div className="min-w-0">
              <div className="font-semibold">Cảnh báo an toàn khẩn cấp</div>
              <p className="mt-0.5">{safetyWarning}</p>
            </div>
          </div>
        )}

        {draft.aiSummary && (
          <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/60 px-3 py-2 text-xs text-ocean-text/85 break-words">
            <span className="font-semibold text-ocean-primary-strong">Tóm tắt AI: </span>
            {draft.aiSummary}
          </div>
        )}

        {showSummaryMode ? (
          <div className="space-y-3 rounded-xl border border-ocean-border/15 bg-ocean-surface/40 p-3.5 text-sm">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="min-w-0">
                <div className="text-xs text-ocean-text/60">Căn hộ</div>
                <div className="font-semibold text-ocean-text truncate">
                  {selectedApartment?.apartmentCode || 'Chưa chọn'}
                </div>
              </div>
              <div className="min-w-0">
                <div className="text-xs text-ocean-text/60">Danh mục (Đề xuất AI)</div>
                <div className="font-semibold text-ocean-text break-words">
                  {selectedCategory?.name || 'Chưa chọn'}
                </div>
                {draft.suggestedDepartment && (
                  <div className="text-xs text-ocean-primary-strong">
                    Bộ phận gợi ý: {draft.suggestedDepartment}
                  </div>
                )}
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="min-w-0">
                <div className="text-xs text-ocean-text/60">Mức độ ưu tiên</div>
                <div className="mt-0.5 flex flex-wrap items-center gap-1.5">
                  <Badge variant={priorityMeta.variant}>{priorityMeta.label}</Badge>
                  {aiPriorityLabel && (
                    <span className="text-xs text-ocean-text/65">
                      (AI gợi ý: {aiPriorityLabel})
                    </span>
                  )}
                </div>
              </div>
              <div className="min-w-0">
                <div className="text-xs text-ocean-text/60">Vị trí xảy ra sự cố</div>
                <div className="font-medium text-ocean-text break-words">
                  {draft.locationDetail || 'Chưa ghi rõ'}
                </div>
              </div>
            </div>

            <div className="min-w-0">
              <div className="text-xs text-ocean-text/60">Tiêu đề phản ánh</div>
              <div className="font-semibold text-ocean-text break-words">{draft.title}</div>
            </div>

            <div className="min-w-0">
              <div className="text-xs text-ocean-text/60">Mô tả chi tiết</div>
              <div className="text-ocean-text/90 whitespace-pre-wrap break-words [overflow-wrap:anywhere]">
                {draft.description}
              </div>
            </div>

            <FileUpload
              label="Hình ảnh minh họa (tùy chọn, tối đa 5 ảnh)"
              stage="REPORT"
              files={attachments}
              onChange={onChangeAttachments}
            />
          </div>
        ) : (
          <div className="space-y-4 min-w-0">
            <div className="grid grid-cols-1 2xl:grid-cols-2 gap-3">
              <Select
                label="Căn hộ *"
                aria-label="Căn hộ"
                value={draft.apartmentId || ''}
                error={validationErrors.apartmentId}
                onChange={(e) => onChangeField('apartmentId', e.target.value)}
              >
                <option value="">-- Chọn căn hộ --</option>
                {apartments.map((apt) => (
                  <option key={apt.id} value={apt.id}>
                    {apt.apartmentCode}
                  </option>
                ))}
              </Select>

              <div className="min-w-0">
                <Select
                  label="Danh mục sự cố *"
                  aria-label="Danh mục sự cố"
                  value={draft.categoryId || ''}
                  error={validationErrors.categoryId}
                  onChange={(e) => onChangeField('categoryId', e.target.value)}
                >
                  <option value="">-- Chọn danh mục --</option>
                  {categories.map((cat) => (
                    <option key={cat.id} value={cat.id}>
                      {cat.name}
                    </option>
                  ))}
                </Select>
                {draft.suggestedDepartment && (
                  <p className="text-xs text-ocean-primary-strong mt-1 break-words">
                    Đề xuất bộ phận: <strong>{draft.suggestedDepartment}</strong>
                  </p>
                )}
              </div>
            </div>

            <div className="grid grid-cols-1 2xl:grid-cols-2 gap-3">
              <div className="min-w-0">
                <Select
                  label="Mức độ ưu tiên"
                  aria-label="Mức độ ưu tiên"
                  value={draft.priority || 'MEDIUM'}
                  onChange={(e) => onChangeField('priority', e.target.value)}
                >
                  <option value="LOW">Thấp</option>
                  <option value="MEDIUM">Trung bình</option>
                  <option value="HIGH">Cao</option>
                  <option value="URGENT">Khẩn cấp</option>
                </Select>
                {aiPriorityLabel && (
                  <p className="text-xs text-ocean-text/65 mt-1">
                    AI đề xuất: <span className="font-medium">{aiPriorityLabel}</span>
                  </p>
                )}
              </div>

              <Input
                label="Vị trí xảy ra sự cố"
                aria-label="Vị trí xảy ra sự cố"
                placeholder="VD: Phòng tắm chính / Hành lang tầng 5"
                value={draft.locationDetail || ''}
                maxLength={255}
                error={validationErrors.locationDetail}
                onChange={(e) => onChangeField('locationDetail', e.target.value)}
              />
            </div>

            <Input
              label="Tiêu đề phản ánh *"
              aria-label="Tiêu đề phản ánh"
              placeholder="Tóm tắt ngắn gọn sự cố"
              value={draft.title || ''}
              maxLength={200}
              error={validationErrors.title}
              onChange={(e) => onChangeField('title', e.target.value)}
            />

            <Textarea
              label="Mô tả chi tiết *"
              aria-label="Mô tả chi tiết"
              rows={4}
              placeholder="Mô tả cụ thể tình trạng, thời gian xảy ra, mức độ ảnh hưởng..."
              value={draft.description || ''}
              error={validationErrors.description}
              onChange={(e) => onChangeField('description', e.target.value)}
            />

            <FileUpload
              label="Hình ảnh minh họa (tùy chọn, tối đa 5 ảnh)"
              stage="REPORT"
              files={attachments}
              onChange={onChangeAttachments}
            />
          </div>
        )}

        <div className="rounded-lg border border-amber-200 bg-amber-50/80 px-3 py-2 text-xs text-amber-900 flex items-start gap-2 break-words">
          <Info className="h-4 w-4 text-semantic-warning shrink-0 mt-0.5" />
          <span>
            Lưu ý trước khi gửi: Các giá trị AI gợi ý chỉ mang tính hỗ trợ. Vui lòng kiểm tra kỹ căn
            hộ, vị trí và nội dung trước khi bấm <strong>Xác nhận gửi phản ánh</strong>.
          </span>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-3 border-t border-ocean-border/10">
          <Button
            type="button"
            variant="secondary"
            size="sm"
            disabled={submitting}
            onClick={onFallbackToForm}
            className="w-full sm:w-auto"
          >
            <FileEdit className="h-4 w-4 shrink-0" />
            Chuyển form truyền thống
          </Button>

          <Button
            type="button"
            size="sm"
            loading={submitting}
            disabled={submitting || apartments.length === 0}
            onClick={onConfirm}
            className="w-full sm:w-auto"
          >
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            Xác nhận gửi phản ánh
          </Button>
        </div>
      </div>
    </Card>
  );
}

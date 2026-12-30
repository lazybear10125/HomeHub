import { useState } from 'react';
import { AlertTriangle, Check, Copy, RefreshCw, Sparkles } from 'lucide-react';
import { homehubAiApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { PRIORITY_META } from '../../utils/formatters';
import { formatAiErrorMessage } from '../../utils/ai-complaint-helpers';
import { Badge, Button, Card } from '../ui';

export function ComplaintAiAssistantPanel({ complaint, onUseReply }) {
  const toast = useToast();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [analysis, setAnalysis] = useState(null);
  const [copied, setCopied] = useState(false);

  if (!complaint) return null;

  const handleAnalyze = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await homehubAiApi.analyzeComplaint(complaint.id);
      setAnalysis(data);
    } catch (err) {
      setError(formatAiErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const handleCopyReply = async () => {
    if (!analysis?.suggestedResidentReply) return;
    try {
      await navigator.clipboard.writeText(analysis.suggestedResidentReply);
      setCopied(true);
      toast.success('Đã sao chép mẫu phản hồi');
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      toast.error('Trình duyệt không cho phép sao chép tự động');
    }
  };

  const priorityMeta = analysis?.suggestedPriority
    ? PRIORITY_META[analysis.suggestedPriority] || {
        label: analysis.suggestedPriority,
        variant: 'neutral',
      }
    : null;

  return (
    <Card
      title="Phân tích & Đề xuất bởi Google Gemini AI"
      subtitle="Hỗ trợ Ban quản lý & Kỹ thuật phân loại, đề xuất hướng xử lý và soạn phản hồi — không tự động đổi trạng thái"
      action={
        <Button
          size="sm"
          variant={analysis ? 'secondary' : 'primary'}
          onClick={handleAnalyze}
          loading={loading}
        >
          {analysis ? <RefreshCw className="h-3.5 w-3.5" /> : <Sparkles className="h-3.5 w-3.5" />}
          {analysis ? 'Phân tích lại' : 'Phân tích bằng Gemini AI'}
        </Button>
      }
    >
      {error && (
        <div className="rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-start gap-2">
            <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5 text-amber-600" />
            <span>{error}</span>
          </div>
          <Button size="sm" variant="secondary" onClick={handleAnalyze} loading={loading}>
            <RefreshCw className="h-3.5 w-3.5" /> Thử lại
          </Button>
        </div>
      )}

      {!analysis && !error && !loading && (
        <p className="text-sm text-ocean-text/65">
          Nhấn <strong>Phân tích bằng Gemini AI</strong> để AI tóm tắt nội dung sự cố, đề xuất phân
          loại/ưu tiên, hướng xử lý nội bộ và mẫu phản hồi lịch sự gửi cư dân.
        </p>
      )}

      {loading && !analysis && (
        <p className="text-sm text-ocean-text/70">
          Đang gửi nội dung phản ánh tới Google Gemini để phân tích...
        </p>
      )}

      {analysis && (
        <div className="space-y-4 text-sm">
          {analysis.safetyWarning && (
            <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-xs text-red-800 flex items-start gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5 text-red-600" />
              <span>{analysis.safetyWarning}</span>
            </div>
          )}

          <div className="flex flex-wrap items-center gap-2">
            <Badge variant="info">Nhóm AI nhận diện: {analysis.categoryClassification}</Badge>
            {priorityMeta && (
              <Badge variant={priorityMeta.variant}>Đề xuất ưu tiên: {priorityMeta.label}</Badge>
            )}
            <span className="text-xs text-ocean-text/55">{analysis.aiLabel}</span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/60 p-3">
              <div className="text-xs font-semibold uppercase text-ocean-text/65 mb-1">
                Tóm tắt nội dung
              </div>
              <p className="text-ocean-text whitespace-pre-line">{analysis.summary}</p>
              {analysis.priorityReason && (
                <p className="text-xs text-ocean-text/70 mt-2">
                  <strong>Lý do ưu tiên:</strong> {analysis.priorityReason}
                </p>
              )}
            </div>

            <div className="rounded-lg border border-ocean-border/15 bg-ocean-surface/60 p-3">
              <div className="text-xs font-semibold uppercase text-ocean-text/65 mb-1">
                Đề xuất hướng xử lý cho BQL / KT
              </div>
              <p className="text-ocean-text whitespace-pre-line">{analysis.suggestedResolution}</p>
            </div>
          </div>

          <div className="rounded-lg border border-ocean-primary/25 bg-white p-3.5 space-y-2.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold uppercase text-ocean-primary-strong">
                Mẫu phản hồi đề xuất gửi cư dân
              </span>
              <div className="flex flex-wrap gap-2">
                <Button size="sm" variant="secondary" onClick={handleCopyReply}>
                  {copied ? (
                    <Check className="h-3.5 w-3.5 text-emerald-600" />
                  ) : (
                    <Copy className="h-3.5 w-3.5" />
                  )}
                  {copied ? 'Đã sao chép' : 'Sao chép'}
                </Button>
                {onUseReply && (
                  <Button
                    size="sm"
                    onClick={() => {
                      onUseReply(analysis.suggestedResidentReply);
                      toast.info(
                        'Đã đưa mẫu phản hồi vào ô bình luận. Vui lòng kiểm tra trước khi gửi.',
                      );
                    }}
                  >
                    Sử dụng nội dung đề xuất
                  </Button>
                )}
              </div>
            </div>
            <p className="text-ocean-text/90 whitespace-pre-line">
              {analysis.suggestedResidentReply}
            </p>
          </div>
        </div>
      )}
    </Card>
  );
}

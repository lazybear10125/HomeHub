import { useCallback, useEffect, useState } from 'react';
import { Download, FileSpreadsheet } from 'lucide-react';
import { dashboardApi } from '../../services/endpoints';
import { useToast } from '../../contexts/toast-context';
import { useDebounce } from '../../hooks/use-debounce';
import { fileAdapter } from '../../platform';
import { FEE_CATEGORY_LABELS, extractApiError, formatCurrency } from '../../utils/formatters';
import {
  Badge,
  Button,
  Card,
  ErrorState,
  Input,
  LoadingState,
  Select,
  StatCard,
} from '../../components/ui';
import { DataTable, paginateItems, Pagination, SearchFilterBar } from '../../components/data-table';

export function ReportsPage() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [year, setYear] = useState('');
  const [month, setMonth] = useState('');
  const debouncedYear = useDebounce(year, 350);
  const [periodPage, setPeriodPage] = useState(0);
  const [categoryPage, setCategoryPage] = useState(0);
  const [debtPage, setDebtPage] = useState(0);
  const [debtKeyword, setDebtKeyword] = useState('');
  const [debtFilter, setDebtFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const buildParams = useCallback(
    (targetYear = year) => ({
      year: targetYear ? Number(targetYear) : undefined,
      month: month ? Number(month) : undefined,
    }),
    [year, month],
  );

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setData(await dashboardApi.financialReport(buildParams(debouncedYear)));
    } catch (err) {
      setError(extractApiError(err));
    } finally {
      setLoading(false);
    }
  }, [buildParams, debouncedYear]);

  useEffect(() => {
    setPeriodPage(0);
    setCategoryPage(0);
    setDebtPage(0);
    load();
  }, [load]);

  const triggerDownload = async (blob, filename, contentType) => {
    const result = await fileAdapter.downloadBlobFile({
      blob,
      fileName: filename,
      contentType,
      openPrompt: fileAdapter.isNativeFileHandler(),
    });
    return result;
  };

  const handleExportCsv = async () => {
    try {
      const blob = await dashboardApi.exportInvoicesCsv(buildParams());
      const res = await triggerDownload(blob, 'bao-cao-hoa-don.csv', 'text/csv');
      toast.success(
        res?.mode === 'native' && res?.savedToDocuments
          ? `Đã lưu CSV vào ${res.savedLocation}`
          : 'Đã xuất báo cáo CSV',
      );
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  const handleExportXlsx = async () => {
    try {
      const blob = await dashboardApi.exportInvoicesXlsx(buildParams());
      const res = await triggerDownload(
        blob,
        'bao-cao-hoa-don.xlsx',
        'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      );
      toast.success(
        res?.mode === 'native' && res?.savedToDocuments
          ? `Đã lưu Excel vào ${res.savedLocation}`
          : 'Đã xuất báo cáo Excel (.xlsx)',
      );
    } catch (err) {
      toast.error(extractApiError(err));
    }
  };

  if (loading && !data) return <LoadingState />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!data) return null;

  const pagedPeriods = paginateItems(data.monthlyRevenue || [], periodPage, 6);
  const pagedCategories = paginateItems(data.feeCategoryBreakdown || [], categoryPage, 6);

  const normalizedDebtKw = debtKeyword.trim().toLowerCase();
  const filteredDebts = (data.apartmentDebts || []).filter((d) => {
    if (
      normalizedDebtKw &&
      !String(d.apartmentCode || '')
        .toLowerCase()
        .includes(normalizedDebtKw)
    ) {
      return false;
    }
    if (debtFilter === 'DEBT' && Number(d.remainingDebt) <= 0) return false;
    if (debtFilter === 'OVERDUE' && !(Number(d.overdueCount) > 0)) return false;
    return true;
  });
  const pagedDebts = paginateItems(filteredDebts, debtPage, 8);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-ocean-text">Báo cáo tài chính</h1>
          <p className="text-sm text-ocean-text/65 mt-1">
            Tổng hợp doanh thu, công nợ theo căn hộ, cơ cấu loại phí và xuất CSV / Excel
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Select value={month} onChange={(e) => setMonth(e.target.value)} className="w-36">
            <option value="">Tất cả tháng</option>
            {Array.from({ length: 12 }, (_, i) => i + 1).map((m) => (
              <option key={m} value={m}>
                Tháng {m}
              </option>
            ))}
          </Select>
          <div className="w-44">
            <Input
              type="number"
              placeholder="Năm (tất cả)"
              min={2020}
              max={2100}
              value={year}
              onChange={(e) => setYear(e.target.value)}
            />
          </div>
          <Button variant="secondary" onClick={handleExportCsv}>
            <Download className="h-4 w-4" /> Xuất CSV
          </Button>
          <Button onClick={handleExportXlsx}>
            <FileSpreadsheet className="h-4 w-4" /> Xuất Excel (.xlsx)
          </Button>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <StatCard label="Tổng số hóa đơn" value={data.totalInvoices} tone="blue" />
        <StatCard label="Tổng tiền hóa đơn" value={formatCurrency(data.totalBilled)} tone="blue" />
        <StatCard label="Tổng đã thu" value={formatCurrency(data.totalCollected)} tone="emerald" />
        <StatCard label="Tổng công nợ" value={formatCurrency(data.totalDebt)} tone="rose" />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <Card title="Bảng tổng hợp theo kỳ">
          <DataTable
            compact
            rowKey="period"
            data={pagedPeriods.items}
            columns={[
              {
                key: 'period',
                title: 'Kỳ',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (r) => <strong>{r.period}</strong>,
              },
              {
                key: 'billedAmount',
                title: 'Cần thu',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (r) => formatCurrency(r.billedAmount),
              },
              {
                key: 'collectedAmount',
                title: 'Đã thu',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (r) => formatCurrency(r.collectedAmount),
              },
              {
                key: 'debt',
                title: 'Còn lại',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap text-xs',
                render: (r) => formatCurrency(Number(r.billedAmount) - Number(r.collectedAmount)),
              },
            ]}
          />
          <Pagination
            page={pagedPeriods.page}
            totalPages={pagedPeriods.totalPages}
            totalElements={pagedPeriods.totalElements}
            onPageChange={setPeriodPage}
          />
        </Card>

        <Card title="Doanh thu theo loại phí">
          <DataTable
            compact
            rowKey="category"
            data={pagedCategories.items}
            columns={[
              {
                key: 'category',
                title: 'Nhóm phí',
                render: (f) => <strong>{FEE_CATEGORY_LABELS[f.category] || f.category}</strong>,
              },
              {
                key: 'itemCount',
                title: 'Số dòng',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
              },
              {
                key: 'billedAmount',
                title: 'Tổng phát sinh',
                className: 'whitespace-nowrap',
                tdClassName: 'whitespace-nowrap',
                render: (f) => formatCurrency(f.billedAmount),
              },
            ]}
          />
          <Pagination
            page={pagedCategories.page}
            totalPages={pagedCategories.totalPages}
            totalElements={pagedCategories.totalElements}
            onPageChange={setCategoryPage}
          />
        </Card>
      </div>

      <Card title="Công nợ theo từng căn hộ">
        <SearchFilterBar
          searchValue={debtKeyword}
          onSearchChange={(val) => {
            setDebtKeyword(val);
            setDebtPage(0);
          }}
          searchPlaceholder="Tìm theo mã căn hộ (VD: A1205)..."
        >
          <Select
            value={debtFilter}
            onChange={(e) => {
              setDebtFilter(e.target.value);
              setDebtPage(0);
            }}
            className="w-48"
          >
            <option value="ALL">Tất cả căn hộ</option>
            <option value="DEBT">Đang còn nợ</option>
            <option value="OVERDUE">Có hóa đơn quá hạn</option>
          </Select>
        </SearchFilterBar>
        <DataTable
          compact
          rowKey="apartmentId"
          data={pagedDebts.items}
          emptyTitle="Không có căn hộ phù hợp"
          columns={[
            {
              key: 'apartmentCode',
              title: 'Căn hộ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (d) => <strong>{d.apartmentCode}</strong>,
            },
            {
              key: 'totalBilled',
              title: 'Tổng phát sinh',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (d) => formatCurrency(d.totalBilled),
            },
            {
              key: 'totalPaid',
              title: 'Đã thanh toán',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (d) => formatCurrency(d.totalPaid),
            },
            {
              key: 'remainingDebt',
              title: 'Còn nợ',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (d) => (
                <span
                  className={
                    Number(d.remainingDebt) > 0
                      ? 'text-semantic-danger font-semibold'
                      : 'text-semantic-success'
                  }
                >
                  {formatCurrency(d.remainingDebt)}
                </span>
              ),
            },
            {
              key: 'overdueCount',
              title: 'Quá hạn',
              className: 'whitespace-nowrap',
              tdClassName: 'whitespace-nowrap',
              render: (d) =>
                d.overdueCount > 0 ? (
                  <Badge variant="danger">{d.overdueCount} HĐ</Badge>
                ) : (
                  <Badge variant="success">Không</Badge>
                ),
            },
          ]}
        />
        <Pagination
          page={pagedDebts.page}
          totalPages={pagedDebts.totalPages}
          totalElements={pagedDebts.totalElements}
          onPageChange={setDebtPage}
        />
      </Card>
    </div>
  );
}

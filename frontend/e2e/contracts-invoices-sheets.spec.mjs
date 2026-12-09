import { test, expect } from '@playwright/test';

const BACKEND_URL = process.env.E2E_BACKEND_URL || 'http://127.0.0.1:18080';
const GS_STUB_URL = process.env.E2E_GS_STUB_URL || 'http://127.0.0.1:19091';
const PASSWORD = process.env.E2E_SEED_PASSWORD || 'E2eSeed@2026';

const TINY_PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2Z0AAAAASUVORK5CYII=',
  'base64'
);

async function uiLogin(page, username) {
  await page.goto('/login');
  await page.locator('#login-username').fill(username);
  await page.locator('#login-password').fill(PASSWORD);
  await page.locator('form button[type="submit"]').click();
  await page.waitForURL((url) => !url.pathname.startsWith('/login'));
}

async function uiLogout(page) {
  await page.getByRole('button', { name: 'Đăng xuất' }).click();
  await page.waitForURL(/\/login/);
}

async function apiLogin(username) {
  const res = await fetch(`${BACKEND_URL}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password: PASSWORD }),
  });
  expect(res.ok).toBeTruthy();
  const body = await res.json();
  return body.data.accessToken;
}

test.describe('HomeHub Sync Suite: Contracts + Invoice Print/PDF/PNG + Google Sheets Two-Way Sync', () => {
  test.beforeEach(async () => {
    await fetch(`${GS_STUB_URL}/__sheets/reset`, { method: 'POST' });
  });

  test('Contracts SALE/RENT lifecycle, expiry alerts, Invoice Preview/Print/PDF/PNG, and Google Sheets two-way sync + conflict + RBAC', async ({
    page,
  }) => {
    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));

    const admToken = await apiLogin('admin');
    const accToken = await apiLogin('accountant');

    // Look up seeded apartment A0101 & A0102 + resident1
    const aptRes = await fetch(`${BACKEND_URL}/api/apartments?page=0&size=20`, {
      headers: { Authorization: `Bearer ${admToken}` },
    });
    const aptList = (await aptRes.json()).data.content;
    const apt101 = aptList.find((a) => a.apartmentCode === 'A0101');
    const apt102 = aptList.find((a) => a.apartmentCode === 'A0102');
    const saleApt = aptList.find((a) => a.status === 'EMPTY') || apt102;
    expect(apt101).toBeTruthy();
    expect(apt102).toBeTruthy();

    // 1. Admin creates & verifies SALE contract via UI (with PNG contract scan) + RENT contract expiring in 10 days
    await uiLogin(page, 'admin');
    await page.goto('/admin/contracts');
    await expect(page.getByRole('heading', { name: 'Quản lý hợp đồng căn hộ' })).toBeVisible();

    await page.getByRole('button', { name: /Tạo hợp đồng/i }).click();
    const saleModal = page.getByRole('dialog');
    await saleModal.getByLabel('Mã hợp đồng').fill('HDMB-E2E-001');
    await saleModal.getByLabel('Căn hộ liên quan').selectOption(String(saleApt.id));
    await saleModal.getByLabel('Họ tên người ký').fill('Nguyễn Mua Nhà E2E');
    await saleModal.getByLabel('Số điện thoại').fill('0977111222');
    await saleModal.locator('input[type="file"]').setInputFiles({
      name: 'hdmb.png',
      mimeType: 'image/png',
      buffer: TINY_PNG,
    });
    await saleModal.getByRole('button', { name: 'Lưu hợp đồng' }).click();
    await expect(page.getByText('HDMB-E2E-001')).toBeVisible();

    // Open detail & verify SALE contract -> SweetAlert2 confirm
    await page.locator('tr', { hasText: 'HDMB-E2E-001' }).getByRole('button', { name: /Chi tiết/i }).click();
    await page.getByRole('button', { name: 'Xác minh', exact: true }).click();
    await page.getByRole('button', { name: 'Xác minh ngay' }).click();
    await expect(page.getByRole('dialog').getByText('Đang hiệu lực')).toBeVisible();
    await page.keyboard.press('Escape');

    // Create RENT contract expiring within 10 days -> warning badge visible
    const tenDaysLater = new Date(Date.now() + 10 * 86400 * 1000).toISOString().slice(0, 10);
    await page.getByRole('button', { name: /Tạo hợp đồng/i }).click();
    const rentModal = page.getByRole('dialog');
    await rentModal.getByLabel('Mã hợp đồng').fill('HDT-E2E-002');
    await rentModal.getByLabel('Loại hợp đồng').selectOption('RENT');
    await rentModal.getByLabel('Căn hộ liên quan').selectOption(String(apt102.id));
    await rentModal.getByLabel('Họ tên người ký').fill('Trần Thuê E2E');
    await rentModal.getByLabel('Số điện thoại').fill('0977333444');
    await rentModal.getByLabel(/Ngày kết thúc/).fill(tenDaysLater);
    await rentModal.locator('input[type="file"]').setInputFiles({
      name: 'hdt.png',
      mimeType: 'image/png',
      buffer: TINY_PNG,
    });
    await rentModal.getByRole('button', { name: 'Lưu hợp đồng' }).click();
    await expect(page.getByText('HDT-E2E-002')).toBeVisible();

    await page.locator('tr', { hasText: 'HDT-E2E-002' }).getByRole('button', { name: /Chi tiết/i }).click();
    await page.getByRole('button', { name: 'Xác minh', exact: true }).click();
    await page.getByRole('button', { name: 'Xác minh ngay' }).click();
    await expect(page.getByRole('dialog').getByText(/Sắp hết hạn/)).toBeVisible();
    await page.keyboard.press('Escape');

    // 2. Accountant creates an invoice for resident1's A0101 (billing period next year so never collides with seed)
    const invCreateRes = await fetch(`${BACKEND_URL}/api/invoices`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        apartmentId: apt101.id,
        billingMonth: 12,
        billingYear: 2027,
        note: 'Hóa đơn E2E tiếng Việt',
      }),
    });
    expect(invCreateRes.status).toBe(201);
    const createdInv = (await invCreateRes.json()).data;

    // 3. Google Sheets two-way sync via Admin UI (/admin/integrations/google-sheets)
    await page.goto('/admin/integrations/google-sheets');
    await expect(page.getByRole('heading', { name: 'Tích hợp Google Sheets' })).toBeVisible();

    // Configure & enable integration in UI
    await page.getByRole('button', { name: /Cấu hình & Module/i }).click();
    await page.getByLabel('Bật tích hợp Google Sheets').check();
    await page.getByRole('button', { name: /Lưu cấu hình/i }).click();
    await page.getByRole('button', { name: /Kiểm tra kết nối/i }).click();
    await expect(page.getByText(/Kết nối thành công tới Spreadsheet/i).first()).toBeVisible();

    // Export CONTRACTS & INVOICES & check no sensitive data + no duplicate rows on repeated sync
    await page.getByRole('button', { name: 'Đồng bộ hai chiều' }).click();
    await page.getByLabel('Chọn module thao tác').selectOption('CONTRACTS');
    await Promise.all([
      page.waitForResponse((r) => r.url().includes('/integrations/google-sheets/sync') && r.request().method() === 'POST'),
      page.getByRole('button', { name: 'Đồng bộ module này' }).click(),
    ]);
    await expect(page.getByText(/Đã đồng bộ/i).first()).toBeVisible();

    // Sync a second time -> wait for response -> assert Sheet row count has ZERO duplicates
    await Promise.all([
      page.waitForResponse((r) => r.url().includes('/integrations/google-sheets/sync') && r.request().method() === 'POST'),
      page.getByRole('button', { name: 'Đồng bộ module này' }).click(),
    ]);

    const sheetsState1 = await (await fetch(`${GS_STUB_URL}/__sheets`)).json();
    const contractsRows = sheetsState1.Contracts || [];
    const e2eContractRowIdx = contractsRows.findIndex((r) => r.includes('HDMB-E2E-001'));
    expect(e2eContractRowIdx).toBeGreaterThan(0);
    expect(contractsRows.filter((r) => r.includes('HDMB-E2E-001')).length).toBe(1);
    expect(JSON.stringify(contractsRows)).not.toContain('private-uploads');

    // Allowed edit on Sheet (`note`) -> Preview + Import into HomeHub
    await fetch(`${GS_STUB_URL}/__sheets/cell`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sheetTitle: 'Contracts',
        rowIndex: e2eContractRowIdx,
        colName: 'note',
        value: 'E2E Updated From Sheet',
      }),
    });
    await page.getByRole('button', { name: /Xem trước Import từ Sheet/i }).click();
    await expect(page.getByText('Hợp lệ — sẵn sàng cập nhật').first()).toBeVisible();
    await page.getByRole('button', { name: /Import về HomeHub/i }).click();
    await expect(page.getByText('Đã cập nhật về HomeHub').first()).toBeVisible();

    // Prohibited edit (`status` -> TERMINATED) -> Rejected cleanly
    await fetch(`${GS_STUB_URL}/__sheets/cell`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sheetTitle: 'Contracts',
        rowIndex: e2eContractRowIdx,
        colName: 'status',
        value: 'TERMINATED',
      }),
    });
    await page.getByRole('button', { name: /Import về HomeHub/i }).click();
    await expect(page.getByText(/Từ chối cập nhật trường bị cấm/i).first()).toBeVisible();

    // Conflict simulation: restore valid status on Sheet, update locally in HomeHub + change note in Sheet
    await fetch(`${GS_STUB_URL}/__sheets/cell`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sheetTitle: 'Contracts',
        rowIndex: e2eContractRowIdx,
        colName: 'status',
        value: 'ACTIVE',
      }),
    });
    const targetContractId = Number(contractsRows[e2eContractRowIdx][0].split(':')[1]);
    // Directly bump local contract version via extend on HDT-E2E-002 or update note via repository? Extend/comment via sheet & API:
    // Actually trigger conflict by editing HDMB note directly on HomeHub? HDMB is ACTIVE; let's create a DRAFT/PENDING contract or test conflict cleanly on INVOICES!
    await page.getByLabel('Chọn module thao tác').selectOption('INVOICES');
    await Promise.all([
      page.waitForResponse((r) => r.url().includes('/integrations/google-sheets/sync') && r.request().method() === 'POST'),
      page.getByRole('button', { name: 'Đồng bộ module này' }).click(),
    ]);

    const sheetsState2 = await (await fetch(`${GS_STUB_URL}/__sheets`)).json();
    const invRowIdx = (sheetsState2.Invoices || []).findIndex((r) => r.includes(createdInv.invoiceCode));
    expect(invRowIdx).toBeGreaterThan(0);

    // Mutate Invoice note on HomeHub AND mutate Invoice note on Sheet -> Conflict detected!
    await fetch(`${BACKEND_URL}/api/invoices/${createdInv.id}`, {
      method: 'PUT',
      headers: {
        Authorization: `Bearer ${accToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ note: 'Local Accountant Note V2' }),
    });
    await fetch(`${GS_STUB_URL}/__sheets/cell`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sheetTitle: 'Invoices',
        rowIndex: invRowIdx,
        colName: 'note',
        value: 'Remote Sheet Conflicting Note',
      }),
    });
    await page.getByRole('button', { name: /Import về HomeHub/i }).click();
    await expect(page.getByText(/Xung đột dữ liệu/i).first()).toBeVisible();

    await page.getByRole('button', { name: /Xung đột dữ liệu/i }).click();
    await page.getByRole('button', { name: /Xử lý xung đột/i }).first().click();
    await page.getByRole('button', { name: 'Giữ dữ liệu HomeHub' }).click();
    await expect(page.getByText('Đã xử lý xung đột dữ liệu').first()).toBeVisible();

    await uiLogout(page);

    // 4. Resident previews A4 Invoice, downloads PDF & PNG, invokes print, and verifies RBAC blocks /admin/integrations/google-sheets
    await uiLogin(page, 'resident1');
    await page.goto('/resident/invoices');
    await page.locator('tr', { hasText: createdInv.invoiceCode }).getByRole('button', { name: 'In' }).click();
    await expect(page.getByRole('dialog').getByText('HÓA ĐƠN DỊCH VỤ CHUNG CƯ')).toBeVisible();

    // Spy window.print & test Print button
    await page.evaluate(() => {
      window.__e2ePrinted = false;
      window.print = () => {
        window.__e2ePrinted = true;
      };
    });
    await page.getByRole('button', { name: /In hóa đơn \(A4\)/i }).click();
    expect(await page.evaluate(() => window.__e2ePrinted)).toBe(true);

    // Download PDF & PNG verify response filename & status
    const [pdfDownload] = await Promise.all([
      page.waitForEvent('download'),
      page.getByRole('button', { name: /Tải PDF/i }).click(),
    ]);
    expect(pdfDownload.suggestedFilename()).toBe(`HOADON_${createdInv.invoiceCode}_A0101.pdf`);

    const [pngDownload] = await Promise.all([
      page.waitForEvent('download'),
      page.getByRole('button', { name: /Tải PNG/i }).click(),
    ]);
    expect(pngDownload.suggestedFilename()).toBe(`HOADON_${createdInv.invoiceCode}_A0101.png`);

    // Resident cannot access admin integrations page (redirected / blocked)
    await page.goto('/admin/integrations/google-sheets');
    await expect(page).not.toHaveURL(/\/admin\/integrations\/google-sheets/);

    expect(pageErrors).toEqual([]);
  });
});

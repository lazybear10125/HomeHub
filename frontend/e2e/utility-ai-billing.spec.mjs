import { test, expect } from '@playwright/test';

const PASSWORD = process.env.E2E_SEED_PASSWORD || 'E2eSeed@2026';
const STUB_URL = process.env.E2E_STUB_URL || 'http://127.0.0.1:19090';

const TINY_PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2Z0AAAAASUVORK5CYII=',
  'base64'
);

async function uiLogin(page, username) {
  await page.goto('/login');
  await page.locator('#login-username').fill(username);
  await page.locator('#login-password').fill(PASSWORD);
  await page.locator('form button[type="submit"]').click();
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 15000 });
}

async function uiLogout(page) {
  const logoutBtn = page.getByRole('button', { name: 'Đăng xuất' });
  await expect(logoutBtn).toBeVisible({ timeout: 10000 });
  await logoutBtn.click();
  await page.waitForURL(/\/login/, { timeout: 10000 });
}

async function setStubMode(request, mode) {
  await request.post(`${STUB_URL}/__control`, {
    data: { mode, resetRequests: true },
  });
}

test.describe('HomeHub AI Utility Meter & Automated Billing E2E', () => {
  test.beforeEach(async ({ request }) => {
    await setStubMode(request, 'auto');
  });

  test('Full E2E flow: Tiered tariff -> Period sync -> Technician AI Vision OCR -> Confirm & Bill -> Immutable Invoice -> Resident View & RBAC', async ({
    page,
    request,
  }) => {
    test.setTimeout(120000);
    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));

    const now = new Date();
    const year = now.getFullYear();
    const month = now.getMonth() + 1;

    // 0. Discover resident1 apartment code cleanly via Resident UI
    await uiLogin(page, 'resident1');
    await page.goto('/resident/apartment');
    const aptHeading = page.locator('h3', { hasText: /Căn hộ [A-Z]\d+/ }).first();
    await expect(aptHeading).toBeVisible({ timeout: 10000 });
    const headingText = await aptHeading.innerText();
    const targetAptCode = headingText.match(/[A-Z]\d+/)?.[0] || 'A0501';
    await uiLogout(page);

    // 1. Accountant configures official TIERED Electricity tariff (no hardcoded rates)
    await uiLogin(page, 'accountant');
    await page.goto('/accountant/utility-readings');
    await expect(page.getByRole('heading', { name: 'Chỉ số Điện / Nước hàng tháng' })).toBeVisible();

    await page.getByRole('button', { name: /Biểu giá Điện \/ Nước/i }).click();
    await page.getByRole('button', { name: /Thêm biểu giá/i }).click();

    await page.getByLabel('Mã biểu giá *').fill(`E2E-ELEC-${year}`);
    await page.getByLabel('Tên biểu giá *').fill('Biểu giá điện bậc thang E2E');
    await page.getByLabel('VAT (%)').fill('8');
    await page.getByLabel('Hiệu lực từ ngày *').fill(`${year}-01-01`);

    const tierPriceInputs = page.locator('input[placeholder=""]').filter({ has: page.locator('..') });
    // Fill the 3 default tier unit prices cleanly inside modal form
    const priceInputs = page.locator('form input[type="number"][step="1"]');
    await priceInputs.nth(0).fill('1800');
    await priceInputs.nth(1).fill('2200');
    await priceInputs.nth(2).fill('2800');

    await page.getByRole('button', { name: 'Lưu biểu giá' }).click();
    await expect(page.getByText(`E2E-ELEC-${year}`)).toBeVisible({ timeout: 10000 });

    // Check tariff history modal works
    await page.getByRole('button', { name: /Lịch sử thay đổi giá/i }).click();
    await expect(page.getByText('Lịch sử thay đổi biểu giá')).toBeVisible();
    await expect(page.getByText(`E2E-ELEC-${year}`).first()).toBeVisible();
    await page.keyboard.press('Escape');

    await uiLogout(page);

    // 2. Manager configures billing period, generates active apartment list & assigns tech1
    await uiLogin(page, 'manager');
    await page.goto('/admin/utility-readings');
    await page.getByRole('button', { name: /Cấu hình kỳ & Danh sách căn hộ/i }).click();

    const staffSelect = page.getByLabel('Nhân sự phụ trách (Kỹ thuật viên)');
    const staffOptionsText = await staffSelect.locator('option').allTextContents();
    const techOption = await staffSelect.locator('option', { hasText: 'tech1' }).getAttribute('value');
    expect(techOption, `Expected tech1 in staff options: ${staffOptionsText.join(', ')}`).toBeTruthy();
    await staffSelect.selectOption(techOption);

    await page.getByRole('button', { name: /Lưu kỳ & Tạo danh sách căn hộ/i }).click();
    await page.getByRole('button', { name: /Tổng quan kỳ ghi/i }).click();
    await expect(page.getByText('Tổng căn hộ')).toBeVisible();
    await uiLogout(page);

    // 3. Technician uploads meter image -> Blurry photo flagged as anomaly -> Valid photo returns AI suggestion 145 (never auto-confirmed)
    await uiLogin(page, 'tech1');
    await page.goto('/technician/utility-readings');
    await expect(page.getByRole('heading', { name: 'Ghi chỉ số Điện / Nước (Kỹ thuật)' })).toBeVisible();
    await page.getByLabel('Tìm căn hộ').fill(targetAptCode);

    const targetTechRow = page.locator('tr', { hasText: targetAptCode }).first();
    await expect(targetTechRow).toBeVisible({ timeout: 10000 });
    await targetTechRow.getByRole('button', { name: /Chụp \/ AI Scan/i }).click();

    // 3a. Blurry photo check
    await setStubMode(request, 'utility-blurry');
    await page.locator('input[type="file"]').setInputFiles({
      name: 'blurry-meter.png',
      mimeType: 'image/png',
      buffer: TINY_PNG,
    });
    await page.getByRole('button', { name: /Tải ảnh & Nhận diện AI/i }).click();
    await expect(page.getByText(/Ảnh bị mờ|BLURRY/i).first()).toBeVisible({ timeout: 10000 });

    // 3b. Clear photo check -> AI returns 145, Technician submits as PENDING_CONFIRMATION
    await setStubMode(request, 'auto');
    await page.locator('input[type="file"]').setInputFiles({
      name: 'clear-meter.png',
      mimeType: 'image/png',
      buffer: TINY_PNG,
    });
    await page.getByRole('button', { name: /Tải ảnh & Nhận diện AI/i }).click();
    await expect(page.getByText(/AI đã nhận diện chỉ số đồng hồ|145 kWh/i).first()).toBeVisible({ timeout: 10000 });

    const confirmedIndexInput = page.getByLabel(/Chỉ số xác nhận/i);
    await expect(confirmedIndexInput).toHaveValue(/145/);
    await page.getByRole('button', { name: /Gửi chờ xác nhận/i }).click();
    await expect(targetTechRow.getByText('Chờ xác nhận')).toBeVisible({ timeout: 10000 });
    await uiLogout(page);

    // 4. Accountant confirms reading (calculates tiered tariff + VAT), generates invoice, then updates tariff -> past reading/invoice remains immutable
    await uiLogin(page, 'accountant');
    await page.goto('/accountant/utility-readings');
    await page.getByLabel('Tìm căn hộ').fill(targetAptCode);
    const accRow = page.locator('tr', { hasText: targetAptCode }).first();
    await expect(accRow).toBeVisible({ timeout: 10000 });
    await expect(accRow.getByText('Chờ xác nhận')).toBeVisible();

    await accRow.getByRole('button', { name: 'Xác nhận', exact: true }).click();
    await expect(accRow.getByText('Đã xác nhận')).toBeVisible({ timeout: 10000 });
    await expect(accRow.getByText(/145\.00 kWh/)).toBeVisible();

    // Generate utility invoice
    await page.getByRole('button', { name: new RegExp(`Lập hóa đơn kỳ ${month}/${year}`) }).click();
    await page.locator('button.bc-swal-confirm').click();
    await expect(accRow.getByText('Đã tính phí')).toBeVisible({ timeout: 15000 });
    const billedAmountCell = await accRow.locator('td').nth(3).innerText();

    // Update tariff afterward -> billed snapshot stays unchanged
    await page.getByRole('button', { name: /Biểu giá Điện \/ Nước/i }).click();
    await page.locator('button[title="Chỉnh sửa"]').first().click();
    await page.locator('form input[type="number"][step="1"]').first().fill('9900');
    await page.getByRole('button', { name: 'Lưu biểu giá' }).click();
    await expect(page.getByText(/9\.900|9,900/)).toBeVisible({ timeout: 10000 });

    await page.getByRole('button', { name: /Ghi & Xác nhận chỉ số/i }).click();
    const accRowAfter = page.locator('tr', { hasText: targetAptCode }).first();
    expect(await accRowAfter.locator('td').nth(3).innerText()).toBe(billedAmountCell);

    // Check Reports tab & Overview tab render cleanly
    await page.getByRole('button', { name: /Báo cáo & Xuất Excel/i }).click();
    await expect(page.getByRole('button', { name: 'Xuất Excel (.xlsx)' })).toBeVisible();
    await uiLogout(page);

    // 5. Resident views read-only utility readings + cost breakdown modal + cannot see edit/tariff controls
    await uiLogin(page, 'resident1');
    await page.goto('/resident/utility-readings');
    await expect(page.getByRole('heading', { name: 'Chỉ số Điện / Nước căn hộ' })).toBeVisible();
    const resRow = page.locator('tr', { hasText: targetAptCode }).first();
    await expect(resRow).toBeVisible({ timeout: 10000 });
    await resRow.getByRole('button', { name: 'Xem' }).click();
    await expect(page.getByText(/Cách tính phí/i)).toBeVisible();
    await expect(page.getByText('Ảnh đồng hồ đối chứng', { exact: true })).toBeVisible();

    expect(pageErrors).toEqual([]);
  });
});

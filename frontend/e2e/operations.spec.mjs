import { test, expect } from '@playwright/test';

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

test.describe('HomeHub Roadmap E2E (Maintenance QR, Documents, Utility, Reports, PWA)', () => {
  test('Manager creates asset + generates QR -> Technician deep-links via QR assetId; Documents published to Resident + PWA manifest verified', async ({
    page,
  }) => {
    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));

    // 1. Manager creates asset & checks QR modal
    await uiLogin(page, 'manager');
    await page.goto('/admin/maintenance');
    await expect(page.getByText('Thiết bị tòa nhà & Bảo trì định kỳ')).toBeVisible();

    await page.getByRole('button', { name: /Thêm thiết bị/i }).click();
    await page.getByLabel('Mã thiết bị').fill('E2E-PUMP-01');
    await page.getByLabel('Tên thiết bị').fill('Máy bơm nước tăng áp E2E');
    await page.getByRole('button', { name: 'Lưu', exact: true }).click();

    await page.getByRole('button', { name: /Danh sách thiết bị/i }).click();
    await expect(page.getByText('E2E-PUMP-01')).toBeVisible();

    await page.getByRole('button', { name: 'QR E2E-PUMP-01' }).click();
    await expect(page.getByRole('img', { name: 'QR E2E-PUMP-01' })).toBeVisible();
    const qrText = await page.locator('div.font-mono').innerText();
    expect(qrText).toContain('/technician/maintenance?assetId=');
    const assetUrlPath = new URL(qrText.trim()).pathname + new URL(qrText.trim()).search;
    await page.getByRole('button', { name: 'Đóng' }).first().click().catch(async () => {
      await page.keyboard.press('Escape');
    });

    // 2. Manager publishes a building rule document
    await page.goto('/admin/documents');
    await page.getByRole('button', { name: /Tải tài liệu lên/i }).click();
    await page.getByLabel('Tiêu đề tài liệu').fill('Nội quy PCCC E2E');
    await page.getByLabel('Mô tả ngắn').fill('Quy định an toàn phòng cháy tầng hầm');
    await page.locator('input[type="file"]').setInputFiles({
      name: 'pccc-rule.png',
      mimeType: 'image/png',
      buffer: TINY_PNG,
    });
    await page.getByRole('button', { name: 'Tải lên', exact: true }).click();
    await expect(page.getByText('Nội quy PCCC E2E')).toBeVisible();

    await uiLogout(page);

    // 3. Technician opens QR URL directly -> sees focused asset card
    await uiLogin(page, 'tech1');
    await page.goto(assetUrlPath);
    await expect(page.getByText(/Thiết bị được chọn từ QR: E2E-PUMP-01/i)).toBeVisible();
    await uiLogout(page);

    // 4. Accountant checks Utility Readings & Financial Reports
    await uiLogin(page, 'accountant');
    await page.goto('/accountant/utility-readings');
    await expect(page.getByRole('heading', { name: 'Chỉ số Điện / Nước hàng tháng' })).toBeVisible();
    await page.goto('/accountant/reports');
    await expect(page.getByRole('heading', { name: 'Báo cáo tài chính' })).toBeVisible();
    await uiLogout(page);

    // 5. Resident sees published building rule, invoices filter/PDF, notifications, and PWA manifest
    await uiLogin(page, 'resident1');
    const manifestHref = await page.locator('link[rel="manifest"]').getAttribute('href');
    expect(manifestHref).toBe('/manifest.webmanifest');
    const manifestResp = await page.request.get('/manifest.webmanifest');
    expect(manifestResp.status()).toBe(200);
    const manifestJson = await manifestResp.json();
    expect(manifestJson.short_name).toBe('HomeHub');

    await page.goto('/resident/documents');
    await expect(page.getByRole('heading', { name: 'Nội quy PCCC E2E' })).toBeVisible();

    await page.goto('/resident/invoices');
    await expect(page.getByRole('heading', { name: 'Hóa đơn & Thanh toán' })).toBeVisible();

    await page.goto('/resident/notifications');
    await expect(page.getByRole('heading', { name: 'Thông báo của tôi' })).toBeVisible();

    expect(pageErrors).toEqual([]);
  });
});

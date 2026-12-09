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
  await page.waitForURL((url) => !url.pathname.startsWith('/login'), { timeout: 15000 });
}

async function uiLogout(page) {
  const openMenuBtn = page.getByRole('button', { name: 'Mở thanh điều hướng' });
  if (await openMenuBtn.isVisible().catch(() => false)) {
    await openMenuBtn.click();
    await page.waitForTimeout(200);
  }
  const logoutBtn = page.getByRole('button', { name: 'Đăng xuất' });
  await expect(logoutBtn).toBeVisible({ timeout: 10000 });
  await logoutBtn.click();
  await page.waitForURL(/\/login/, { timeout: 10000 });
}

function attachAuditListeners(page) {
  const pageErrors = [];
  const consoleErrors = [];
  const serverErrors = [];
  const apiFailures = [];

  page.on('pageerror', (err) => pageErrors.push(`${page.url()}: ${err.message}`));
  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      const txt = msg.text();
      if (!txt.includes('favicon')) consoleErrors.push(`${page.url()}: ${txt}`);
    }
  });
  page.on('response', async (res) => {
    const url = res.url();
    if (url.includes('/api/')) {
      const status = res.status();
      if (status >= 500) {
        serverErrors.push(`${res.request().method()} ${new URL(url).pathname} -> ${status}`);
      } else if (status >= 400) {
        apiFailures.push(`${res.request().method()} ${new URL(url).pathname} -> ${status}`);
      }
    }
  });

  return { pageErrors, consoleErrors, serverErrors, apiFailures };
}

test.describe('Interactive Multi-Role CRUD & Cross-Module Audit', () => {
  test('Admin: Floors/Buildings, Apartments, Residents, Users, Settings, Announcements CRUD & filters', async ({ page }) => {
    test.setTimeout(120000);
    const { pageErrors, consoleErrors, serverErrors, apiFailures } = attachAuditListeners(page);
    await uiLogin(page, 'admin');

    // 1. Admin Dashboard charts & cards
    await page.goto('/admin/dashboard');
    await expect(page.getByRole('heading', { name: 'Dashboard Ban Quản Lý' })).toBeVisible();
    await expect(page.getByText('Tổng căn hộ')).toBeVisible();

    // 2. Floors: open floor apartments modal
    await page.goto('/admin/floors');
    await expect(page.getByRole('heading', { name: 'Quản lý tòa nhà & tầng' })).toBeVisible();
    const viewAptsBtn = page.getByRole('button', { name: /Xem căn hộ/i }).first();
    if (await viewAptsBtn.isVisible().catch(() => false)) {
      await viewAptsBtn.click();
      await page.keyboard.press('Escape');
    }

    // 3. Apartments: search, filter, open detail modal
    await page.goto('/admin/apartments');
    await expect(page.getByRole('heading', { name: 'Quản lý căn hộ' })).toBeVisible();
    await page.locator('input[placeholder*="Tìm"]').first().fill('A0101');
    await page.waitForTimeout(500);
    await page.locator('input[placeholder*="Tìm"]').first().fill('');
    await page.waitForTimeout(400);
    await page.locator('button[title="Chi tiết"]').first().click();
    await page.waitForTimeout(300);
    await page.keyboard.press('Escape');

    // 4. Residents: open history, open edit modal, save edit
    await page.goto('/admin/residents');
    await expect(page.getByRole('heading', { name: 'Quản lý cư dân' })).toBeVisible();
    await page.locator('button[title="Lịch sử cư trú"]').first().click();
    await page.waitForTimeout(300);
    await page.keyboard.press('Escape');
    await page.locator('button[title="Sửa"]').first().click();
    await page.waitForTimeout(200);
    await page.getByRole('button', { name: 'Hủy' }).click();

    // 5. Users: search, filter, create new RESIDENT user WITHOUT phone (regression for Bug #1) + edit user + send-reset
    await page.goto('/admin/users');
    await expect(page.getByRole('heading', { name: 'Tài khoản & Phân quyền' })).toBeVisible();
    const uname = `audituser_${Date.now().toString().slice(-5)}`;
    await page.getByRole('button', { name: /Thêm tài khoản/i }).click();
    await page.getByLabel('Tên đăng nhập').fill(uname);
    await page.getByLabel('Mật khẩu').fill('AuditPass@2026');
    await page.getByLabel('Họ và tên').fill('Audit Test User');
    await page.getByLabel('Email').fill(`${uname}@homehub.local`);
    await page.locator('form').getByRole('button', { name: 'Tạo tài khoản' }).click();
    const userRow = page.getByRole('row', { name: new RegExp(uname) });
    await expect(userRow).toBeVisible({ timeout: 10000 });

    // Edit newly created user & send reset link
    await userRow.locator('button[title="Sửa thông tin"]').click();
    await page.locator('form').getByRole('button', { name: 'Lưu thay đổi' }).click();
    await page.waitForTimeout(300);
    await userRow.locator('button[title="Đặt lại mật khẩu"]').click();
    await expect(page.getByText(/Liên kết đặt lại mật khẩu/i)).toBeVisible();
    await page.keyboard.press('Escape');

    // 6. Announcements: publish general announcement
    await page.goto('/admin/announcements');
    await page.getByRole('button', { name: /Phát hành thông báo/i }).click();
    await page.getByLabel('Tiêu đề').fill('Thông báo kiểm thử E2E');
    await page.getByLabel('Nội dung thông báo').fill('Nội dung thông báo kiểm thử toàn hệ thống.');
    await page.locator('form').getByRole('button', { name: 'Phát hành' }).click();
    await expect(page.getByText('Thông báo kiểm thử E2E')).toBeVisible({ timeout: 10000 });

    // 7. Settings & Activity logs search
    await page.goto('/admin/settings');
    await expect(page.getByRole('heading', { name: 'Cấu hình hệ thống & Nhật ký' })).toBeVisible();
    await page.locator('input[placeholder*="Tìm"]').first().fill('CREATE_USER');
    await page.waitForTimeout(500);

    // 8. Residency requests filter
    await page.goto('/admin/residency-requests');
    await expect(page.getByRole('heading', { name: /Xác minh hồ sơ cư trú/i })).toBeVisible();

    await uiLogout(page);
    expect(serverErrors).toEqual([]);
    expect(apiFailures).toEqual([]);
    expect(pageErrors).toEqual([]);
    expect(consoleErrors).toEqual([]);
  });

  test('Accountant + Resident + Manager + Tech: Finance, Utility, Vehicles, Complaints, Reports', async ({ page }) => {
    test.setTimeout(120000);
    const { pageErrors, consoleErrors, serverErrors, apiFailures } = attachAuditListeners(page);

    // 1. Accountant checks dashboard, fees, utility readings, invoices, payments, reports
    await uiLogin(page, 'accountant');
    await page.goto('/accountant/dashboard');
    await expect(page.getByRole('heading', { name: 'Dashboard Kế Toán' })).toBeVisible();

    await page.goto('/accountant/fees');
    await expect(page.getByRole('heading', { name: 'Danh mục phí & Đơn giá' })).toBeVisible();

    await page.goto('/accountant/utility-readings');
    await expect(page.getByRole('heading', { name: 'Chỉ số Điện / Nước hàng tháng' })).toBeVisible();
    await page.waitForTimeout(400);

    await page.goto('/accountant/invoices');
    await expect(page.getByRole('heading', { name: 'Quản lý hóa đơn' })).toBeVisible();
    const detailBtn = page.getByRole('button', { name: 'Chi tiết' }).first();
    if (await detailBtn.isVisible().catch(() => false)) {
      await detailBtn.click();
      await expect(page.getByText('Chi tiết các khoản phí')).toBeVisible();
      // Trigger PDF download endpoint check via browser download
      const downloadPromise = page.waitForEvent('download');
      await page.getByRole('button', { name: 'Tải PDF' }).click();
      const dl = await downloadPromise;
      expect(dl.suggestedFilename()).toContain('.pdf');
      await page.keyboard.press('Escape');
    }

    await page.goto('/accountant/payments');
    await expect(page.getByRole('heading', { name: /Thanh toán|Quản lý thanh toán/i })).toBeVisible();

    await page.goto('/accountant/reports');
    await expect(page.getByRole('heading', { name: 'Báo cáo tài chính' })).toBeVisible();
    const xlsxPromise = page.waitForEvent('download');
    await page.getByRole('button', { name: /Excel|XLSX/i }).click();
    const xlsxDl = await xlsxPromise;
    expect(xlsxDl.suggestedFilename()).toContain('.xlsx');

    await uiLogout(page);

    // 2. Resident views apartment, vehicles, contracts, documents, submits complaint
    await uiLogin(page, 'resident1');
    await page.goto('/resident/dashboard');
    await expect(page.getByRole('heading', { name: 'Trang chủ Cư Dân' })).toBeVisible();

    await page.goto('/resident/apartment');
    await expect(page.getByRole('heading', { name: /Căn hộ của tôi/i })).toBeVisible();

    await page.goto('/resident/vehicles');
    await page.getByRole('button', { name: /Đăng ký phương tiện/i }).click();
    await page.getByLabel('Biển số xe').fill(`29B1-${Math.floor(10000 + Math.random() * 89999)}`);
    await page.getByRole('button', { name: 'Lưu', exact: true }).click();
    await page.waitForTimeout(500);

    await page.goto('/resident/contracts');
    await expect(page.getByRole('heading', { name: /Hợp đồng/i })).toBeVisible();

    await page.goto('/resident/complaints/create');
    await page.getByLabel('Tiêu đề').fill('Kiểm thử phản ánh toàn hệ thống');
    await page.getByLabel('Mô tả chi tiết').fill('Đèn hành lang nhấp nháy tại tầng 1 cần kiểm tra.');
    await page.getByRole('button', { name: /Gửi phản ánh/i }).click();
    await page.waitForURL(/\/resident\/complaints\/\d+/, { timeout: 10000 });
    await expect(page.getByText('Kiểm thử phản ánh toàn hệ thống')).toBeVisible();

    await uiLogout(page);

    // 3. Manager confirms & assigns complaint -> Technician accepts
    await uiLogin(page, 'manager');
    await page.goto('/admin/complaints');
    await expect(page.getByText('Kiểm thử phản ánh toàn hệ thống')).toBeVisible();
    await page.getByRole('row', { name: /Kiểm thử phản ánh toàn hệ thống/i }).getByRole('link').first().click();
    await page.waitForURL(/\/admin\/complaints\/\d+/);
    await page.getByRole('button', { name: /Xác nhận/i }).first().click();
    await page.waitForTimeout(400);
    await page.getByRole('button', { name: /Phân công/i }).first().click();
    await page.locator('form').getByRole('button', { name: /Phân công|Lưu/i }).click();
    await page.waitForTimeout(400);
    await uiLogout(page);

    await uiLogin(page, 'tech1');
    await page.goto('/technician/tasks');
    await expect(page.getByText('Kiểm thử phản ánh toàn hệ thống')).toBeVisible();
    await uiLogout(page);

    expect(serverErrors).toEqual([]);
    expect(apiFailures).toEqual([]);
    expect(pageErrors).toEqual([]);
    expect(consoleErrors).toEqual([]);
  });

  test('Mobile 375px layout audit & RBAC URL guard check across roles', async ({ page }) => {
    test.setTimeout(90000);
    const { pageErrors, consoleErrors, serverErrors } = attachAuditListeners(page);
    await page.setViewportSize({ width: 375, height: 812 });

    await uiLogin(page, 'resident1');
    for (const forbidden of ['/admin/users', '/accountant/invoices', '/technician/tasks']) {
      await page.goto(forbidden);
      await page.waitForTimeout(250);
      expect(page.url()).not.toContain(forbidden);
    }

    for (const r of ['/resident/dashboard', '/resident/invoices', '/resident/complaints', '/resident/complaints/ai-assistant']) {
      await page.goto(r, { waitUntil: 'networkidle' });
      const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
      expect(overflow, `Horizontal overflow on ${r}`).toBeLessThanOrEqual(2);
    }

    await uiLogout(page);
    expect(serverErrors).toEqual([]);
    expect(pageErrors).toEqual([]);
    expect(consoleErrors).toEqual([]);
  });
});

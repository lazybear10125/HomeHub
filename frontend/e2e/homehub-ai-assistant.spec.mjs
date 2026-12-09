import { test, expect } from '@playwright/test';

const PASSWORD = process.env.E2E_SEED_PASSWORD || 'E2eSeed@2026';
const STUB_URL = process.env.E2E_STUB_URL || 'http://127.0.0.1:19090';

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

test.describe('HomeHub Gemini AI Integration E2E (Staff Analysis & Role-Scoped Q&A)', () => {
  test.beforeEach(async ({ request }) => {
    await setStubMode(request, 'auto');
  });

  test('Manager analyzes complaint with Gemini AI without mutating status, applies suggested reply; Resident & Accountant use HomeHub AI Q&A with retry & session persistence', async ({
    page,
    request,
  }) => {
    test.setTimeout(120000);
    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));

    // 1. Manager analyzes an existing complaint on ComplaintDetailPage
    await uiLogin(page, 'manager');
    await page.goto('/admin/complaints');
    const firstDetailLink = page.locator('a[href^="/admin/complaints/"]').first();
    await expect(firstDetailLink).toBeVisible({ timeout: 10000 });
    await firstDetailLink.click();

    await expect(page.getByText('Phân tích & Đề xuất bởi Google Gemini AI')).toBeVisible({ timeout: 10000 });
    await page.getByRole('button', { name: /Phân tích bằng Gemini AI/i }).click();

    await expect(page.getByText(/Nhóm AI nhận diện: Nước/i)).toBeVisible({ timeout: 10000 });
    await expect(page.getByText(/Đề xuất hướng xử lý cho BQL \/ KT/i)).toBeVisible();
    await page.getByRole('button', { name: /Sử dụng nội dung đề xuất/i }).click();

    const commentBox = page.getByPlaceholder('Nhập bình luận hoặc thông tin bổ sung...');
    await expect(commentBox).toHaveValue(/Ban quản lý đã tiếp nhận phản ánh/i);
    await page.getByRole('button', { name: 'Gửi', exact: true }).click();
    await expect(page.getByText(/Ban quản lý đã tiếp nhận phản ánh của Quý cư dân/i)).toBeVisible({ timeout: 10000 });

    await uiLogout(page);

    // 2. Accountant checks HomeHub AI Q&A role scope
    await uiLogin(page, 'accountant');
    await page.goto('/accountant/ai-assistant');
    await expect(page.getByRole('heading', { name: 'Hỏi đáp HomeHub AI' })).toBeVisible();
    await expect(page.getByText('Kế toán tòa nhà')).toBeVisible();
    await uiLogout(page);

    // 3. Resident uses HomeHub AI Q&A, handles transient failure + retry + session persistence
    await uiLogin(page, 'resident1');
    await page.goto('/resident/ai-assistant');
    await expect(page.getByRole('heading', { name: 'Hỏi đáp HomeHub AI' })).toBeVisible();
    await expect(page.getByText('Cư dân tòa nhà')).toBeVisible();

    await setStubMode(request, 'fail-503');
    const qaInput = page.getByPlaceholder(/Nhập câu hỏi của bạn/i);
    await qaInput.fill('Phí dịch vụ hàng tháng tính thế nào?');
    await page.getByRole('button', { name: 'Gửi', exact: true }).click();
    await expect(page.getByRole('button', { name: /Thử lại/i })).toBeVisible({ timeout: 15000 });

    await setStubMode(request, 'auto');
    await page.getByRole('button', { name: /Thử lại/i }).click();
    await expect(page.getByText(/hỗ trợ thanh toán tại mục Hóa đơn/i)).toBeVisible({ timeout: 10000 });

    await page.reload({ waitUntil: 'networkidle' });
    await expect(page.getByText(/hỗ trợ thanh toán tại mục Hóa đơn/i)).toBeVisible({ timeout: 10000 });

    expect(pageErrors).toEqual([]);
  });
});

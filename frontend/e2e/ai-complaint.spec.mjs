import { test, expect } from '@playwright/test';

const BACKEND_URL = process.env.E2E_BACKEND_URL || 'http://127.0.0.1:18080';
const STUB_URL = process.env.E2E_STUB_URL || 'http://127.0.0.1:19090';
const PASSWORD = process.env.E2E_SEED_PASSWORD || 'E2eSeed@2026';

// Minimal valid 1x1 PNG buffer for FileUpload E2E test
const TINY_PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2Z0AAAAASUVORK5CYII=',
  'base64'
);

async function setStubMode(mode, resetRequests = false) {
  await fetch(`${STUB_URL}/__control`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ mode, resetRequests }),
  });
}

async function getStubRequests() {
  const res = await fetch(`${STUB_URL}/__requests`);
  return res.json();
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

test.describe('HomeHub AI Complaint E2E (Bước 7 & Bước 8)', () => {
  test.beforeEach(async () => {
    await setStubMode('auto', true);
  });

  test('Full resident flow: follow-up -> draft -> edit -> attach image -> confirm -> DB/Manager Notification/ActivityLog/History', async ({
    page,
  }) => {
    const consoleErrors = [];
    page.on('pageerror', (err) => consoleErrors.push(err.message));

    await uiLogin(page, 'resident1');

    // Navigate from Resident Dashboard entry button
    await expect(page.getByRole('button', { name: /Chat với HomeHub AI/i })).toBeVisible();
    await page.getByRole('button', { name: /Chat với HomeHub AI/i }).click();
    await expect(page).toHaveURL(/\/resident\/complaints\/ai-assistant/);

    // 1. Send vague first message -> AI asks follow-up
    const chatInput = page.getByLabel('Nội dung mô tả sự cố');
    await chatInput.fill('Nhà tôi bị rò nước');
    await page.getByLabel('Gửi tin nhắn').click();

    await expect(page.getByText(/vị trí nào/i)).toBeVisible();
    await expect(page.getByText(/Cần bổ sung:.*Vị trí cụ thể/i)).toBeVisible();

    // 2. Provide location -> AI produces structured Draft Card
    await chatInput.fill('Ở dưới bồn rửa nhà bếp, nước chảy liên tục');
    await page.getByLabel('Gửi tin nhắn').click();

    await expect(page.getByText('Đề xuất bởi AI')).toBeVisible();
    await expect(page.getByRole('button', { name: /Chỉnh sửa/i })).toBeVisible();

    // 3. Edit apartment, title, description, location, priority
    await page.getByRole('button', { name: /Chỉnh sửa/i }).click();
    await page.getByLabel('Căn hộ').selectOption({ label: 'A0101' });
    await page.getByLabel('Tiêu đề phản ánh').fill('E2E Rò rỉ ống xả bồn rửa bếp');
    await page.getByLabel('Vị trí xảy ra sự cố').fill('Dưới tủ bếp căn hộ');
    await page.getByLabel('Mô tả chi tiết').fill('Nước rò rỉ mạnh dưới bồn rửa nhà bếp, đã khóa van tạm.');
    await page.getByLabel('Mức độ ưu tiên').selectOption('URGENT');

    // 4. Attach a real PNG image via /api/files/upload
    const fileInput = page.locator('input[type="file"][accept*="image"]');
    await fileInput.setInputFiles({
      name: 'leak-e2e.png',
      mimeType: 'image/png',
      buffer: TINY_PNG,
    });
    await expect(page.locator('img[alt="leak-e2e.png"]')).toBeVisible();

    // 5. Confirm submission -> redirects to Complaint Detail
    await page.getByRole('button', { name: /Xác nhận gửi phản ánh/i }).click();
    await page.waitForURL(/\/resident\/complaints\/\d+$/);

    const createdId = Number(page.url().split('/').pop());
    expect(createdId).toBeGreaterThan(0);

    await expect(page.getByText('E2E Rò rỉ ống xả bồn rửa bếp')).toBeVisible();
    await expect(page.getByText('Dưới tủ bếp căn hộ')).toBeVisible();
    await expect(page.getByText(/Cư dân gửi phản ánh mới qua trợ lý HomeHub AI/i)).toBeVisible();

    // 6. Verify DB fields, Manager Notification & Admin ActivityLog via real Backend APIs
    const residentToken = await apiLogin('resident1');
    const detailRes = await fetch(`${BACKEND_URL}/api/complaints/${createdId}`, {
      headers: { Authorization: `Bearer ${residentToken}` },
    });
    const detailJson = await detailRes.json();
    expect(detailJson.data.status).toBe('PENDING');
    expect(detailJson.data.priority).toBe('URGENT');
    expect(detailJson.data.aiSummary).toContain('bồn rửa nhà bếp');
    expect(detailJson.data.aiSuggestedPriority).toBe('HIGH');
    expect(detailJson.data.aiSuggestedCategoryCode).toBe('UTILITIES');
    expect(detailJson.data.attachments.length).toBe(1);
    expect(detailJson.data.statusHistory.length).toBe(1);

    const managerToken = await apiLogin('manager');
    const notifRes = await fetch(`${BACKEND_URL}/api/notifications?page=0&size=20`, {
      headers: { Authorization: `Bearer ${managerToken}` },
    });
    const notifJson = await notifRes.json();
    expect(
      notifJson.data.content.some(
        (n) => n.referenceType === 'COMPLAINT' && n.referenceId === createdId
      )
    ).toBeTruthy();

    const adminToken = await apiLogin('admin');
    const logRes = await fetch(`${BACKEND_URL}/api/activity-logs?entityType=COMPLAINT&page=0&size=20`, {
      headers: { Authorization: `Bearer ${adminToken}` },
    });
    const logJson = await logRes.json();
    expect(
      logJson.data.content.some(
        (l) => l.action === 'CREATE_COMPLAINT_AI' && l.entityId === createdId
      )
    ).toBeTruthy();

    // 7. Verify Gemini stub never received PII / API key in URL
    const stubReqs = await getStubRequests();
    expect(stubReqs.length).toBeGreaterThanOrEqual(2);
    for (const r of stubReqs) {
      expect(r.hasApiKeyHeader).toBeTruthy();
      expect(r.url).not.toContain('e2e-stub-secret-key');
      expect(r.body).not.toContain('resident1@buildingcare.vn');
      expect(r.body).not.toContain(PASSWORD);
    }

    expect(consoleErrors).toEqual([]);
  });

  test('Special scenarios: reload/tab recovery, AI 503 fallback, duplicate/timeout retry, reset, logout isolation & XSS safety', async ({
    page,
  }) => {
    await uiLogin(page, 'resident1');
    await page.goto('/resident/complaints/ai-assistant');

    // Start conversation & complete draft
    const chatInput = page.getByLabel('Nội dung mô tả sự cố');
    await chatInput.fill('Nước rò rỉ dưới bồn rửa nhà bếp');
    await page.getByLabel('Gửi tin nhắn').click();
    await expect(page.getByText(/đã tổng hợp đầy đủ thông tin/i)).toBeVisible();
    await expect(page.getByRole('button', { name: /Chỉnh sửa/i })).toBeVisible();

    // 1. Reload page -> sessionStorage restores conversation & draft
    await page.reload();
    await expect(page.getByText('Nước rò rỉ dưới bồn rửa nhà bếp')).toBeVisible();
    await expect(page.getByRole('button', { name: /Chỉnh sửa/i })).toBeVisible();

    // 2. Navigate away and back in same tab -> restores conversation
    await page.goto('/resident/complaints');
    await page.getByRole('button', { name: /Gửi phản ánh bằng AI/i }).click();
    await expect(page).toHaveURL(/\/resident\/complaints\/ai-assistant/);
    await expect(page.getByText('Nước rò rỉ dưới bồn rửa nhà bếp')).toBeVisible();

    // 3. Verify sessionStorage does NOT store JWT or API keys
    const storageDump = await page.evaluate(() => ({
      session: JSON.stringify(window.sessionStorage),
      local: JSON.stringify(window.localStorage),
    }));
    expect(storageDump.session).not.toContain('e2e-stub-secret-key');
    expect(storageDump.session).not.toContain('eyJ');
    expect(storageDump.local).not.toContain('e2e-stub-secret-key');
    expect(storageDump.local).not.toContain('eyJ');

    // 4. Fallback to fallbackModel when primary model returns 503
    await setStubMode('fallback-primary-503');
    await chatInput.fill('Nước chảy thêm ở nhà bếp');
    await page.getByLabel('Gửi tin nhắn').click();
    await expect(page.getByText('Nước chảy thêm ở nhà bếp')).toBeVisible();
    await expect(page.getByText(/đã tổng hợp đầy đủ thông tin/i)).toHaveCount(2);
    await expect(page.getByLabel('HomeHub AI đang nhập phản hồi')).toHaveCount(0);

    // 5. Both models return 503 -> error banner + Retry + Fallback to traditional form preserving text
    await setStubMode('fail-503');
    await chatInput.fill('Tin nhắn lúc AI lỗi');
    await page.getByLabel('Gửi tin nhắn').click();
    await expect(page.getByRole('alert').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Thử lại' })).toBeVisible();

    // Switch to traditional form -> description preserved!
    await page.getByRole('button', { name: 'Chuyển sang form' }).click();
    await expect(page).toHaveURL(/\/resident\/complaints\/create/);
    await expect(page.locator('textarea')).toHaveValue(/rò rỉ|bồn rửa/i);

    // Go back to AI assistant -> draft still in sessionStorage
    await page.goto('/resident/complaints/ai-assistant');
    await expect(page.getByText('Đề xuất bởi AI')).toBeVisible();

    // Select an apartment since resident1 owns multiple apartments
    await page.getByRole('button', { name: /Chỉnh sửa/i }).click();
    await page.getByLabel('Căn hộ').selectOption({ label: 'A0101' });

    // 6. Client timeout after server created complaint -> retry with same clientRequestId must NOT create duplicate
    const managerToken = await apiLogin('manager');
    const beforeList = await (
      await fetch(`${BACKEND_URL}/api/complaints?page=0&size=50`, {
        headers: { Authorization: `Bearer ${managerToken}` },
      })
    ).json();
    const countBefore = beforeList.data.totalElements;

    let firstConfirmIntercepted = false;
    await page.route('**/api/ai/complaints/confirm', async (route) => {
      if (!firstConfirmIntercepted) {
        firstConfirmIntercepted = true;
        // Let the real server process and commit, then abort client response to simulate client timeout
        await route.fetch();
        await route.abort('timedout');
        return;
      }
      await route.continue();
    });

    const confirmBtn = page.getByRole('button', { name: /Xác nhận gửi phản ánh/i });
    await confirmBtn.click();
    // First attempt failed on client due to simulated timeout -> still on page and button re-enabled
    await expect(page).toHaveURL(/\/resident\/complaints\/ai-assistant/);
    await expect(confirmBtn).toBeEnabled();

    // Second click reuses exact same clientRequestId -> returns existing complaint, zero duplicate!
    await confirmBtn.click();
    await page.waitForURL(/\/resident\/complaints\/\d+$/);

    const afterList = await (
      await fetch(`${BACKEND_URL}/api/complaints?page=0&size=50`, {
        headers: { Authorization: `Bearer ${managerToken}` },
      })
    ).json();
    expect(afterList.data.totalElements).toBe(countBefore + 1);

    // 7. XSS injection from model output is sanitized & never executes
    await setStubMode('xss-injection');
    await page.goto('/resident/complaints/ai-assistant');
    await page.getByLabel('Nội dung mô tả sự cố').fill('Kiểm tra bảo mật XSS');
    await page.getByLabel('Gửi tin nhắn').click();
    await expect(page.getByText(/Tôi đã ghi nhận/i)).toBeVisible();
    const xssFlag = await page.evaluate(() => Boolean(window.__xssExecuted));
    expect(xssFlag).toBe(false);

    // 8. Reset conversation with confirmation dialog
    await page.getByRole('button', { name: /Cuộc trò chuyện mới/i }).click();
    await expect(page.getByText('Bắt đầu cuộc trò chuyện mới?')).toBeVisible();
    await page.getByRole('button', { name: 'Xóa & bắt đầu mới' }).click();
    await expect(page.getByText(/Xin chào! Tôi là HomeHub AI/i)).toBeVisible();

    // 9. Logout clears active draft & resident2 does NOT see resident1's session
    await setStubMode('auto');
    await page.getByLabel('Nội dung mô tả sự cố').fill('Bồn rửa bếp nhà resident1');
    await page.getByLabel('Gửi tin nhắn').click();
    await expect(page.getByRole('button', { name: /Chỉnh sửa/i })).toBeVisible();

    await uiLogout(page);
    await uiLogin(page, 'resident2');
    await page.goto('/resident/complaints/ai-assistant');
    await expect(page.getByText(/Xin chào! Tôi là HomeHub AI/i)).toBeVisible();
    await expect(page.getByText('Bồn rửa bếp nhà resident1')).toHaveCount(0);
  });

  test('Security & RBAC in browser: unauthenticated redirect, non-resident blocked, cross-apartment rejected', async ({
    page,
  }) => {
    // Unauthenticated user redirected to /login
    await page.goto('/resident/complaints/ai-assistant');
    await expect(page).toHaveURL(/\/login/);

    // Non-resident roles blocked by route guard AND backend 403
    for (const roleUser of ['admin', 'manager', 'accountant', 'tech1']) {
      await uiLogin(page, roleUser);
      await page.goto('/resident/complaints/ai-assistant');
      await expect(page).not.toHaveURL(/\/resident\/complaints\/ai-assistant/);

      const token = await apiLogin(roleUser);
      const statusResp = await fetch(`${BACKEND_URL}/api/ai/complaints/status`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      expect(statusResp.status).toBe(403);
      await uiLogout(page);
    }

    // Resident1 cannot spoof apartmentId to Resident2's apartment (apt id 2)
    const res1Token = await apiLogin('resident1');
    const res2Token = await apiLogin('resident2');
    const res2Apts = await (
      await fetch(`${BACKEND_URL}/api/apartments/my`, {
        headers: { Authorization: `Bearer ${res2Token}` },
      })
    ).json();
    const res2AptId = res2Apts.data[0].id;

    const cats = await (
      await fetch(`${BACKEND_URL}/api/complaint-categories`, {
        headers: { Authorization: `Bearer ${res1Token}` },
      })
    ).json();
    const catId = cats.data[0].id;

    const spoofConfirm = await fetch(`${BACKEND_URL}/api/ai/complaints/confirm`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${res1Token}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        clientRequestId: 'e2e-spoof-apt',
        apartmentId: res2AptId,
        categoryId: catId,
        title: 'Giả mạo căn hộ',
        description: 'Thử gửi vào căn hộ người khác',
      }),
    });
    expect(spoofConfirm.status).toBe(403);
  });

  test('Responsive viewports (375px to 1920px): zero horizontal overflow and all primary controls visible', async ({
    page,
  }) => {
    const viewports = [
      { width: 375, height: 812 },
      { width: 390, height: 844 },
      { width: 430, height: 932 },
      { width: 768, height: 1024 },
      { width: 1024, height: 768 },
      { width: 1280, height: 800 },
      { width: 1440, height: 900 },
      { width: 1920, height: 1080 },
    ];

    const pageErrors = [];
    page.on('pageerror', (err) => pageErrors.push(err.message));

    await uiLogin(page, 'resident1');
    await page.goto('/resident/complaints/ai-assistant');
    await page.getByLabel('Nội dung mô tả sự cố').fill('Nước dưới bồn rửa nhà bếp bị rò rỉ');
    await page.getByLabel('Gửi tin nhắn').click();
    await expect(page.getByRole('button', { name: /Chỉnh sửa/i })).toBeVisible();

    for (const vp of viewports) {
      await page.setViewportSize(vp);
      await page.waitForTimeout(100);

      const layoutMetrics = await page.evaluate(() => ({
        scrollWidth: document.documentElement.scrollWidth,
        innerWidth: window.innerWidth,
      }));
      expect(
        layoutMetrics.scrollWidth,
        `Horizontal overflow detected at ${vp.width}x${vp.height}`
      ).toBeLessThanOrEqual(layoutMetrics.innerWidth);

      await expect(page.getByLabel('Nội dung mô tả sự cố')).toBeVisible();
      await expect(page.getByLabel('Gửi tin nhắn')).toBeVisible();
      await expect(page.getByRole('button', { name: /Xác nhận gửi phản ánh/i })).toBeVisible();

      const confirmBox = await page
        .getByRole('button', { name: /Xác nhận gửi phản ánh/i })
        .boundingBox();
      expect(confirmBox).not.toBeNull();
      expect(confirmBox.x + confirmBox.width).toBeLessThanOrEqual(vp.width + 1);
    }

    expect(pageErrors).toEqual([]);
  });
});

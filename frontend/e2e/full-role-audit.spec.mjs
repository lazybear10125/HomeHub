import { test, expect } from '@playwright/test';

const PASSWORD = process.env.E2E_SEED_PASSWORD || 'E2eSeed@2026';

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

function attachCollectors(page) {
  const pageErrors = [];
  const consoleErrors = [];
  const apiFailures = [];

  page.on('pageerror', (err) => {
    pageErrors.push(`${page.url()}: ${err.message}`);
  });
  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      const text = msg.text();
      if (!text.includes('favicon')) {
        consoleErrors.push(`${page.url()}: ${text}`);
      }
    }
  });
  page.on('response', (res) => {
    const url = res.url();
    if (url.includes('/api/') && res.status() >= 400) {
      apiFailures.push(`${res.request().method()} ${new URL(url).pathname}${new URL(url).search} -> ${res.status()}`);
    }
  });

  return { pageErrors, consoleErrors, apiFailures };
}

const ROLE_ROUTES = {
  admin: [
    '/admin/dashboard',
    '/admin/floors',
    '/admin/apartments',
    '/admin/residents',
    '/admin/residency-requests',
    '/admin/vehicles',
    '/admin/complaints',
    '/admin/technicians',
    '/admin/maintenance',
    '/admin/fees',
    '/admin/utility-readings',
    '/admin/invoices',
    '/admin/contracts',
    '/admin/payments',
    '/admin/integrations/google-sheets',
    '/admin/announcements',
    '/admin/documents',
    '/admin/notifications',
    '/admin/reports',
    '/admin/ai-assistant',
    '/admin/profile',
    '/admin/users',
    '/admin/settings',
    '/accountant/dashboard',
    '/accountant/fees',
    '/accountant/utility-readings',
    '/accountant/invoices',
    '/accountant/payments',
    '/accountant/reports',
    '/accountant/integrations/google-sheets',
    '/accountant/ai-assistant',
    '/accountant/notifications',
    '/accountant/profile',
  ],
  manager: [
    '/admin/dashboard',
    '/admin/floors',
    '/admin/apartments',
    '/admin/residents',
    '/admin/residency-requests',
    '/admin/vehicles',
    '/admin/complaints',
    '/admin/technicians',
    '/admin/maintenance',
    '/admin/fees',
    '/admin/utility-readings',
    '/admin/invoices',
    '/admin/contracts',
    '/admin/payments',
    '/admin/integrations/google-sheets',
    '/admin/announcements',
    '/admin/documents',
    '/admin/notifications',
    '/admin/reports',
    '/admin/ai-assistant',
    '/admin/profile',
  ],
  accountant: [
    '/accountant/dashboard',
    '/accountant/fees',
    '/accountant/utility-readings',
    '/accountant/invoices',
    '/accountant/payments',
    '/accountant/reports',
    '/accountant/integrations/google-sheets',
    '/accountant/ai-assistant',
    '/accountant/notifications',
    '/accountant/profile',
  ],
  tech1: [
    '/technician/dashboard',
    '/technician/tasks',
    '/technician/maintenance',
    '/technician/utility-readings',
    '/technician/integrations/google-sheets',
    '/technician/ai-assistant',
    '/technician/notifications',
    '/technician/profile',
  ],
  resident1: [
    '/resident/dashboard',
    '/resident/apartment',
    '/resident/contracts',
    '/resident/vehicles',
    '/resident/invoices',
    '/resident/utility-readings',
    '/resident/complaints',
    '/resident/complaints/create',
    '/resident/complaints/ai-assistant',
    '/resident/documents',
    '/resident/ai-assistant',
    '/resident/notifications',
    '/resident/profile',
  ],
};

test.describe('Full System Role & Route Audit', () => {
  for (const [username, routes] of Object.entries(ROLE_ROUTES)) {
    test(`Role ${username} loads all allowed routes without 4xx/5xx or runtime errors`, async ({ page }) => {
      test.setTimeout(120000);
      await page.setViewportSize({ width: 1280, height: 800 });
      const { pageErrors, consoleErrors, apiFailures } = attachCollectors(page);

      await uiLogin(page, username);

      for (const route of routes) {
        await page.goto(route, { waitUntil: 'networkidle' });
        await page.waitForTimeout(250);
        const bodyText = await page.locator('#root').innerText();
        expect(bodyText.trim().length, `Blank page on ${username} -> ${route}`).toBeGreaterThan(20);
        expect(page.url(), `Unexpected redirect from ${route}`).not.toMatch(/\/login/);
      }

      await uiLogout(page);

      expect(pageErrors, `pageErrors for ${username}`).toEqual([]);
      expect(consoleErrors, `consoleErrors for ${username}`).toEqual([]);
      expect(apiFailures, `apiFailures for ${username}`).toEqual([]);
    });
  }
});

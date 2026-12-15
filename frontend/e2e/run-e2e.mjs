import http from 'node:http';
import crypto from 'node:crypto';
import { spawn, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const frontendDir = path.resolve(__dirname, '..');
const backendDir = path.resolve(frontendDir, '..', 'backend');

const STUB_PORT = 19090;
const GS_STUB_PORT = 19091;
const BACKEND_PORT = 18080;
const FRONTEND_PORT = 15173;
const SEED_PASSWORD = 'E2eSeed@2026';

const { privateKey: TEST_RSA_PRIVATE_KEY } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  publicKeyEncoding: { type: 'spki', format: 'pem' },
});
const TEST_SERVICE_ACCOUNT_JSON = JSON.stringify({
  type: 'service_account',
  client_email: 'e2e-mock@homehub-test.iam.gserviceaccount.com',
  private_key: TEST_RSA_PRIVATE_KEY,
  token_uri: `http://127.0.0.1:${GS_STUB_PORT}/oauth2/token`,
});

let sheetsStore = {};

function parseSheetTitleFromRange(encodedRange) {
  const decoded = decodeURIComponent(encodedRange || '');
  const match = decoded.match(/^'?(.*?)'?!/);
  return (match ? match[1] : decoded).replace(/''/g, "'");
}

function startGoogleSheetsStub() {
  return new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      let rawBody = '';
      req.on('data', (c) => {
        rawBody += c;
      });
      req.on('end', () => {
        const urlPath = (req.url || '').split('?')[0];

        if (urlPath === '/__sheets' && req.method === 'GET') {
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify(sheetsStore));
          return;
        }
        if (urlPath === '/__sheets/reset' && req.method === 'POST') {
          sheetsStore = {};
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ ok: true }));
          return;
        }
        if (urlPath === '/__sheets/cell' && req.method === 'POST') {
          const { sheetTitle, rowIndex, colName, value } = JSON.parse(rawBody || '{}');
          const rows = sheetsStore[sheetTitle] || [];
          const headers = rows[0] || [];
          const colIdx = headers.indexOf(colName);
          if (colIdx >= 0 && rows[rowIndex]) {
            rows[rowIndex][colIdx] = String(value ?? '');
          }
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ ok: colIdx >= 0, rows }));
          return;
        }

        if (urlPath === '/oauth2/token' && req.method === 'POST') {
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ access_token: 'mock-e2e-gs-token', expires_in: 3600 }));
          return;
        }

        if (urlPath.match(/^\/v4\/spreadsheets\/[^/]+$/) && req.method === 'GET') {
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(
            JSON.stringify({
              properties: { title: 'HOMEHUB - BUILDING MANAGEMENT' },
              sheets: Object.keys(sheetsStore).map((title) => ({ properties: { title } })),
            })
          );
          return;
        }

        if (urlPath.match(/^\/v4\/spreadsheets\/[^/]+\/values:batchGet$/) && req.method === 'GET') {
          const parsedUrl = new URL(req.url || '', `http://127.0.0.1:${GS_STUB_PORT}`);
          const ranges = parsedUrl.searchParams.getAll('ranges');
          const valueRanges = ranges.map((r) => {
            const title = parseSheetTitleFromRange(r);
            return { range: r, values: sheetsStore[title] || [] };
          });
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ valueRanges }));
          return;
        }

        if (urlPath.match(/^\/v4\/spreadsheets\/[^/]+\/values:batchUpdate$/) && req.method === 'POST') {
          const body = JSON.parse(rawBody || '{}');
          let totalUpdatedRows = 0;
          for (const entry of body.data || []) {
            const title = parseSheetTitleFromRange(entry.range || '');
            const rowMatch = String(entry.range || '').match(/!A(\d+)/);
            const startRow = rowMatch ? Number(rowMatch[1]) - 1 : 0;
            const existing = sheetsStore[title] || [];
            const incoming = entry.values || [];
            for (let i = 0; i < incoming.length; i++) {
              existing[startRow + i] = incoming[i].map((c) => String(c ?? ''));
            }
            sheetsStore[title] = existing;
            totalUpdatedRows += incoming.length;
          }
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ totalUpdatedRows }));
          return;
        }

        if (urlPath.endsWith(':batchUpdate') && req.method === 'POST') {
          const body = JSON.parse(rawBody || '{}');
          for (const r of body.requests || []) {
            const title = r?.addSheet?.properties?.title;
            if (title && !sheetsStore[title]) {
              sheetsStore[title] = [];
            }
          }
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ replies: [] }));
          return;
        }

        const clearMatch = urlPath.match(/^\/v4\/spreadsheets\/[^/]+\/values\/(.+):clear$/);
        if (clearMatch && req.method === 'POST') {
          const title = parseSheetTitleFromRange(clearMatch[1]);
          sheetsStore[title] = [];
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ clearedRange: title }));
          return;
        }

        const valuesMatch = urlPath.match(/^\/v4\/spreadsheets\/[^/]+\/values\/(.+)$/);
        if (valuesMatch && req.method === 'GET') {
          const title = parseSheetTitleFromRange(valuesMatch[1]);
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ values: sheetsStore[title] || [] }));
          return;
        }

        if (valuesMatch && req.method === 'PUT') {
          const title = parseSheetTitleFromRange(valuesMatch[1]);
          const body = JSON.parse(rawBody || '{}');
          const decodedRange = decodeURIComponent(valuesMatch[1]);
          const rowMatch = decodedRange.match(/!A(\d+)/);
          const startRow = rowMatch ? Number(rowMatch[1]) - 1 : 0;
          const existing = sheetsStore[title] || [];
          const incoming = body.values || [];
          if (startRow === 0 && incoming.length > 1) {
            sheetsStore[title] = incoming.map((r) => r.map((c) => String(c ?? '')));
          } else {
            for (let i = 0; i < incoming.length; i++) {
              existing[startRow + i] = incoming[i].map((c) => String(c ?? ''));
            }
            sheetsStore[title] = existing;
          }
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ updatedRows: incoming.length }));
          return;
        }

        res.writeHead(404);
        res.end('Google Sheets Stub: Not found');
      });
    });
    server.on('error', reject);
    server.listen(GS_STUB_PORT, '127.0.0.1', () => resolve(server));
  });
}

let stubState = {
  mode: 'auto',
  requests: [],
};

function startGeminiStub() {
  return new Promise((resolve, reject) => {
    const server = http.createServer((req, res) => {
      let rawBody = '';
      req.on('data', (chunk) => {
        rawBody += chunk;
      });
      req.on('end', () => {
        if (req.url === '/__control' && req.method === 'POST') {
          try {
            const parsed = JSON.parse(rawBody || '{}');
            if (parsed.mode) stubState.mode = parsed.mode;
            if (parsed.resetRequests) stubState.requests = [];
          } catch {
            // ignore
          }
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ mode: stubState.mode }));
          return;
        }

        if (req.url === '/__requests' && req.method === 'GET') {
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify(stubState.requests));
          return;
        }

        const match = req.url?.match(/\/v1beta\/models\/([^:]+):generateContent/);
        if (match && req.method === 'POST') {
          const model = match[1];
          stubState.requests.push({
            model,
            url: req.url,
            hasApiKeyHeader: Boolean(req.headers['x-goog-api-key']),
            body: rawBody,
          });

          if (stubState.mode === 'fail-503') {
            res.writeHead(503, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ error: { message: 'Stubbed 503 unavailable' } }));
            return;
          }

          if (stubState.mode === 'fallback-primary-503' && model === 'gemini-3.8-flash') {
            res.writeHead(503, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ error: { message: 'Primary model overloaded' } }));
            return;
          }

          let payloadJson = {};
          try {
            payloadJson = JSON.parse(rawBody || '{}');
          } catch {
            payloadJson = {};
          }
          const contents = payloadJson.contents || [];
          const hasImagePart = contents.some((c) =>
            (c.parts || []).some((p) => p.inline_data || p.inlineData)
          );
          const schemaKeys = Object.keys(payloadJson.generationConfig?.responseSchema?.properties || {});
          const allText = contents
            .flatMap((c) => c.parts || [])
            .map((p) => p.text || '')
            .join('\n')
            .toLowerCase();

          let aiJson;
          if (hasImagePart) {
            if (stubState.mode === 'utility-blurry') {
              aiJson = {
                detectedUtilityType: 'UNKNOWN',
                readable: false,
                imageQuality: 'BLURRY',
                meterReading: null,
                confidence: 0.15,
                reason: 'Ảnh bị mờ, không nhìn rõ mặt số đồng hồ',
              };
            } else if (allText.includes('water')) {
              aiJson = {
                detectedUtilityType: 'WATER',
                readable: true,
                imageQuality: 'CLEAR',
                meterReading: 28,
                confidence: 0.94,
                reason: 'Đồng hồ nước hiển thị rõ nét',
              };
            } else {
              aiJson = {
                detectedUtilityType: 'ELECTRICITY',
                readable: true,
                imageQuality: 'CLEAR',
                meterReading: 145,
                confidence: 0.96,
                reason: 'Đồng hồ điện hiển thị rõ nét',
              };
            }
          } else if (schemaKeys.includes('suggestedResidentReply')) {
            aiJson = {
              categoryClassification: 'Nước',
              suggestedCategoryCode: 'UTILITIES',
              suggestedPriority: 'HIGH',
              priorityReason: 'Rò rỉ nước liên tục cần kiểm tra sớm để tránh thấm dột',
              summary: 'Sự cố rò rỉ nước tại căn hộ cần xử lý kỹ thuật.',
              suggestedResolution: '1. Kiểm tra van khóa và xi-phông.\n2. Chụp ảnh trước và sau khi khắc phục.',
              suggestedResidentReply:
                'Ban quản lý đã tiếp nhận phản ánh của Quý cư dân và đang điều phối kỹ thuật viên kiểm tra trong ngày hôm nay.',
              safetyWarning: null,
            };
          } else if (schemaKeys.includes('suggestedNextSteps')) {
            aiJson = {
              answer:
                'Phí dịch vụ và hóa đơn hàng tháng được phát hành theo biểu phí tòa nhà và hỗ trợ thanh toán tại mục Hóa đơn & Thanh toán.',
              suggestedNextSteps: [
                'Mở mục Hóa đơn & Thanh toán để xem chi tiết',
                'Kiểm tra mục Nội quy & Tài liệu để nắm rõ quy định chung',
              ],
              referencedTopics: ['Phí dịch vụ', 'Hóa đơn', 'Quy định'],
            };
          } else if (stubState.mode === 'xss-injection') {
            aiJson = {
              assistantMessage:
                'Tôi đã ghi nhận <script>window.__xssExecuted=true</script> sự cố tại https://evil.example/steal để bạn xem lại.',
              title: 'Rò rỉ nước <img src=x onerror="window.__xssExecuted=true">',
              summary: 'Tóm tắt an toàn https://phish.example',
              description: 'Nước chảy dưới bồn rửa nhà bếp.',
              categoryCode: 'UTILITIES',
              prioritySuggestion: 'HIGH',
              locationText: 'Nhà bếp',
              missingInformation: [],
              needsFollowUp: false,
              safetyWarning: null,
              confidence: 0.9,
            };
          } else if (
            allText.includes('bồn rửa') ||
            allText.includes('nhà bếp') ||
            allText.includes('hành lang') ||
            allText.includes('tầng') ||
            allText.includes('phòng')
          ) {
            aiJson = {
              assistantMessage:
                'Tôi đã tổng hợp đầy đủ thông tin sự cố rò rỉ nước tại khu vực bếp. Bạn vui lòng kiểm tra bản xem trước bên cạnh và xác nhận để gửi tới Ban quản lý.',
              title: 'Rò rỉ nước dưới bồn rửa nhà bếp',
              summary: 'Ống xả dưới bồn rửa nhà bếp rò rỉ nước liên tục.',
              description: 'Nước dưới bồn rửa nhà bếp rò rỉ liên tục ra sàn từ sáng nay.',
              categoryCode: 'UTILITIES',
              prioritySuggestion: 'HIGH',
              locationText: 'Dưới bồn rửa nhà bếp',
              missingInformation: [],
              needsFollowUp: false,
              safetyWarning: null,
              confidence: 0.93,
            };
          } else {
            aiJson = {
              assistantMessage:
                'Bạn vui lòng cho biết rõ hơn sự cố xảy ra ở vị trí nào trong căn hộ hoặc tòa nhà và mức độ hiện tại?',
              title: 'Sự cố rò rỉ nước',
              summary: 'Cư dân báo có sự cố rò rỉ nước.',
              description: 'Cư dân phản ánh có rò rỉ nước.',
              categoryCode: 'UTILITIES',
              prioritySuggestion: 'MEDIUM',
              locationText: null,
              missingInformation: ['Vị trí cụ thể'],
              needsFollowUp: true,
              safetyWarning: null,
              confidence: 0.7,
            };
          }

          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(
            JSON.stringify({
              candidates: [
                {
                  finishReason: 'STOP',
                  content: {
                    parts: [{ text: JSON.stringify(aiJson) }],
                  },
                },
              ],
            })
          );
          return;
        }

        res.writeHead(404);
        res.end('Not found');
      });
    });

    server.on('error', reject);
    server.listen(STUB_PORT, '127.0.0.1', () => resolve(server));
  });
}

async function waitForHttp(url, timeoutMs = 60_000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    try {
      const resp = await fetch(url);
      if (resp.ok) return;
    } catch {
      // retry
    }
    await new Promise((r) => setTimeout(r, 500));
  }
  throw new Error(`Timed out waiting for ${url}`);
}

async function waitForSeededLogin(url, username, password, timeoutMs = 60_000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    try {
      const resp = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password }),
      });
      if (resp.ok) return;
    } catch {
      // retry while CommandLineRunner finishes seeding
    }
    await new Promise((r) => setTimeout(r, 500));
  }
  throw new Error(`Timed out waiting for seeded login at ${url}`);
}

async function main() {
  console.log('[E2E] Clean compiling backend for test-classpath run...');
  const pkg = spawnSync('./mvnw', ['clean', 'compile', '-q'], {
    cwd: backendDir,
    stdio: 'inherit',
  });
  if (pkg.status !== 0) {
    process.exit(pkg.status || 1);
  }

  const uploadDir = '/tmp/homehub-e2e-uploads';
  const privateUploadDir = '/tmp/homehub-e2e-private-uploads';
  fs.rmSync(uploadDir, { recursive: true, force: true });
  fs.rmSync(privateUploadDir, { recursive: true, force: true });

  const stubServer = await startGeminiStub();
  const gsStubServer = await startGoogleSheetsStub();
  console.log(`[E2E] Gemini HTTP stub listening on http://127.0.0.1:${STUB_PORT}`);
  console.log(`[E2E] Google Sheets mock HTTP listening on http://127.0.0.1:${GS_STUB_PORT}`);

  const springConfigJson = JSON.stringify({
    server: { port: BACKEND_PORT },
    spring: {
      datasource: {
        url: 'jdbc:h2:mem:buildingcare_e2e;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=false',
      },
    },
    app: {
      seed: {
        enabled: true,
        'default-password': SEED_PASSWORD,
      },
      ai: {
        enabled: true,
        provider: 'gemini',
        'api-key': 'e2e-stub-secret-key',
        'base-url': `http://127.0.0.1:${STUB_PORT}/v1beta`,
        model: 'gemini-3.8-flash',
        'fallback-model': 'gemini-3.1-flash-lite',
        'rate-limit-max-requests': 200,
      },
      'google-sheets': {
        enabled: true,
        'spreadsheet-id': 'e2e-sheet-001',
        'service-account-json': TEST_SERVICE_ACCOUNT_JSON,
        'api-base-url': `http://127.0.0.1:${GS_STUB_PORT}/v4/spreadsheets`,
        'oauth-token-url': `http://127.0.0.1:${GS_STUB_PORT}/oauth2/token`,
      },
      upload: { dir: uploadDir },
      'private-upload': { dir: privateUploadDir },
      cors: {
        'allowed-origins': `http://127.0.0.1:${FRONTEND_PORT},http://localhost:${FRONTEND_PORT}`,
      },
    },
  });

  const backendProc = spawn(
    './mvnw',
    [
      'spring-boot:run',
      '-Dspring-boot.run.profiles=test',
      '-Dspring-boot.run.useTestClasspath=true',
    ],
    {
      cwd: backendDir,
      detached: true,
      env: {
        ...process.env,
        APP_DEMO_ACCOUNTS_ENABLED: 'false',
        APP_SEED_ENABLED: 'true',
        APP_SEED_PASSWORD: SEED_PASSWORD,
        SPRING_APPLICATION_JSON: springConfigJson,
      },
      stdio: 'pipe',
    }
  );
  const backendLogs = [];
  backendProc.stdout.on('data', (d) => backendLogs.push(d.toString()));
  backendProc.stderr.on('data', (d) => backendLogs.push(d.toString()));

  let frontendProc;
  try {
    try {
      await waitForHttp(`http://127.0.0.1:${BACKEND_PORT}/api/health`, 90_000);
      await waitForSeededLogin(
        `http://127.0.0.1:${BACKEND_PORT}/api/auth/login`,
        'resident1',
        SEED_PASSWORD,
        45_000
      );
    } catch (err) {
      console.error(backendLogs.slice(-40).join(''));
      throw err;
    }
    console.log(`[E2E] Backend ready on http://127.0.0.1:${BACKEND_PORT}`);

    frontendProc = spawn(
      'npx',
      ['vite', '--host', '127.0.0.1', '--port', String(FRONTEND_PORT), '--strictPort'],
      {
        cwd: frontendDir,
        detached: true,
        env: {
          ...process.env,
          VITE_API_BASE_URL: '/api',
          VITE_DEV_PROXY_TARGET: `http://127.0.0.1:${BACKEND_PORT}`,
        },
        stdio: 'pipe',
      }
    );
    frontendProc.stderr.on('data', (d) => process.stderr.write(`[frontend] ${d}`));

    await waitForHttp(`http://127.0.0.1:${FRONTEND_PORT}`, 30_000);
    console.log(`[E2E] Frontend ready on http://127.0.0.1:${FRONTEND_PORT}`);

    const pwArgs = ['playwright', 'test', ...process.argv.slice(2)];
    const exitCode = await new Promise((resolve) => {
      const pw = spawn('npx', pwArgs, {
        cwd: frontendDir,
        env: {
          ...process.env,
          E2E_BASE_URL: `http://127.0.0.1:${FRONTEND_PORT}`,
          E2E_BACKEND_URL: `http://127.0.0.1:${BACKEND_PORT}`,
          E2E_STUB_URL: `http://127.0.0.1:${STUB_PORT}`,
          E2E_GS_STUB_URL: `http://127.0.0.1:${GS_STUB_PORT}`,
          E2E_SEED_PASSWORD: SEED_PASSWORD,
        },
        stdio: 'inherit',
      });
      pw.on('exit', (code) => resolve(code ?? 1));
    });

    process.exitCode = exitCode;
  } finally {
    for (const proc of [frontendProc, backendProc]) {
      if (proc && proc.pid) {
        try {
          process.kill(-proc.pid, 'SIGTERM');
        } catch {
          try {
            if (!proc.killed) proc.kill('SIGTERM');
          } catch {
            // ignore
          }
        }
      }
    }
    stubServer.close();
    gsStubServer.close();
    fs.rmSync(uploadDir, { recursive: true, force: true });
    fs.rmSync(privateUploadDir, { recursive: true, force: true });
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});

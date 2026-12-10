import test from 'node:test';
import assert from 'node:assert/strict';
import { buildChatWebSocketUrl } from '../src/services/api.js';
import {
  clearChatSessionState,
  filterChatRooms,
  formatChatDateDivider,
  formatFileSize,
  getFileExtensionBadge,
  getInitials,
  getRoomGroupCategory,
  getRoomTypeShortLabel,
  isSameCalendarDay,
  loadChatSessionState,
  saveChatSessionState,
  validateChatUploadFile,
} from '../src/utils/chat-helpers.js';

test('buildChatWebSocketUrl converts HTTP/HTTPS API URLs to WS/WSS STOMP endpoint', () => {
  assert.equal(
    buildChatWebSocketUrl('https://buildingcare-backend.onrender.com/api'),
    'wss://buildingcare-backend.onrender.com/ws-chat'
  );
  assert.equal(
    buildChatWebSocketUrl('https://buildingcare-backend.onrender.com/api/'),
    'wss://buildingcare-backend.onrender.com/ws-chat'
  );
  assert.equal(
    buildChatWebSocketUrl('http://localhost:8080/api'),
    'ws://localhost:8080/ws-chat'
  );
  assert.equal(
    buildChatWebSocketUrl('/api', { protocol: 'https:', host: 'frontend-tiktok-ui.vercel.app' }),
    'wss://frontend-tiktok-ui.vercel.app/ws-chat'
  );
});

test('validateChatUploadFile allows supported images and documents and rejects unsafe or oversized files', () => {
  assert.equal(validateChatUploadFile({ name: 'photo.jpg', size: 1024 }), null);
  assert.equal(validateChatUploadFile({ name: 'report.pdf', size: 2048 }), null);
  assert.equal(validateChatUploadFile({ name: 'sheet.xlsx', size: 4096 }), null);
  assert.match(validateChatUploadFile({ name: 'script.exe', size: 512 }), /chưa được hỗ trợ/);
  assert.match(
    validateChatUploadFile({ name: 'huge.png', size: 6 * 1024 * 1024 }),
    /5MB/
  );
});

test('chat helper formatting, filters, badges, and room categories work consistently', () => {
  assert.equal(getInitials('Nguyễn Văn An'), 'NA');
  assert.equal(getInitials('Admin'), 'AD');
  assert.equal(formatFileSize(500), '500 B');
  assert.equal(formatFileSize(2048), '2.0 KB');
  assert.equal(getFileExtensionBadge('hoa-don.pdf', 'application/pdf'), 'PDF');
  assert.equal(getFileExtensionBadge('bao-cao.docx', ''), 'DOCX');
  assert.equal(getRoomGroupCategory('COMMUNITY'), 'CORE');
  assert.equal(getRoomGroupCategory('INTERNAL_MANAGEMENT'), 'CORE');
  assert.equal(getRoomGroupCategory('FLOOR'), 'FLOOR');
  assert.equal(getRoomGroupCategory('DIRECT'), 'CONVERSATION');
  assert.equal(getRoomTypeShortLabel('FLOOR'), 'Theo tầng');

  const today = new Date().toISOString();
  assert.equal(formatChatDateDivider(today), 'Hôm nay');
  assert.equal(isSameCalendarDay(today, today), true);

  const sampleRooms = [
    { id: 1, name: 'Cộng đồng BuildingCare', roomType: 'COMMUNITY', unreadCount: 2 },
    { id: 2, name: 'Cư dân tầng 01', roomType: 'FLOOR', unreadCount: 0 },
    { id: 3, name: 'Hội cầu lông', roomType: 'CUSTOM_GROUP', unreadCount: 1 },
    { id: 4, name: 'Trần Thị Bình', roomType: 'DIRECT', unreadCount: 0, otherUser: { username: 'binh' } },
  ];
  assert.equal(filterChatRooms(sampleRooms, { filter: 'ALL' }).length, 4);
  assert.equal(filterChatRooms(sampleRooms, { filter: 'UNREAD' }).length, 2);
  assert.equal(filterChatRooms(sampleRooms, { filter: 'FLOOR' })[0].id, 2);
  assert.equal(filterChatRooms(sampleRooms, { filter: 'DIRECT', search: 'binh' }).length, 1);
});

test('chat session state helper persists and clears cleanly without window dependency', () => {
  assert.equal(loadChatSessionState(1), null);
  saveChatSessionState(1, { isOpen: true, activeRoomId: 9 });
  clearChatSessionState(1);
});

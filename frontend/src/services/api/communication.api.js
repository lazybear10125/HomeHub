import { api, unwrap } from './client';

export const communicationApi = {
  announcements: (params) => unwrap(api.get('/announcements', { params })),
  announcementDetail: (id) => unwrap(api.get(`/announcements/${id}`)),
  createAnnouncement: (payload) => unwrap(api.post('/announcements', payload)),
  notifications: (params) => unwrap(api.get('/notifications', { params })),
  unreadCount: () => unwrap(api.get('/notifications/unread-count')),
  markRead: (id) => unwrap(api.patch(`/notifications/${id}/read`)),
  markAllRead: () => unwrap(api.patch('/notifications/read-all')),
};

export const documentsApi = {
  list: (params) => unwrap(api.get('/documents', { params })),
  upload: ({ title, category, description, contentSummary, published, file }) => {
    const formData = new FormData();
    formData.append('title', title);
    formData.append('category', category);
    if (description) formData.append('description', description);
    if (contentSummary) formData.append('contentSummary', contentSummary);
    formData.append('published', String(Boolean(published)));
    formData.append('file', file);
    return unwrap(
      api.post('/documents', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
  downloadBlob: (id) => api.get(`/documents/${id}/download`, { responseType: 'blob' }),
  remove: (id) => unwrap(api.delete(`/documents/${id}`)),
};

export const filesApi = {
  uploadImage: (file) => {
    const formData = new FormData();
    formData.append('file', file);
    return unwrap(
      api.post('/files/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
};

export const chatApi = {
  rooms: (keyword) => unwrap(api.get('/chat/rooms', { params: keyword ? { keyword } : undefined })),
  room: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}`)),
  updateRoom: (roomId, payload) => unwrap(api.patch(`/chat/rooms/${roomId}`, payload)),
  updateRoomAvatar: (roomId, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return unwrap(
      api.post(`/chat/rooms/${roomId}/avatar`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
  muteRoom: (roomId, muted) => unwrap(api.patch(`/chat/rooms/${roomId}/mute`, { muted })),
  members: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}/members`)),
  bannedMembers: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}/banned`)),
  users: (keyword) => unwrap(api.get('/chat/users', { params: keyword ? { keyword } : undefined })),
  blockedUsers: () => unwrap(api.get('/chat/blocks')),
  blockUser: (targetUserId, reason) =>
    unwrap(api.post(`/chat/users/${targetUserId}/block`, reason ? { reason } : {})),
  unblockUser: (targetUserId) => unwrap(api.delete(`/chat/users/${targetUserId}/block`)),
  createDirect: (targetUserId) => unwrap(api.post('/chat/rooms/direct', { targetUserId })),
  createGroup: (payload) => unwrap(api.post('/chat/rooms/groups', payload)),
  addMembers: (roomId, userIds) => unwrap(api.post(`/chat/rooms/${roomId}/members`, { userIds })),
  updateMemberRole: (roomId, userId, memberRole) =>
    unwrap(api.patch(`/chat/rooms/${roomId}/members/${userId}/role`, { memberRole })),
  removeMember: (roomId, userId) => unwrap(api.delete(`/chat/rooms/${roomId}/members/${userId}`)),
  banMember: (roomId, userId, reason) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/ban`, reason ? { reason } : {})),
  unbanMember: (roomId, userId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/unban`)),
  restrictMember: (roomId, userId, reason) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/restrict`, reason ? { reason } : {})),
  unrestrictMember: (roomId, userId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/members/${userId}/unrestrict`)),
  leaveGroup: (roomId) => unwrap(api.post(`/chat/rooms/${roomId}/leave`)),
  messages: (roomId, params) => unwrap(api.get(`/chat/rooms/${roomId}/messages`, { params })),
  sendMessage: (roomId, payload) => unwrap(api.post(`/chat/rooms/${roomId}/messages`, payload)),
  sendMultipartMessage: (roomId, { content, replyToMessageId, clientMessageId, files = [] }) => {
    const formData = new FormData();
    if (content) formData.append('content', content);
    if (replyToMessageId) formData.append('replyToMessageId', String(replyToMessageId));
    if (clientMessageId) formData.append('clientMessageId', clientMessageId);
    files.forEach((f) => formData.append('files', f));
    return unwrap(
      api.post(`/chat/rooms/${roomId}/messages/multipart`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      }),
    );
  },
  editMessage: (roomId, messageId, content) =>
    unwrap(api.put(`/chat/rooms/${roomId}/messages/${messageId}`, { content })),
  deleteMessage: (roomId, messageId) =>
    unwrap(api.delete(`/chat/rooms/${roomId}/messages/${messageId}`)),
  markRead: (roomId, lastReadMessageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/read`, { lastReadMessageId })),
  markUnread: (roomId, lastReadMessageId) =>
    unwrap(
      api.post(`/chat/rooms/${roomId}/unread`, lastReadMessageId ? { lastReadMessageId } : {}),
    ),
  recallMessage: (roomId, messageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/messages/${messageId}/recall`)),
  pinnedMessages: (roomId) => unwrap(api.get(`/chat/rooms/${roomId}/pins`)),
  pinMessage: (roomId, messageId) =>
    unwrap(api.post(`/chat/rooms/${roomId}/messages/${messageId}/pin`)),
  unpinMessage: (roomId, messageId) =>
    unwrap(api.delete(`/chat/rooms/${roomId}/messages/${messageId}/pin`)),
  downloadAttachmentBlob: (attachmentId) =>
    api.get(`/chat/attachments/${attachmentId}/download`, {
      responseType: 'blob',
    }),
};

export const AI_DRAFT_STORAGE_PREFIX = 'homehub_ai_complaint_draft_v1_';
export const HOMEHUB_AI_QA_STORAGE_PREFIX = 'homehub_ai_qa_';

export function getAiDraftStorageKey(userId) {
  return userId ? `${AI_DRAFT_STORAGE_PREFIX}${userId}` : null;
}

export function getHomeHubAiStorageKey(userId) {
  return userId ? `${HOMEHUB_AI_QA_STORAGE_PREFIX}${userId}` : null;
}

export function createClientId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export function createEmptyDraft(defaultApartmentId = '') {
  return {
    apartmentId: defaultApartmentId ? String(defaultApartmentId) : '',
    categoryId: '',
    categoryCode: '',
    categoryName: '',
    title: '',
    description: '',
    locationDetail: '',
    priority: 'MEDIUM',
    aiSuggestedPriority: null,
    aiSuggestedCategoryCode: null,
    suggestedDepartment: '',
    aiSummary: '',
    confidence: null,
  };
}

export function readAiDraftSession(
  userId,
  storage = typeof window !== 'undefined' ? window.sessionStorage : null,
) {
  const key = getAiDraftStorageKey(userId);
  if (!storage || !key) return null;
  try {
    const raw = storage.getItem(key);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function writeAiDraftSession(
  userId,
  payload,
  storage = typeof window !== 'undefined' ? window.sessionStorage : null,
) {
  const key = getAiDraftStorageKey(userId);
  if (!storage || !key) return;
  try {
    // Store only complaint draft & conversation messages (never tokens or secrets)
    storage.setItem(key, JSON.stringify(payload));
  } catch {
    // Ignore storage quota errors
  }
}

export function clearHomeHubAiSession(
  userId,
  storage = typeof window !== 'undefined' ? window.sessionStorage : null,
) {
  if (!storage) return;
  try {
    const key = getHomeHubAiStorageKey(userId);
    if (key) {
      storage.removeItem(key);
      return;
    }
    for (let i = storage.length - 1; i >= 0; i -= 1) {
      const k = storage.key(i);
      if (k && k.startsWith(HOMEHUB_AI_QA_STORAGE_PREFIX)) {
        storage.removeItem(k);
      }
    }
  } catch {
    // Ignore storage access errors
  }
}

export function clearAiDraftSession(
  userId,
  storage = typeof window !== 'undefined' ? window.sessionStorage : null,
) {
  if (!storage) return;
  try {
    const key = getAiDraftStorageKey(userId);
    if (key) {
      storage.removeItem(key);
      return;
    }
    for (let i = storage.length - 1; i >= 0; i -= 1) {
      const k = storage.key(i);
      if (k && k.startsWith(AI_DRAFT_STORAGE_PREFIX)) {
        storage.removeItem(k);
      }
    }
  } catch {
    // Ignore storage access errors
  }
}

export function mergeAiDraftResponse(prevDraft, resDraft = {}, editedFields = {}) {
  const isEdited = (field) => Boolean(editedFields && editedFields[field]);
  return {
    ...prevDraft,
    apartmentId:
      !isEdited('apartmentId') && resDraft.apartmentId
        ? String(resDraft.apartmentId)
        : prevDraft.apartmentId,
    categoryId:
      !isEdited('categoryId') && resDraft.categoryId
        ? String(resDraft.categoryId)
        : prevDraft.categoryId,
    categoryCode:
      !isEdited('categoryId') && resDraft.categoryCode
        ? resDraft.categoryCode
        : prevDraft.categoryCode,
    categoryName:
      !isEdited('categoryId') && resDraft.categoryName
        ? resDraft.categoryName
        : prevDraft.categoryName,
    title: !isEdited('title') && resDraft.title ? resDraft.title : prevDraft.title,
    description:
      !isEdited('description') && resDraft.description
        ? resDraft.description
        : prevDraft.description,
    locationDetail:
      !isEdited('locationDetail') && resDraft.locationDetail
        ? resDraft.locationDetail
        : prevDraft.locationDetail,
    priority:
      !isEdited('priority') && resDraft.prioritySuggestion
        ? resDraft.prioritySuggestion
        : prevDraft.priority || 'MEDIUM',
    aiSuggestedPriority: resDraft.prioritySuggestion || prevDraft.aiSuggestedPriority,
    aiSuggestedCategoryCode: resDraft.categoryCode || prevDraft.aiSuggestedCategoryCode,
    suggestedDepartment: resDraft.suggestedDepartment || prevDraft.suggestedDepartment,
    aiSummary: resDraft.aiSummary || prevDraft.aiSummary,
    confidence: resDraft.confidence ?? prevDraft.confidence,
  };
}

export function validateAiDraft(draft = {}) {
  const errors = {};
  if (!draft.apartmentId) errors.apartmentId = 'Vui lòng chọn căn hộ';
  if (!draft.categoryId) errors.categoryId = 'Vui lòng chọn danh mục';
  if (!draft.title || draft.title.trim().length < 3) {
    errors.title = 'Tiêu đề tối thiểu 3 ký tự';
  } else if (draft.title.trim().length > 200) {
    errors.title = 'Tiêu đề tối đa 200 ký tự';
  }
  if (!draft.description || draft.description.trim().length < 5) {
    errors.description = 'Mô tả chi tiết tối thiểu 5 ký tự';
  }
  if (draft.locationDetail && draft.locationDetail.trim().length > 255) {
    errors.locationDetail = 'Vị trí tối đa 255 ký tự';
  }
  return errors;
}

export function extractFallbackDescription(draft = {}, messages = [], inputText = '') {
  const draftDesc = (draft.description || '').trim();
  if (draftDesc) return draftDesc;
  const typed = (inputText || '').trim();
  if (typed) return typed;
  const userMsgs = (messages || [])
    .filter((m) => m?.role === 'user' && m?.content)
    .map((m) => m.content.trim())
    .filter(Boolean);
  return userMsgs.join('\n');
}

export function formatAiErrorMessage(error) {
  if (!error) return 'Không thể kết nối tới trợ lý AI, vui lòng thử lại.';
  const status = error.response?.status;
  const serverMessage = error.response?.data?.message;

  if (!error.response) {
    if (error.code === 'ECONNABORTED') {
      return 'Yêu cầu tới trợ lý AI quá thời gian chờ. Bạn có thể thử lại hoặc chuyển sang form truyền thống.';
    }
    return 'Mất kết nối tới máy chủ. Vui lòng kiểm tra mạng, thử lại hoặc chuyển sang form truyền thống.';
  }
  if (status === 400) {
    return serverMessage || 'Nội dung gửi lên chưa hợp lệ. Vui lòng kiểm tra lại tin nhắn.';
  }
  if (status === 401) {
    return 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại để tiếp tục.';
  }
  if (status === 403) {
    return (
      serverMessage || 'Bạn không có quyền sử dụng tính năng này hoặc truy cập căn hộ đã chọn.'
    );
  }
  if (status === 429) {
    return (
      serverMessage ||
      'Bạn đang gửi quá nhiều yêu cầu tới AI. Vui lòng chờ ít phút hoặc dùng form truyền thống.'
    );
  }
  if (status === 503 || status >= 500) {
    return (
      serverMessage ||
      'Trợ lý AI hiện tạm thời không khả dụng. Bạn có thể thử lại hoặc dùng form truyền thống.'
    );
  }
  return serverMessage || error.message || 'Đã xảy ra lỗi khi trao đổi với trợ lý AI.';
}

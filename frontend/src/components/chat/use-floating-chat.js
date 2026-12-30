import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../../contexts/auth-context';
import { chatApi } from '../../services/endpoints';
import { ChatSocketManager } from '../../services/chat-socket';
import { isNativePlatform, notificationAdapter } from '../../platform';
import {
  CHAT_MAX_ATTACHMENTS,
  filterChatRooms,
  generateClientMessageId,
  getRoomGroupCategory,
  loadChatSessionState,
  saveChatSessionState,
  validateChatUploadFile,
} from '../../utils/chat-helpers';

const DEFAULT_PANEL_WIDTH = 800;
const DEFAULT_PANEL_HEIGHT = 560;

export function useFloatingChat() {
  const { user, isAuthenticated } = useAuth();
  const userId = user?.id || null;

  const savedSession = useMemo(() => loadChatSessionState(userId), [userId]);

  const [isOpen, setIsOpen] = useState(() => Boolean(savedSession?.isOpen));
  const [isMinimized, setIsMinimized] = useState(() => Boolean(savedSession?.isMinimized));
  const [isMaximized, setIsMaximized] = useState(() => Boolean(savedSession?.isMaximized));
  const [activeRoomId, setActiveRoomId] = useState(() => savedSession?.activeRoomId || null);
  const [panelPos, setPanelPos] = useState(() => savedSession?.position || null);
  const [mobileShowMessages, setMobileShowMessages] = useState(false);
  const [windowVisible, setWindowVisible] = useState(false);

  const [networkOnline, setNetworkOnline] = useState(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true,
  );
  const [isDesktopViewport, setIsDesktopViewport] = useState(() =>
    typeof window !== 'undefined' ? window.innerWidth >= 640 : true,
  );
  const [socketStatus, setSocketStatus] = useState('disconnected');
  const [rooms, setRooms] = useState([]);
  const [loadingRooms, setLoadingRooms] = useState(false);
  const [roomSearch, setRoomSearch] = useState('');
  const [roomFilter, setRoomFilter] = useState('ALL');
  const [userSearchResults, setUserSearchResults] = useState([]);
  const [floorsExpanded, setFloorsExpanded] = useState(false);

  const [messagesByRoom, setMessagesByRoom] = useState({});
  const [hasMoreByRoom, setHasMoreByRoom] = useState({});
  const [pinnedByRoom, setPinnedByRoom] = useState({});
  const [roomMembersByRoom, setRoomMembersByRoom] = useState({});
  const [showPinnedPanel, setShowPinnedPanel] = useState(false);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [loadingOlder, setLoadingOlder] = useState(false);
  const [showScrollBottomBtn, setShowScrollBottomBtn] = useState(false);
  const [pendingNewCount, setPendingNewCount] = useState(0);

  const [draftText, setDraftText] = useState('');
  const [pendingFiles, setPendingFiles] = useState([]);
  const [pendingFilePreviews, setPendingFilePreviews] = useState({});
  const [replyTarget, setReplyTarget] = useState(null);
  const [editingMessage, setEditingMessage] = useState(null);
  const [mentionQuery, setMentionQuery] = useState(null);
  const [sending, setSending] = useState(false);
  const [errorBanner, setErrorBanner] = useState('');

  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [membersModalOpen, setMembersModalOpen] = useState(false);

  const socketRef = useRef(null);
  const activeRoomIdRef = useRef(activeRoomId);
  const isOpenRef = useRef(isOpen && !isMinimized);
  const messagesEndRef = useRef(null);
  const messageContainerRef = useRef(null);
  const imageInputRef = useRef(null);
  const fileInputRef = useRef(null);
  const textareaRef = useRef(null);
  const dragStateRef = useRef(null);
  const skipAutoScrollRef = useRef(false);
  const isNearBottomRef = useRef(true);
  const stompPendingTimersRef = useRef(new Map());

  useEffect(() => {
    activeRoomIdRef.current = activeRoomId;
  }, [activeRoomId]);

  useEffect(() => {
    isOpenRef.current = isOpen && !isMinimized;
  }, [isOpen, isMinimized]);

  useEffect(() => {
    if (isOpen && !isMinimized) {
      const raf = requestAnimationFrame(() => setWindowVisible(true));
      return () => cancelAnimationFrame(raf);
    }
    setWindowVisible(false);
    return undefined;
  }, [isOpen, isMinimized]);

  useEffect(() => {
    if (!userId) return;
    saveChatSessionState(userId, {
      isOpen,
      isMinimized,
      isMaximized,
      activeRoomId,
      position: panelPos,
    });
  }, [userId, isOpen, isMinimized, isMaximized, activeRoomId, panelPos]);

  useEffect(() => {
    const onOnline = () => {
      setNetworkOnline(true);
      socketRef.current?.reconnect();
    };
    const onOffline = () => {
      setNetworkOnline(false);
      setSocketStatus('disconnected');
    };
    const onResize = () => {
      if (typeof window !== 'undefined') {
        setIsDesktopViewport(window.innerWidth >= 640);
      }
      setPanelPos((prev) => {
        if (!prev || typeof window === 'undefined') return prev;
        const panelWidth = Math.min(DEFAULT_PANEL_WIDTH, window.innerWidth - 24);
        const panelHeight = Math.min(DEFAULT_PANEL_HEIGHT, window.innerHeight - 24);
        const maxLeft = Math.max(8, window.innerWidth - panelWidth - 8);
        const maxTop = Math.max(8, window.innerHeight - panelHeight - 8);
        return {
          left: Math.min(Math.max(8, prev.left), maxLeft),
          top: Math.min(Math.max(8, prev.top), maxTop),
        };
      });
    };
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    window.addEventListener('resize', onResize);
    window.addEventListener('homehub:app-resumed', onOnline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      window.removeEventListener('resize', onResize);
      window.removeEventListener('homehub:app-resumed', onOnline);
    };
  }, []);

  useEffect(() => {
    const previews = {};
    pendingFiles.forEach((f, idx) => {
      if (f.type?.startsWith('image/')) {
        previews[`${f.name}-${f.size}-${idx}`] = URL.createObjectURL(f);
      }
    });
    setPendingFilePreviews(previews);
    return () => {
      Object.values(previews).forEach((url) => URL.revokeObjectURL(url));
    };
  }, [pendingFiles]);

  const activeRoom = useMemo(
    () => rooms.find((r) => Number(r.id) === Number(activeRoomId)) || null,
    [rooms, activeRoomId],
  );

  const totalUnreadCount = useMemo(
    () => rooms.reduce((sum, r) => sum + Number(r.unreadCount || 0), 0),
    [rooms],
  );

  const activeMessages = useMemo(
    () => (activeRoomId ? messagesByRoom[activeRoomId] || [] : []),
    [messagesByRoom, activeRoomId],
  );

  const activePinned = useMemo(
    () => (activeRoomId ? pinnedByRoom[activeRoomId] || [] : []),
    [pinnedByRoom, activeRoomId],
  );

  const loadRooms = useCallback(async () => {
    if (!userId) return;
    setLoadingRooms(true);
    try {
      const list = await chatApi.rooms();
      setRooms(list || []);
      setActiveRoomId((prev) => {
        if (prev && (list || []).some((r) => Number(r.id) === Number(prev))) {
          return prev;
        }
        return list && list.length > 0 ? list[0].id : null;
      });
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể tải danh sách hội thoại');
    } finally {
      setLoadingRooms(false);
    }
  }, [userId]);

  useEffect(() => {
    const onOpenRoomEvent = (evt) => {
      const targetRoomId = evt?.detail?.roomId;
      setIsOpen(true);
      setIsMinimized(false);
      if (targetRoomId) {
        setActiveRoomId(Number(targetRoomId));
        setMobileShowMessages(true);
      }
      loadRooms();
    };
    window.addEventListener('homehub:open-chat-room', onOpenRoomEvent);
    return () => window.removeEventListener('homehub:open-chat-room', onOpenRoomEvent);
  }, [loadRooms]);

  const markRoomAsRead = useCallback(async (roomId, latestMessageId) => {
    if (!roomId) return;
    setRooms((prev) =>
      prev.map((r) => (Number(r.id) === Number(roomId) ? { ...r, unreadCount: 0 } : r)),
    );
    const sentViaWs = socketRef.current?.sendReadReceipt(roomId, latestMessageId);
    if (!sentViaWs) {
      try {
        await chatApi.markRead(roomId, latestMessageId);
      } catch {
        // Ignore silent read update failures
      }
    }
  }, []);

  const loadRoomConversation = useCallback(
    async (roomId) => {
      if (!roomId || !userId) return;
      setLoadingMessages(true);
      setErrorBanner('');
      setPendingNewCount(0);
      setShowScrollBottomBtn(false);
      isNearBottomRef.current = true;
      try {
        const [page, pins, members] = await Promise.all([
          chatApi.messages(roomId, { size: 30 }),
          chatApi.pinnedMessages(roomId),
          chatApi.members(roomId).catch(() => []),
        ]);
        const list = page?.messages || [];
        setMessagesByRoom((prev) => ({ ...prev, [roomId]: list }));
        setHasMoreByRoom((prev) => ({
          ...prev,
          [roomId]: Boolean(page?.hasMore),
        }));
        setPinnedByRoom((prev) => ({ ...prev, [roomId]: pins || [] }));
        setRoomMembersByRoom((prev) => ({ ...prev, [roomId]: members || [] }));

        if (isOpenRef.current && list.length > 0) {
          markRoomAsRead(roomId, list[list.length - 1].id);
        } else if (isOpenRef.current) {
          setRooms((prev) =>
            prev.map((r) => (Number(r.id) === Number(roomId) ? { ...r, unreadCount: 0 } : r)),
          );
        }
      } catch (err) {
        setErrorBanner(err?.response?.data?.message || 'Không thể tải nội dung trò chuyện');
      } finally {
        setLoadingMessages(false);
      }
    },
    [userId, markRoomAsRead],
  );

  const upsertMessageInRoom = useCallback((roomId, incomingMsg) => {
    if (!roomId || !incomingMsg) return;
    if (
      incomingMsg.clientMessageId &&
      stompPendingTimersRef.current.has(incomingMsg.clientMessageId)
    ) {
      clearTimeout(stompPendingTimersRef.current.get(incomingMsg.clientMessageId));
      stompPendingTimersRef.current.delete(incomingMsg.clientMessageId);
    }
    setMessagesByRoom((prev) => {
      const current = prev[roomId] || [];
      const existingIdx = current.findIndex(
        (m) =>
          (incomingMsg.id && Number(m.id) === Number(incomingMsg.id)) ||
          (incomingMsg.clientMessageId && m.clientMessageId === incomingMsg.clientMessageId),
      );
      let next;
      if (existingIdx >= 0) {
        next = current.map((m, idx) => (idx === existingIdx ? incomingMsg : m));
      } else {
        next = [...current, incomingMsg];
      }
      return { ...prev, [roomId]: next };
    });
  }, []);

  const handleRoomSocketEvent = useCallback(
    (event) => {
      if (!event?.roomId) return;
      const roomId = event.roomId;

      if (event.eventType === 'ROOM_UPDATED') {
        loadRooms();
        if (Number(activeRoomIdRef.current) === Number(roomId)) {
          chatApi
            .members(roomId)
            .then((m) => setRoomMembersByRoom((prev) => ({ ...prev, [roomId]: m || [] })))
            .catch(() => {});
        }
        return;
      }

      if (event.eventType === 'MESSAGE_CREATED' && event.message) {
        const isIncomingFromOther = Number(event.message.senderUserId) !== Number(userId);
        const currentlyViewing =
          isOpenRef.current && Number(activeRoomIdRef.current) === Number(roomId);

        if (currentlyViewing && isIncomingFromOther && !isNearBottomRef.current) {
          skipAutoScrollRef.current = true;
          setPendingNewCount((c) => c + 1);
          setShowScrollBottomBtn(true);
        }

        upsertMessageInRoom(roomId, event.message);

        setRooms((prev) =>
          prev
            .map((r) => {
              if (Number(r.id) !== Number(roomId)) return r;
              const previewText = `${event.message.senderName}: ${
                event.message.content || '[Tệp đính kèm]'
              }`;
              return {
                ...r,
                lastMessageId: event.message.id,
                lastMessageSenderName: event.message.senderName,
                lastMessagePreview: previewText,
                lastMessageAt: event.message.createdAt,
                unreadCount:
                  !isIncomingFromOther || currentlyViewing ? 0 : Number(r.unreadCount || 0) + 1,
              };
            })
            .sort((a, b) => {
              if (a.lastMessageAt && b.lastMessageAt) {
                return new Date(b.lastMessageAt) - new Date(a.lastMessageAt);
              }
              if (a.lastMessageAt) return -1;
              if (b.lastMessageAt) return 1;
              return Number(a.id) - Number(b.id);
            }),
        );

        if (currentlyViewing && isIncomingFromOther) {
          markRoomAsRead(roomId, event.message.id);
        }
      } else if (event.eventType === 'MESSAGE_UPDATED' && event.message) {
        skipAutoScrollRef.current = true;
        upsertMessageInRoom(roomId, event.message);
        setRooms((prev) =>
          prev.map((r) =>
            Number(r.id) === Number(roomId) && Number(r.lastMessageId) === Number(event.message.id)
              ? {
                  ...r,
                  lastMessagePreview: `${event.message.senderName}: ${event.message.content}`,
                }
              : r,
          ),
        );
      } else if (event.eventType === 'MESSAGE_DELETED' && event.messageId) {
        skipAutoScrollRef.current = true;
        setMessagesByRoom((prev) => ({
          ...prev,
          [roomId]: (prev[roomId] || []).filter((m) => Number(m.id) !== Number(event.messageId)),
        }));
        setPinnedByRoom((prev) => ({
          ...prev,
          [roomId]: (prev[roomId] || []).filter(
            (p) => Number(p.messageId) !== Number(event.messageId),
          ),
        }));
        loadRooms();
      } else if (event.eventType === 'MESSAGE_RECALLED' && event.message) {
        skipAutoScrollRef.current = true;
        upsertMessageInRoom(roomId, event.message);
        setPinnedByRoom((prev) => ({
          ...prev,
          [roomId]: (prev[roomId] || []).filter(
            (p) => Number(p.messageId) !== Number(event.message.id),
          ),
        }));
        setRooms((prev) =>
          prev.map((r) =>
            Number(r.id) === Number(roomId) && Number(r.lastMessageId) === Number(event.message.id)
              ? {
                  ...r,
                  lastMessagePreview: `${event.message.senderName}: Tin nhắn đã được thu hồi`,
                }
              : r,
          ),
        );
      } else if (event.eventType === 'PIN_UPDATED') {
        const msgId = event.pinnedMessageId;
        const isPinned = Boolean(event.pinned);
        skipAutoScrollRef.current = true;
        setMessagesByRoom((prev) => ({
          ...prev,
          [roomId]: (prev[roomId] || []).map((m) =>
            Number(m.id) === Number(msgId) ? { ...m, pinned: isPinned } : m,
          ),
        }));
        chatApi
          .pinnedMessages(roomId)
          .then((pins) => setPinnedByRoom((prev) => ({ ...prev, [roomId]: pins || [] })))
          .catch(() => {});
      } else if (event.eventType === 'READ_UPDATED' && event.lastReadMessageId) {
        if (Number(event.readerUserId) !== Number(userId)) {
          skipAutoScrollRef.current = true;
          setMessagesByRoom((prev) => ({
            ...prev,
            [roomId]: (prev[roomId] || []).map((m) =>
              Number(m.id) <= Number(event.lastReadMessageId) &&
              Number(m.senderUserId) === Number(userId)
                ? {
                    ...m,
                    readCount: Math.max(Number(m.readCount || 0), 1),
                    deliveryStatus: 'READ',
                  }
                : m,
            ),
          }));
        }
      }
    },
    [userId, upsertMessageInRoom, markRoomAsRead, loadRooms],
  );

  const handleUserSocketEvent = useCallback(
    (event) => {
      if (!event) return;
      if (event.eventType === 'ROOM_UPDATED') {
        loadRooms();
      } else if (event.eventType === 'ROOM_MESSAGE_ALERT' && event.message) {
        window.dispatchEvent(new Event('homehub:notifications-updated'));
        const roomId = event.roomId;
        const viewingThisRoom =
          isOpenRef.current && Number(activeRoomIdRef.current) === Number(roomId);
        if (!viewingThisRoom) {
          setRooms((prev) => {
            const matchedRoom = prev.find((r) => Number(r.id) === Number(roomId));
            if (!matchedRoom?.muted) {
              notificationAdapter.showAlertNotification({
                title: matchedRoom?.name || 'HomeHub Chat',
                body: `${event.message.senderName}: ${event.message.content || '[Tệp đính kèm]'}`,
                extra: { roomId },
                onlyWhenBackground: true,
              });
            }
            const exists = prev.some((r) => Number(r.id) === Number(roomId));
            if (!exists) {
              loadRooms();
              return prev;
            }
            return prev
              .map((r) =>
                Number(r.id) === Number(roomId)
                  ? {
                      ...r,
                      unreadCount: Number(r.unreadCount || 0) + 1,
                      lastMessageId: event.message.id,
                      lastMessageSenderName: event.message.senderName,
                      lastMessagePreview: `${event.message.senderName}: ${
                        event.message.content || '[Tệp đính kèm]'
                      }`,
                      lastMessageAt: event.message.createdAt,
                    }
                  : r,
              )
              .sort((a, b) => {
                if (a.lastMessageAt && b.lastMessageAt) {
                  return new Date(b.lastMessageAt) - new Date(a.lastMessageAt);
                }
                if (a.lastMessageAt) return -1;
                if (b.lastMessageAt) return 1;
                return Number(a.id) - Number(b.id);
              });
          });
        }
      }
    },
    [loadRooms],
  );

  const handlePresenceSocketEvent = useCallback((event) => {
    if (!event?.presenceUserId) return;
    const targetId = Number(event.presenceUserId);
    const online = Boolean(event.online);
    setRooms((prev) =>
      prev.map((r) =>
        r.otherUser && Number(r.otherUser.userId) === targetId
          ? { ...r, otherUser: { ...r.otherUser, online } }
          : r,
      ),
    );
    setMessagesByRoom((prev) => prev);
  }, []);

  useEffect(() => {
    if (!isAuthenticated || !userId) {
      socketRef.current?.disconnect();
      socketRef.current = null;
      setRooms([]);
      setMessagesByRoom({});
      return undefined;
    }

    loadRooms();

    const manager = new ChatSocketManager({
      onStatusChange: (status) => setSocketStatus(status),
      onRoomEvent: handleRoomSocketEvent,
      onUserEvent: handleUserSocketEvent,
      onPresenceEvent: handlePresenceSocketEvent,
      onError: (msg) => setErrorBanner(msg),
    });
    const timers = stompPendingTimersRef.current;
    socketRef.current = manager;
    manager.connect();

    return () => {
      timers.forEach((t) => clearTimeout(t));
      timers.clear();
      manager.disconnect();
      if (socketRef.current === manager) {
        socketRef.current = null;
      }
    };
  }, [
    isAuthenticated,
    userId,
    loadRooms,
    handleRoomSocketEvent,
    handleUserSocketEvent,
    handlePresenceSocketEvent,
  ]);

  useEffect(() => {
    if (!isAuthenticated || !userId) return;
    socketRef.current?.setActiveRoom(activeRoomId);
    if (isOpen && !isMinimized && activeRoomId) {
      loadRoomConversation(activeRoomId);
    }
  }, [isAuthenticated, userId, isOpen, isMinimized, activeRoomId, loadRoomConversation]);

  useEffect(() => {
    if (skipAutoScrollRef.current) {
      skipAutoScrollRef.current = false;
      return;
    }
    if (isOpen && !isMinimized && messagesEndRef.current && isNearBottomRef.current) {
      messagesEndRef.current.scrollIntoView({
        behavior: 'smooth',
        block: 'end',
      });
    }
  }, [isOpen, isMinimized, activeRoomId, activeMessages.length]);

  useEffect(() => {
    if (!isOpen || isMinimized || !roomSearch.trim()) {
      setUserSearchResults([]);
      return undefined;
    }
    let active = true;
    const timer = setTimeout(() => {
      chatApi
        .users(roomSearch.trim())
        .then((res) => {
          if (active) setUserSearchResults(res || []);
        })
        .catch(() => {});
    }, 220);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [isOpen, isMinimized, roomSearch]);

  const handleMessageScroll = () => {
    const el = messageContainerRef.current;
    if (!el) return;
    const distFromBottom = el.scrollHeight - el.scrollTop - el.clientHeight;
    const nearBottom = distFromBottom < 110;
    isNearBottomRef.current = nearBottom;
    if (nearBottom) {
      setShowScrollBottomBtn(false);
      setPendingNewCount(0);
    } else if (distFromBottom > 240) {
      setShowScrollBottomBtn(true);
    }
  };

  const scrollToBottom = () => {
    isNearBottomRef.current = true;
    setShowScrollBottomBtn(false);
    setPendingNewCount(0);
    messagesEndRef.current?.scrollIntoView({
      behavior: 'smooth',
      block: 'end',
    });
  };

  const handleLoadOlder = async () => {
    if (!activeRoomId || loadingOlder || activeMessages.length === 0) return;
    const oldestId = activeMessages[0].id;
    const container = messageContainerRef.current;
    const prevScrollHeight = container?.scrollHeight || 0;

    setLoadingOlder(true);
    try {
      const page = await chatApi.messages(activeRoomId, {
        beforeId: oldestId,
        size: 30,
      });
      const older = page?.messages || [];
      skipAutoScrollRef.current = true;
      setMessagesByRoom((prev) => {
        const existing = prev[activeRoomId] || [];
        const existingIds = new Set(existing.map((m) => m.id));
        const merged = [...older.filter((m) => !existingIds.has(m.id)), ...existing];
        return { ...prev, [activeRoomId]: merged };
      });
      setHasMoreByRoom((prev) => ({
        ...prev,
        [activeRoomId]: Boolean(page?.hasMore),
      }));

      requestAnimationFrame(() => {
        if (container) {
          container.scrollTop = container.scrollHeight - prevScrollHeight;
        }
      });
    } catch {
      setErrorBanner('Không thể tải thêm tin nhắn cũ');
    } finally {
      setLoadingOlder(false);
    }
  };

  const handleFilesSelected = (fileList) => {
    const picked = Array.from(fileList || []);
    if (picked.length === 0) return;
    setErrorBanner('');

    const nextFiles = [...pendingFiles];
    for (const file of picked) {
      if (nextFiles.length >= CHAT_MAX_ATTACHMENTS) {
        setErrorBanner(`Chỉ được đính kèm tối đa ${CHAT_MAX_ATTACHMENTS} tệp mỗi tin nhắn`);
        break;
      }
      const err = validateChatUploadFile(file);
      if (err) {
        setErrorBanner(err);
        continue;
      }
      nextFiles.push(file);
    }
    setPendingFiles(nextFiles);
  };

  const handleDraftChange = (val) => {
    setDraftText(val);
    if (!activeRoom || activeRoom.roomType === 'DIRECT') {
      setMentionQuery(null);
      return;
    }
    const match = val.match(/(?:^|\s)@([A-Za-z0-9_.-]{0,30})$/);
    if (match) {
      setMentionQuery(match[1].toLowerCase());
    } else {
      setMentionQuery(null);
    }
  };

  const mentionCandidates = useMemo(() => {
    if (mentionQuery === null || !activeRoomId) return [];
    const list = roomMembersByRoom[activeRoomId] || [];
    return list
      .filter(
        (m) =>
          Number(m.userId) !== Number(userId) &&
          ((m.username || '').toLowerCase().includes(mentionQuery) ||
            (m.fullName || '').toLowerCase().includes(mentionQuery)),
      )
      .slice(0, 5);
  }, [mentionQuery, roomMembersByRoom, activeRoomId, userId]);

  const handleInsertMention = (member) => {
    const replaced = draftText.replace(/(?:^|\s)@([A-Za-z0-9_.-]{0,30})$/, (full) => {
      const leadingSpace = full.startsWith(' ') ? ' ' : '';
      return `${leadingSpace}@${member.username} `;
    });
    setDraftText(replaced);
    setMentionQuery(null);
    textareaRef.current?.focus();
  };

  const handleSendMessage = async (e) => {
    e?.preventDefault();
    if (!activeRoomId || sending) return;

    const text = draftText.trim();

    if (editingMessage) {
      if (!text) {
        setErrorBanner('Nội dung tin nhắn không được để trống');
        return;
      }
      setSending(true);
      setErrorBanner('');
      try {
        const updated = await chatApi.editMessage(activeRoomId, editingMessage.id, text);
        skipAutoScrollRef.current = true;
        upsertMessageInRoom(activeRoomId, updated);
        setEditingMessage(null);
        setDraftText('');
      } catch (err) {
        setErrorBanner(err?.response?.data?.message || 'Không thể chỉnh sửa tin nhắn');
      } finally {
        setSending(false);
      }
      return;
    }

    if (!text && pendingFiles.length === 0) return;

    const clientMessageId = generateClientMessageId();
    const replyToMessageId = replyTarget?.id || null;
    isNearBottomRef.current = true;
    setErrorBanner('');
    setMentionQuery(null);

    // Send text-only via STOMP when connected, with optimistic UI + REST fallback if echo stalls
    if (pendingFiles.length === 0 && socketRef.current?.connected) {
      const sentOk = socketRef.current.sendMessage(activeRoomId, {
        content: text,
        replyToMessageId,
        clientMessageId,
      });
      if (sentOk) {
        const optimisticMsg = {
          id: null,
          roomId: activeRoomId,
          senderUserId: userId,
          senderUsername: user?.username,
          senderName: user?.fullName,
          senderAvatarUrl: user?.avatarUrl,
          senderRoles: user?.roles || [],
          messageType: 'TEXT',
          content: text,
          recalled: false,
          edited: false,
          clientMessageId,
          createdAt: new Date().toISOString(),
          replyTo: replyTarget
            ? {
                id: replyTarget.id,
                senderUserId: replyTarget.senderUserId,
                senderName: replyTarget.senderName,
                content: replyTarget.content,
              }
            : null,
          attachments: [],
          pinned: false,
          readCount: 0,
          deliveryStatus: 'SENDING',
        };
        upsertMessageInRoom(activeRoomId, optimisticMsg);
        setDraftText('');
        setReplyTarget(null);

        const timer = setTimeout(async () => {
          stompPendingTimersRef.current.delete(clientMessageId);
          try {
            const created = await chatApi.sendMessage(activeRoomId, {
              content: text,
              replyToMessageId,
              clientMessageId,
            });
            if (created) upsertMessageInRoom(activeRoomId, created);
          } catch (err) {
            setMessagesByRoom((prev) => ({
              ...prev,
              [activeRoomId]: (prev[activeRoomId] || []).filter(
                (m) => m.clientMessageId !== clientMessageId || m.id !== null,
              ),
            }));
            setErrorBanner(err?.response?.data?.message || 'Gửi tin nhắn thất bại');
          }
        }, 4000);
        stompPendingTimersRef.current.set(clientMessageId, timer);
        return;
      }
    }

    setSending(true);
    try {
      let created;
      if (pendingFiles.length > 0) {
        created = await chatApi.sendMultipartMessage(activeRoomId, {
          content: text || null,
          replyToMessageId,
          clientMessageId,
          files: pendingFiles,
        });
      } else {
        created = await chatApi.sendMessage(activeRoomId, {
          content: text,
          replyToMessageId,
          clientMessageId,
        });
      }

      if (created) {
        upsertMessageInRoom(activeRoomId, created);
        setRooms((prev) =>
          prev.map((r) =>
            Number(r.id) === Number(activeRoomId)
              ? {
                  ...r,
                  unreadCount: 0,
                  lastMessageId: created.id,
                  lastMessageSenderName: created.senderName,
                  lastMessagePreview: `${created.senderName}: ${created.content || '[Tệp đính kèm]'}`,
                  lastMessageAt: created.createdAt,
                }
              : r,
          ),
        );
      }

      setDraftText('');
      setPendingFiles([]);
      setReplyTarget(null);
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Gửi tin nhắn thất bại. Vui lòng thử lại.');
    } finally {
      setSending(false);
    }
  };

  const handleRecall = async (messageId) => {
    if (!activeRoomId) return;
    try {
      const updated = await chatApi.recallMessage(activeRoomId, messageId);
      skipAutoScrollRef.current = true;
      upsertMessageInRoom(activeRoomId, updated);
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể thu hồi tin nhắn');
    }
  };

  const handleDeleteMessage = async (messageId) => {
    if (!activeRoomId) return;
    try {
      await chatApi.deleteMessage(activeRoomId, messageId);
      skipAutoScrollRef.current = true;
      setMessagesByRoom((prev) => ({
        ...prev,
        [activeRoomId]: (prev[activeRoomId] || []).filter(
          (m) => Number(m.id) !== Number(messageId),
        ),
      }));
      loadRooms();
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể xóa tin nhắn');
    }
  };

  const handleTogglePin = async (msg) => {
    if (!activeRoomId) return;
    try {
      if (msg.pinned) {
        await chatApi.unpinMessage(activeRoomId, msg.id);
      } else {
        await chatApi.pinMessage(activeRoomId, msg.id);
      }
      const pins = await chatApi.pinnedMessages(activeRoomId);
      setPinnedByRoom((prev) => ({ ...prev, [activeRoomId]: pins || [] }));
      skipAutoScrollRef.current = true;
      setMessagesByRoom((prev) => ({
        ...prev,
        [activeRoomId]: (prev[activeRoomId] || []).map((m) =>
          Number(m.id) === Number(msg.id) ? { ...m, pinned: !msg.pinned } : m,
        ),
      }));
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể cập nhật ghim tin nhắn');
    }
  };

  const handleToggleMuteRoom = async (room) => {
    if (!room) return;
    try {
      const updated = await chatApi.muteRoom(room.id, !room.muted);
      setRooms((prev) => prev.map((r) => (Number(r.id) === Number(room.id) ? updated : r)));
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể cập nhật thông báo nhóm');
    }
  };

  const handleMarkRoomUnread = async (room) => {
    if (!room) return;
    try {
      const res = await chatApi.markUnread(room.id);
      const count = Number(res?.unreadCount ?? 1);
      setRooms((prev) =>
        prev.map((r) =>
          Number(r.id) === Number(room.id) ? { ...r, unreadCount: Math.max(count, 1) } : r,
        ),
      );
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể đánh dấu chưa đọc');
    }
  };

  const handleStartDirectFromSearch = async (targetUserId) => {
    try {
      const room = await chatApi.createDirect(targetUserId);
      setRooms((prev) => {
        const exists = prev.some((r) => Number(r.id) === Number(room.id));
        return exists ? prev : [room, ...prev];
      });
      setActiveRoomId(room.id);
      setMobileShowMessages(true);
      setRoomSearch('');
    } catch (err) {
      setErrorBanner(err?.response?.data?.message || 'Không thể mở hội thoại riêng');
    }
  };

  const handleDragStart = (e) => {
    if (isMaximized || typeof window === 'undefined' || window.innerWidth < 640) {
      return;
    }
    if (e.target.closest('button, input, textarea, a')) {
      return;
    }
    const panelWidth = Math.min(DEFAULT_PANEL_WIDTH, window.innerWidth - 24);
    const panelHeight = Math.min(DEFAULT_PANEL_HEIGHT, window.innerHeight - 24);
    const currentLeft = panelPos?.left ?? window.innerWidth - panelWidth - 20;
    const currentTop = panelPos?.top ?? window.innerHeight - panelHeight - 20;

    dragStateRef.current = {
      startX: e.clientX,
      startY: e.clientY,
      originLeft: currentLeft,
      originTop: currentTop,
      panelWidth,
      panelHeight,
    };

    const onMouseMove = (moveEvent) => {
      const ds = dragStateRef.current;
      if (!ds) return;
      const dx = moveEvent.clientX - ds.startX;
      const dy = moveEvent.clientY - ds.startY;
      const maxLeft = Math.max(8, window.innerWidth - ds.panelWidth - 8);
      const maxTop = Math.max(8, window.innerHeight - ds.panelHeight - 8);
      setPanelPos({
        left: Math.min(Math.max(8, ds.originLeft + dx), maxLeft),
        top: Math.min(Math.max(8, ds.originTop + dy), maxTop),
      });
    };

    const onMouseUp = () => {
      dragStateRef.current = null;
      window.removeEventListener('mousemove', onMouseMove);
      window.removeEventListener('mouseup', onMouseUp);
    };

    window.addEventListener('mousemove', onMouseMove);
    window.addEventListener('mouseup', onMouseUp);
  };

  const filteredRooms = useMemo(
    () => filterChatRooms(rooms, { filter: roomFilter, search: roomSearch }),
    [rooms, roomFilter, roomSearch],
  );

  const groupedRooms = useMemo(() => {
    const core = [];
    const conversations = [];
    const floors = [];
    const seenIds = new Set();
    filteredRooms.forEach((r) => {
      if (!r || seenIds.has(Number(r.id))) return;
      seenIds.add(Number(r.id));
      const cat = getRoomGroupCategory(r.roomType);
      if (cat === 'CORE') core.push(r);
      else if (cat === 'FLOOR') floors.push(r);
      else conversations.push(r);
    });
    floors.sort((a, b) => Number(a.floorNumber || 0) - Number(b.floorNumber || 0));
    return { core, conversations, floors };
  }, [filteredRooms]);

  const shouldShowFloorsExpanded =
    floorsExpanded ||
    roomFilter === 'FLOOR' ||
    Boolean(roomSearch.trim()) ||
    groupedRooms.floors.length <= 2;

  if (!isAuthenticated || !userId) {
    return null;
  }

  const isNative = isNativePlatform();

  const desktopFloatingStyle =
    !isMaximized && panelPos && isDesktopViewport
      ? {
          left: `${panelPos.left}px`,
          top: `${panelPos.top}px`,
          right: 'auto',
          bottom: 'auto',
        }
      : undefined;

  const composerDisabledReason = activeRoom?.blockedByMe
    ? 'Bạn đã chặn người dùng này. Bỏ chặn trong phần thành viên để tiếp tục nhắn tin.'
    : activeRoom?.blockedByOther
      ? 'Bạn không thể gửi tin nhắn vì người nhận đã chặn cuộc trò chuyện này.'
      : activeRoom?.restricted
        ? `Bạn đang bị hạn chế gửi tin nhắn${activeRoom.restrictedReason ? `: ${activeRoom.restrictedReason}` : ''}.`
        : null;

  return {
    activeMessages,
    activePinned,
    activeRoom,
    activeRoomId,
    composerDisabledReason,
    createModalOpen,
    desktopFloatingStyle,
    draftText,
    editingMessage,
    errorBanner,
    fileInputRef,
    filteredRooms,
    groupedRooms,
    handleDeleteMessage,
    handleDraftChange,
    handleDragStart,
    handleFilesSelected,
    handleInsertMention,
    handleLoadOlder,
    handleMarkRoomUnread,
    handleMessageScroll,
    handleRecall,
    handleSendMessage,
    handleStartDirectFromSearch,
    handleToggleMuteRoom,
    handleTogglePin,
    hasMoreByRoom,
    imageInputRef,
    isAuthenticated,
    isDesktopViewport,
    isMaximized,
    isMinimized,
    isNative,
    isOpen,
    loadRooms,
    loadingMessages,
    loadingOlder,
    loadingRooms,
    membersModalOpen,
    mentionCandidates,
    messageContainerRef,
    messagesEndRef,
    mobileShowMessages,
    networkOnline,
    pendingFilePreviews,
    pendingFiles,
    pendingNewCount,
    replyTarget,
    roomFilter,
    roomSearch,
    rooms,
    scrollToBottom,
    sending,
    setActiveRoomId,
    setCreateModalOpen,
    setDraftText,
    setEditingMessage,
    setErrorBanner,
    setFloorsExpanded,
    setIsMaximized,
    setIsMinimized,
    setIsOpen,
    setMembersModalOpen,
    setMobileShowMessages,
    setPendingFiles,
    setReplyTarget,
    setRoomFilter,
    setRoomSearch,
    setRooms,
    setShowPinnedPanel,
    shouldShowFloorsExpanded,
    showPinnedPanel,
    showScrollBottomBtn,
    socketRef,
    socketStatus,
    textareaRef,
    totalUnreadCount,
    userId,
    userSearchResults,
    windowVisible,
  };
}

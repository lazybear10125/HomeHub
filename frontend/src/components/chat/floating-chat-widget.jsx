import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Bell,
  BellOff,
  ChevronDown,
  ChevronUp,
  GripHorizontal,
  Loader2,
  MailWarning,
  Maximize2,
  MessageCircle,
  MessageSquarePlus,
  Minimize2,
  Minus,
  Pin,
  PinOff,
  RefreshCw,
  Search,
  Users,
  X,
} from 'lucide-react';
import { useAuth } from '../../contexts/auth-context';
import { chatApi } from '../../services/endpoints';
import { ChatSocketManager } from '../../services/chat-socket';
import { isNativePlatform, notificationAdapter } from '../../platform';
import {
  CHAT_FILTER_OPTIONS,
  CHAT_MAX_ATTACHMENTS,
  filterChatRooms,
  generateClientMessageId,
  getInitials,
  getRoomGroupCategory,
  getRoomTypeShortLabel,
  loadChatSessionState,
  saveChatSessionState,
  validateChatUploadFile,
} from '../../utils/chat-helpers';
import { ChatComposer } from './chat-composer';
import { ChatMessageFeed } from './chat-message-feed';
import { CreateConversationModal, RoomMembersModal } from './chat-modals';
import { RoomGroupSection, RoomIcon, RoomListItem } from './chat-room-list';

const DEFAULT_PANEL_WIDTH = 800;
const DEFAULT_PANEL_HEIGHT = 560;

export function FloatingChatWidget() {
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

  return (
    <>
      {/* Launcher button when closed or minimized */}
      {(!isOpen || isMinimized) && (
        <div
          className={
            isNative
              ? 'hh-hide-on-keyboard fixed bottom-[calc(4.75rem+env(safe-area-inset-bottom,0px))] right-4 z-[9000] flex items-center gap-2'
              : 'fixed bottom-5 right-5 z-[9000] flex items-center gap-2'
          }
        >
          {isOpen && isMinimized && activeRoom && (
            <button
              type="button"
              onClick={() => setIsMinimized(false)}
              className="hidden sm:inline-flex items-center gap-2 rounded-full border border-ocean-border/25 bg-white px-3.5 py-2.5 text-xs font-semibold text-ocean-text shadow-lg transition-all hover:bg-ocean-surface"
            >
              <span className="max-w-[140px] truncate">{activeRoom.name}</span>
              {activeRoom.unreadCount > 0 && (
                <span className="flex h-4 min-w-[16px] items-center justify-center rounded-full bg-semantic-danger px-1 text-[10px] font-bold text-white">
                  {activeRoom.unreadCount}
                </span>
              )}
            </button>
          )}
          <button
            type="button"
            onClick={() => {
              setIsOpen(true);
              setIsMinimized(false);
              loadRooms();
            }}
            aria-label="Mở HomeHub Chat"
            title="HomeHub Chat"
            className="relative inline-flex h-12 w-12 items-center justify-center rounded-full bg-ocean-primary text-white shadow-xl transition-all duration-200 hover:scale-[1.05] hover:bg-ocean-primary/95 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ocean-primary focus-visible:ring-offset-2"
          >
            <span className="relative">
              <MessageCircle className="h-5 w-5" />
              <span
                className={`absolute -bottom-0.5 -right-0.5 h-2.5 w-2.5 rounded-full border-2 border-ocean-primary ${
                  networkOnline && socketStatus === 'connected' ? 'bg-emerald-400' : 'bg-green-300'
                }`}
              />
            </span>
            {totalUnreadCount > 0 && (
              <span className="absolute -top-1 -right-1 flex h-5 min-w-[20px] items-center justify-center rounded-full bg-semantic-danger px-1 text-[11px] font-bold text-white shadow-sm">
                {totalUnreadCount > 99 ? '99+' : totalUnreadCount}
              </span>
            )}
          </button>
        </div>
      )}

      {/* Floating Chat Window */}
      {isOpen && !isMinimized && (
        <section
          aria-label="Cửa sổ HomeHub Chat"
          style={desktopFloatingStyle}
          className={`fixed z-[9000] flex flex-col overflow-hidden bg-white shadow-2xl transition-all duration-200 ease-out ${
            windowVisible
              ? 'opacity-100 scale-100 translate-y-0'
              : 'opacity-0 scale-95 translate-y-3'
          } ${
            isNative && !isDesktopViewport
              ? 'inset-0 h-[100dvh] w-screen rounded-none border-0 hh-safe-pb'
              : isMaximized
                ? 'inset-2 sm:inset-5 rounded-2xl border border-ocean-border/20'
                : 'bottom-2 right-2 h-[calc(100dvh-1rem)] w-[calc(100vw-1rem)] rounded-2xl border border-ocean-border/20 sm:bottom-5 sm:right-5 sm:h-[560px] sm:w-[800px] sm:max-h-[calc(100dvh-2.5rem)] sm:max-w-[calc(100vw-2.5rem)]'
          }`}
        >
          {/* Floating Window Header */}
          <header
            onMouseDown={handleDragStart}
            className={`flex shrink-0 items-center justify-between border-b border-ocean-border/15 bg-gradient-to-r from-ocean-primary to-sky-700 px-3.5 text-white select-none ${
              isNative && !isDesktopViewport ? 'hh-safe-pt pb-2.5' : 'py-2.5'
            } ${!isMaximized ? 'sm:cursor-grab sm:active:cursor-grabbing' : ''}`}
          >
            <div className="flex min-w-0 items-center gap-2">
              {!isMaximized && <GripHorizontal className="hidden h-4 w-4 text-white/70 sm:block" />}
              <MessageCircle className="h-4 w-4 shrink-0" />
              <div className="min-w-0">
                <div className="flex items-center gap-2">
                  <h2 className="truncate text-sm font-semibold">HomeHub Chat</h2>

                  {(!networkOnline || socketStatus === 'disconnected') && (
                    <button
                      type="button"
                      onClick={() => socketRef.current?.reconnect()}
                      title="Thử kết nối lại WebSocket"
                      className="inline-flex items-center gap-1 rounded-full bg-white/20 px-2 py-0.5 text-[10px] font-medium hover:bg-white/30"
                    >
                      <RefreshCw className="h-2.5 w-2.5" />
                      <span className="hidden sm:inline">Kết nối lại</span>
                    </button>
                  )}
                </div>
              </div>
            </div>

            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={() => setCreateModalOpen(true)}
                title="Tạo nhóm hoặc chat riêng"
                className="inline-flex items-center gap-1 rounded-lg bg-white/15 px-2 py-1 text-xs font-medium text-white hover:bg-white/25"
              >
                <MessageSquarePlus className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">Mới</span>
              </button>
              <button
                type="button"
                onClick={() => setIsMaximized((v) => !v)}
                aria-label={isMaximized ? 'Thu nhỏ kích thước' : 'Phóng to cửa sổ'}
                title={isMaximized ? 'Thu nhỏ kích thước' : 'Phóng to'}
                className="rounded-lg p-1.5 text-white/85 hover:bg-white/15 hover:text-white"
              >
                {isMaximized ? (
                  <Minimize2 className="h-3.5 w-3.5" />
                ) : (
                  <Maximize2 className="h-3.5 w-3.5" />
                )}
              </button>
              <button
                type="button"
                onClick={() => setIsMinimized(true)}
                aria-label="Thu gọn cửa sổ Chat"
                title="Thu gọn"
                className="rounded-lg p-1.5 text-white/85 hover:bg-white/15 hover:text-white"
              >
                <Minus className="h-3.5 w-3.5" />
              </button>
              <button
                type="button"
                onClick={() => {
                  setIsOpen(false);
                  setIsMinimized(false);
                }}
                aria-label="Đóng cửa sổ Chat"
                title="Đóng"
                className="rounded-lg p-1.5 text-white/85 hover:bg-white/15 hover:text-white"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          </header>

          {!networkOnline && (
            <div className="flex shrink-0 items-center justify-between border-b border-amber-200 bg-amber-50 px-3 py-1 text-[11px] text-amber-800">
              <span>Thiết bị đang mất kết nối mạng. Tin nhắn sẽ đồng bộ lại khi có mạng.</span>
            </div>
          )}

          {/* Main Split Body */}
          <div className="flex min-h-0 flex-1 overflow-hidden bg-slate-50/60">
            {/* Left Sidebar: Rooms & Filters */}
            <aside
              className={`${
                mobileShowMessages ? 'hidden sm:flex' : 'flex'
              } min-h-0 w-full shrink-0 flex-col border-r border-ocean-border/15 bg-white sm:w-72`}
            >
              <div className="shrink-0 border-b border-ocean-border/10 p-2.5 space-y-2">
                <div className="relative">
                  <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-ocean-text/45" />
                  <input
                    type="text"
                    value={roomSearch}
                    onChange={(e) => setRoomSearch(e.target.value)}
                    placeholder="Tìm nhóm hoặc người dùng..."
                    className="w-full rounded-xl border border-ocean-border/20 bg-ocean-surface/40 pl-8 pr-3 py-1.5 text-xs text-ocean-text placeholder:text-ocean-text/45 focus:border-ocean-primary focus:bg-white focus:outline-none"
                  />
                </div>

                {/* Filter Tabs */}
                <div className="flex flex-wrap gap-1">
                  {CHAT_FILTER_OPTIONS.map((opt) => {
                    const active = roomFilter === opt.key;
                    const unreadBadge =
                      opt.key === 'UNREAD' && totalUnreadCount > 0 ? totalUnreadCount : null;
                    return (
                      <button
                        key={opt.key}
                        type="button"
                        onClick={() => setRoomFilter(opt.key)}
                        className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[10px] font-medium transition-colors ${
                          active
                            ? 'bg-ocean-primary text-white'
                            : 'bg-slate-100 text-ocean-text/70 hover:bg-ocean-surface hover:text-ocean-primary'
                        }`}
                      >
                        <span>{opt.label}</span>
                        {unreadBadge !== null && (
                          <span
                            className={`rounded-full px-1 text-[9px] font-bold ${
                              active ? 'bg-white/25 text-white' : 'bg-semantic-danger text-white'
                            }`}
                          >
                            {unreadBadge > 99 ? '99+' : unreadBadge}
                          </span>
                        )}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div className="min-h-0 flex-1 overflow-y-auto p-2 pb-3 space-y-3">
                {loadingRooms && rooms.length === 0 ? (
                  <div className="flex items-center justify-center py-8 text-xs text-ocean-text/60">
                    <Loader2 className="mr-1.5 h-4 w-4 animate-spin" />
                    Đang tải nhóm chat...
                  </div>
                ) : (
                  <>
                    {groupedRooms.core.length > 0 && (
                      <RoomGroupSection
                        title="Cộng đồng & Nội bộ"
                        rooms={groupedRooms.core}
                        activeRoomId={activeRoomId}
                        onSelect={(id) => {
                          setActiveRoomId(id);
                          setMobileShowMessages(true);
                        }}
                        onMarkUnread={handleMarkRoomUnread}
                      />
                    )}

                    {groupedRooms.conversations.length > 0 && (
                      <RoomGroupSection
                        title="Chat riêng & Nhóm riêng"
                        rooms={groupedRooms.conversations}
                        activeRoomId={activeRoomId}
                        onSelect={(id) => {
                          setActiveRoomId(id);
                          setMobileShowMessages(true);
                        }}
                        onMarkUnread={handleMarkRoomUnread}
                      />
                    )}

                    {groupedRooms.floors.length > 0 && (
                      <div>
                        <button
                          type="button"
                          onClick={() => setFloorsExpanded((v) => !v)}
                          className="mb-1 flex w-full items-center justify-between px-2 py-1 text-[10px] font-semibold uppercase tracking-wider text-ocean-text/55 hover:text-ocean-text"
                        >
                          <span>Nhóm cư dân theo tầng ({groupedRooms.floors.length})</span>
                          {groupedRooms.floors.length > 2 &&
                            (shouldShowFloorsExpanded ? (
                              <ChevronUp className="h-3.5 w-3.5" />
                            ) : (
                              <ChevronDown className="h-3.5 w-3.5" />
                            ))}
                        </button>
                        {shouldShowFloorsExpanded && (
                          <div className="space-y-0.5">
                            {groupedRooms.floors.map((room) => (
                              <RoomListItem
                                key={room.id}
                                room={room}
                                active={Number(room.id) === Number(activeRoomId)}
                                onClick={() => {
                                  setActiveRoomId(room.id);
                                  setMobileShowMessages(true);
                                }}
                                onMarkUnread={handleMarkRoomUnread}
                              />
                            ))}
                          </div>
                        )}
                      </div>
                    )}

                    {roomSearch.trim() && userSearchResults.length > 0 && (
                      <div>
                        <div className="mb-1 px-2 text-[10px] font-semibold uppercase tracking-wider text-ocean-text/55">
                          Nhắn tin nhanh cho người dùng
                        </div>
                        <div className="space-y-0.5">
                          {userSearchResults.slice(0, 6).map((u) => (
                            <button
                              key={u.userId}
                              type="button"
                              onClick={() => handleStartDirectFromSearch(u.userId)}
                              className="flex w-full items-center gap-2 rounded-xl px-2 py-1.5 text-left hover:bg-ocean-surface/70"
                            >
                              <div className="relative flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-ocean-primary/15 text-[10px] font-semibold text-ocean-primary">
                                {getInitials(u.fullName)}
                                <span
                                  className={`absolute -bottom-0.5 -right-0.5 h-2 w-2 rounded-full border border-white ${
                                    u.online ? 'bg-emerald-500' : 'bg-slate-300'
                                  }`}
                                />
                              </div>
                              <div className="min-w-0 flex-1">
                                <div className="truncate text-xs font-medium text-ocean-text">
                                  {u.fullName}
                                </div>
                                <div className="truncate text-[10px] text-ocean-text/55">
                                  @{u.username} • Nhấn để chat 1-1
                                </div>
                              </div>
                            </button>
                          ))}
                        </div>
                      </div>
                    )}

                    {filteredRooms.length === 0 &&
                      (!roomSearch.trim() || userSearchResults.length === 0) && (
                        <div className="py-8 text-center text-xs text-ocean-text/60">
                          Không tìm thấy hội thoại phù hợp
                        </div>
                      )}
                  </>
                )}
              </div>
            </aside>

            {/* Right Pane: Messages */}
            <div
              className={`${
                mobileShowMessages ? 'flex' : 'hidden sm:flex'
              } relative min-h-0 min-w-0 flex-1 flex-col bg-slate-50/40`}
            >
              {activeRoom ? (
                <>
                  {/* Conversation Top Bar */}
                  <div className="flex shrink-0 items-center justify-between border-b border-ocean-border/15 bg-white px-3 py-2">
                    <div className="flex min-w-0 items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setMobileShowMessages(false)}
                        aria-label="Quay lại danh sách nhóm"
                        className="rounded-lg p-1 text-ocean-text/70 hover:bg-ocean-surface sm:hidden"
                      >
                        <ArrowLeft className="h-4 w-4" />
                      </button>
                      <RoomIcon room={activeRoom} />
                      <div className="min-w-0">
                        <div className="flex items-center gap-1.5">
                          <h3 className="truncate text-xs font-semibold text-ocean-text sm:text-sm">
                            {activeRoom.name}
                          </h3>
                          <span className="hidden rounded-full bg-ocean-surface px-1.5 py-0.5 text-[10px] font-medium text-ocean-primary sm:inline">
                            {getRoomTypeShortLabel(activeRoom.roomType)}
                          </span>
                        </div>
                        <p className="truncate text-[11px] text-ocean-text/60">
                          {activeRoom.roomType === 'DIRECT' && activeRoom.otherUser
                            ? `${activeRoom.otherUser.online ? 'Đang trực tuyến' : 'Ngoại tuyến'} • @${activeRoom.otherUser.username}`
                            : activeRoom.description || `${activeRoom.memberCount} thành viên`}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-1">
                      {activePinned.length > 0 && (
                        <button
                          type="button"
                          onClick={() => setShowPinnedPanel((v) => !v)}
                          title="Tin nhắn đã ghim"
                          className="inline-flex items-center gap-1 rounded-lg border border-amber-200 bg-amber-50 px-2 py-1 text-[11px] font-medium text-amber-700 hover:bg-amber-100"
                        >
                          <Pin className="h-3 w-3" />
                          <span>{activePinned.length}</span>
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => handleToggleMuteRoom(activeRoom)}
                        title={activeRoom.muted ? 'Bật thông báo nhóm' : 'Tắt thông báo nhóm'}
                        className={`rounded-lg border px-2 py-1 text-[11px] ${
                          activeRoom.muted
                            ? 'border-slate-200 bg-slate-100 text-slate-500'
                            : 'border-ocean-border/20 bg-white text-ocean-text/75 hover:bg-ocean-surface'
                        }`}
                      >
                        {activeRoom.muted ? (
                          <BellOff className="h-3.5 w-3.5" />
                        ) : (
                          <Bell className="h-3.5 w-3.5" />
                        )}
                      </button>
                      <button
                        type="button"
                        onClick={() => handleMarkRoomUnread(activeRoom)}
                        title="Đánh dấu chưa đọc"
                        className="rounded-lg border border-ocean-border/20 bg-white px-2 py-1 text-[11px] text-ocean-text/75 hover:bg-ocean-surface"
                      >
                        <MailWarning className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => setMembersModalOpen(true)}
                        title="Thành viên & Cài đặt nhóm"
                        className="inline-flex items-center gap-1 rounded-lg border border-ocean-border/20 bg-white px-2 py-1 text-[11px] font-medium text-ocean-text/80 hover:bg-ocean-surface"
                      >
                        <Users className="h-3.5 w-3.5" />
                        <span>{activeRoom.memberCount}</span>
                      </button>
                    </div>
                  </div>

                  {/* Pinned Messages Strip */}
                  {activePinned.length > 0 && (
                    <div className="shrink-0 border-b border-amber-200/70 bg-amber-50/70 px-3 py-1.5">
                      <div className="flex items-center justify-between gap-2">
                        <button
                          type="button"
                          onClick={() => setShowPinnedPanel((v) => !v)}
                          className="flex min-w-0 flex-1 items-center gap-1.5 text-left text-[11px] text-amber-900"
                        >
                          <Pin className="h-3.5 w-3.5 shrink-0 text-amber-600" />
                          <span className="truncate font-medium">
                            Ghim: {activePinned[0]?.message?.senderName}:{' '}
                            {activePinned[0]?.message?.content || '[Tệp đính kèm]'}
                          </span>
                        </button>
                        {activePinned.length > 1 && (
                          <button
                            type="button"
                            onClick={() => setShowPinnedPanel((v) => !v)}
                            className="shrink-0 text-[10px] font-semibold text-amber-700 hover:underline"
                          >
                            {showPinnedPanel ? 'Thu gọn' : `+${activePinned.length - 1} ghim`}
                          </button>
                        )}
                      </div>

                      {showPinnedPanel && (
                        <div className="mt-1.5 max-h-28 space-y-1 overflow-y-auto border-t border-amber-200/60 pt-1.5">
                          {activePinned.map((p) => (
                            <div
                              key={p.id}
                              className="flex items-center justify-between gap-2 rounded-lg bg-white/85 px-2 py-1 text-[11px]"
                            >
                              <div className="min-w-0">
                                <span className="font-semibold text-ocean-text">
                                  {p.message?.senderName}:
                                </span>{' '}
                                <span className="text-ocean-text/80">
                                  {p.message?.content || '[Tệp đính kèm]'}
                                </span>
                              </div>
                              {p.message?.canPin && (
                                <button
                                  type="button"
                                  onClick={() => handleTogglePin(p.message)}
                                  title="Bỏ ghim"
                                  className="shrink-0 text-amber-700 hover:text-red-600"
                                >
                                  <PinOff className="h-3 w-3" />
                                </button>
                              )}
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  )}

                  {errorBanner && (
                    <div className="flex shrink-0 items-center justify-between border-b border-red-200 bg-red-50 px-3 py-1.5 text-xs text-red-700">
                      <span className="truncate">{errorBanner}</span>
                      <button
                        type="button"
                        onClick={() => setErrorBanner('')}
                        className="ml-2 shrink-0 text-red-500 hover:text-red-800"
                      >
                        <X className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  )}

                  {/* Message Feed */}
                  <ChatMessageFeed
                    messageContainerRef={messageContainerRef}
                    handleMessageScroll={handleMessageScroll}
                    hasMoreByRoom={hasMoreByRoom}
                    activeRoomId={activeRoomId}
                    handleLoadOlder={handleLoadOlder}
                    loadingOlder={loadingOlder}
                    loadingMessages={loadingMessages}
                    activeMessages={activeMessages}
                    activeRoom={activeRoom}
                    userId={userId}
                    setReplyTarget={setReplyTarget}
                    setEditingMessage={setEditingMessage}
                    setDraftText={setDraftText}
                    textareaRef={textareaRef}
                    handleTogglePin={handleTogglePin}
                    handleRecall={handleRecall}
                    handleDeleteMessage={handleDeleteMessage}
                    messagesEndRef={messagesEndRef}
                    showScrollBottomBtn={showScrollBottomBtn}
                    pendingNewCount={pendingNewCount}
                    scrollToBottom={scrollToBottom}
                  />
                  <ChatComposer
                    mentionCandidates={mentionCandidates}
                    handleInsertMention={handleInsertMention}
                    composerDisabledReason={composerDisabledReason}
                    replyTarget={replyTarget}
                    setReplyTarget={setReplyTarget}
                    editingMessage={editingMessage}
                    setEditingMessage={setEditingMessage}
                    setDraftText={setDraftText}
                    pendingFiles={pendingFiles}
                    setPendingFiles={setPendingFiles}
                    pendingFilePreviews={pendingFilePreviews}
                    handleSendMessage={handleSendMessage}
                    fileInputRef={fileInputRef}
                    imageInputRef={imageInputRef}
                    handleFilesSelected={handleFilesSelected}
                    setErrorBanner={setErrorBanner}
                    textareaRef={textareaRef}
                    draftText={draftText}
                    handleDraftChange={handleDraftChange}
                    activeRoom={activeRoom}
                    sending={sending}
                  />
                </>
              ) : (
                <div className="flex flex-1 flex-col items-center justify-center p-6 text-center">
                  <MessageCircle className="mb-2 h-10 w-10 text-ocean-primary/30" />
                  <p className="text-sm font-medium text-ocean-text">Chọn một hội thoại</p>
                  <p className="mt-1 text-xs text-ocean-text/60">
                    Trao đổi nhanh cùng cộng đồng cư dân, tầng của bạn hoặc Ban quản lý.
                  </p>
                  <button
                    type="button"
                    onClick={() => setMobileShowMessages(false)}
                    className="mt-4 inline-flex items-center gap-1.5 rounded-lg border border-ocean-border/20 bg-white px-3 py-1.5 text-xs font-medium text-ocean-primary hover:bg-ocean-surface sm:hidden"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    Danh sách hội thoại
                  </button>
                </div>
              )}
            </div>
          </div>
        </section>
      )}
      <CreateConversationModal
        open={createModalOpen}
        onClose={() => setCreateModalOpen(false)}
        onRoomCreated={(room) => {
          if (!room) return;
          setRooms((prev) => {
            const exists = prev.some((r) => Number(r.id) === Number(room.id));
            return exists ? prev : [room, ...prev];
          });
          setActiveRoomId(room.id);
          setMobileShowMessages(true);
        }}
      />
      <RoomMembersModal
        open={membersModalOpen}
        room={activeRoom}
        currentUserId={userId}
        onClose={() => setMembersModalOpen(false)}
        onMembersChanged={() => loadRooms()}
        onRoomUpdated={(updatedRoom) => {
          if (!updatedRoom) return;
          setRooms((prev) =>
            prev.map((r) => (Number(r.id) === Number(updatedRoom.id) ? updatedRoom : r)),
          );
        }}
        onLeftRoom={(leftRoomId) => {
          setRooms((prev) => prev.filter((r) => Number(r.id) !== Number(leftRoomId)));
          if (Number(activeRoomId) === Number(leftRoomId)) {
            setActiveRoomId(null);
            setMobileShowMessages(false);
          }
        }}
      />
    </>
  );
}

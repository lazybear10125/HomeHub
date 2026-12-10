import { Client } from '@stomp/stompjs';
import {
  getAccessToken,
  getChatWebSocketUrl,
  isAccessTokenExpiringSoon,
  refreshAccessToken,
} from './api';

export class ChatSocketManager {
  constructor({ onStatusChange, onRoomEvent, onUserEvent, onPresenceEvent, onError }) {
    this.onStatusChange = onStatusChange;
    this.onRoomEvent = onRoomEvent;
    this.onUserEvent = onUserEvent;
    this.onPresenceEvent = onPresenceEvent;
    this.onError = onError;
    this.client = null;
    this.activeRoomId = null;
    this.roomSub = null;
    this.userSub = null;
    this.errSub = null;
    this.presenceSub = null;
    this.connected = false;
  }

  connect() {
    if (this.client?.active) {
      return;
    }

    const token = getAccessToken();
    if (!token) {
      this.onStatusChange?.('disconnected');
      return;
    }

    this.onStatusChange?.('connecting');

    const client = new Client({
      brokerURL: getChatWebSocketUrl(),
      reconnectDelay: 4000,
      heartbeatIncoming: 15000,
      heartbeatOutgoing: 15000,
      beforeConnect: async () => {
        let latestToken = getAccessToken();
        if (!latestToken || isAccessTokenExpiringSoon(latestToken, 20)) {
          const refreshed = await refreshAccessToken();
          if (refreshed) {
            latestToken = refreshed;
          }
        }
        client.connectHeaders = latestToken
          ? { Authorization: `Bearer ${latestToken}` }
          : {};
      },
      onConnect: () => {
        this.connected = true;
        this.onStatusChange?.('connected');
        this.#subscribePersonalQueues();
        this.#subscribePresence();
        if (this.activeRoomId) {
          this.#subscribeRoom(this.activeRoomId);
        }
      },
      onDisconnect: () => {
        this.connected = false;
        this.onStatusChange?.('disconnected');
      },
      onWebSocketClose: () => {
        this.connected = false;
        if (client.active) {
          this.onStatusChange?.('reconnecting');
        }
      },
      onStompError: (frame) => {
        const msg = frame?.headers?.message || 'Lỗi kết nối realtime Chat';
        this.onError?.(msg);
      },
    });

    this.client = client;
    client.activate();
  }

  reconnect() {
    const currentRoom = this.activeRoomId;
    this.disconnect();
    this.activeRoomId = currentRoom;
    this.connect();
  }

  disconnect() {
    this.connected = false;
    this.activeRoomId = null;
    this.#clearSubscriptions();
    if (this.client) {
      const c = this.client;
      this.client = null;
      c.deactivate();
    }
    this.onStatusChange?.('disconnected');
  }

  setActiveRoom(roomId) {
    const normalized = roomId ? Number(roomId) : null;
    if (this.activeRoomId === normalized && this.roomSub) {
      return;
    }
    this.activeRoomId = normalized;
    if (this.connected && this.client?.connected) {
      this.#subscribeRoom(normalized);
    }
  }

  sendMessage(roomId, payload) {
    if (!this.client?.connected || !this.connected) {
      return false;
    }
    try {
      this.client.publish({
        destination: `/app/chat/rooms/${roomId}/send`,
        body: JSON.stringify(payload),
      });
      return true;
    } catch {
      return false;
    }
  }

  sendReadReceipt(roomId, lastReadMessageId) {
    if (!this.client?.connected || !this.connected || !roomId) {
      return false;
    }
    try {
      this.client.publish({
        destination: `/app/chat/rooms/${roomId}/read`,
        body: JSON.stringify({ lastReadMessageId }),
      });
      return true;
    } catch {
      return false;
    }
  }

  #subscribePersonalQueues() {
    if (!this.client?.connected) return;
    if (this.userSub) {
      this.userSub.unsubscribe();
      this.userSub = null;
    }
    if (this.errSub) {
      this.errSub.unsubscribe();
      this.errSub = null;
    }
    this.userSub = this.client.subscribe('/user/queue/chat', (msg) => {
      try {
        const data = JSON.parse(msg.body);
        this.onUserEvent?.(data);
      } catch {
        // Ignore malformed frame
      }
    });
    this.errSub = this.client.subscribe('/user/queue/chat.errors', (msg) => {
      try {
        const data = JSON.parse(msg.body);
        if (data?.error) {
          this.onError?.(data.error);
        }
      } catch {
        // Ignore malformed frame
      }
    });
  }

  #subscribePresence() {
    if (!this.client?.connected) return;
    if (this.presenceSub) {
      this.presenceSub.unsubscribe();
      this.presenceSub = null;
    }
    this.presenceSub = this.client.subscribe('/topic/chat.presence', (msg) => {
      try {
        const data = JSON.parse(msg.body);
        this.onPresenceEvent?.(data);
      } catch {
        // Ignore malformed frame
      }
    });
  }

  #subscribeRoom(roomId) {
    if (this.roomSub) {
      this.roomSub.unsubscribe();
      this.roomSub = null;
    }
    if (!roomId || !this.client?.connected) {
      return;
    }
    this.roomSub = this.client.subscribe(`/topic/chat.room.${roomId}`, (msg) => {
      try {
        const data = JSON.parse(msg.body);
        this.onRoomEvent?.(data);
      } catch {
        // Ignore malformed frame
      }
    });
  }

  #clearSubscriptions() {
    [this.roomSub, this.userSub, this.errSub, this.presenceSub].forEach((sub) => {
      if (sub) {
        try {
          sub.unsubscribe();
        } catch {
          // Ignore
        }
      }
    });
    this.roomSub = null;
    this.userSub = null;
    this.errSub = null;
    this.presenceSub = null;
  }
}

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
import { CHAT_FILTER_OPTIONS, getInitials, getRoomTypeShortLabel } from '../../utils/chat-helpers';
import { ChatComposer } from './chat-composer';
import { ChatMessageFeed } from './chat-message-feed';
import { CreateConversationModal, RoomMembersModal } from './chat-modals';
import { RoomGroupSection, RoomIcon, RoomListItem } from './chat-room-list';
import { useFloatingChat } from './use-floating-chat';

export function FloatingChatWidget() {
  const {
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
  } = useFloatingChat();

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

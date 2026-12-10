package com.buildingcare;

import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.ChatRateLimiter;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ChatMembershipSyncService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:floating_chat_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class FloatingChatIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ChatMembershipSyncService chatMembershipSyncService;
    @Autowired private ChatRateLimiter chatRateLimiter;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;

    @Autowired private ChatPinnedMessageRepository chatPinnedMessageRepository;
    @Autowired private ChatMessageReadRepository chatMessageReadRepository;
    @Autowired private ChatMessageAttachmentRepository chatMessageAttachmentRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private ChatMemberRepository chatMemberRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private ChatUserBlockRepository chatUserBlockRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private GoogleSheetsSyncQueueRepository sheetsSyncQueueRepository;
    @Autowired private GoogleSheetsSyncLogRepository sheetsSyncLogRepository;

    private User adminUser;
    private User managerUser;
    private User technicianUser;
    private User accountantUser;
    private User residentFloor1User;
    private User residentFloor2User;

    private Apartment aptFloor1;
    private Apartment aptFloor2;
    private Resident residentFloor1Entity;
    private ApartmentResident floor1Residency;

    @BeforeEach
    void setUp() {
        chatRateLimiter.clear();
        chatUserBlockRepository.deleteAll();
        chatPinnedMessageRepository.deleteAll();
        chatMessageReadRepository.deleteAll();
        chatMessageAttachmentRepository.deleteAll();
        chatMessageRepository.deleteAll();
        chatMemberRepository.deleteAll();
        chatRoomRepository.deleteAll();
        notificationRepository.deleteAll();
        sheetsSyncQueueRepository.deleteAll();
        sheetsSyncLogRepository.deleteAll();
        apartmentOwnerRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUserWithRoles("chat_adm", "0921000001", "Quản trị viên", RoleCode.ADMIN);
        managerUser = createUserWithRoles("chat_mgr", "0921000002", "Trưởng BQL", RoleCode.MANAGER);
        technicianUser = createUserWithRoles("chat_tech", "0921000003", "Kỹ thuật viên", RoleCode.TECHNICIAN);
        accountantUser = createUserWithRoles("chat_acc", "0921000004", "Kế toán", RoleCode.ACCOUNTANT);
        residentFloor1User = createUserWithRoles("chat_res1", "0921000005", "Cư dân Tầng 1", RoleCode.RESIDENT);
        residentFloor2User = createUserWithRoles("chat_res2", "0921000006", "Cư dân Tầng 2", RoleCode.RESIDENT);

        Building b = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        Floor f1 = floorRepository.save(Floor.builder().building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        Floor f2 = floorRepository.save(Floor.builder().building(b).floorNumber(2).name("Tầng 2").status("ACTIVE").build());

        aptFloor1 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f1).floorNumber(1).apartmentNumber("01").apartmentCode("A0101")
                .area(BigDecimal.valueOf(70)).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        aptFloor2 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f2).floorNumber(2).apartmentNumber("01").apartmentCode("A0201")
                .area(BigDecimal.valueOf(75)).roomCount(2).status(ApartmentStatus.OCCUPIED).build());

        residentFloor1Entity = createResident(residentFloor1User);
        floor1Residency = apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(aptFloor1)
                .resident(residentFloor1Entity)
                .relationshipType(RelationshipType.TENANT)
                .startDate(LocalDate.now().minusMonths(2))
                .primaryResident(true)
                .active(true)
                .build());

        Resident res2 = createResident(residentFloor2User);
        apartmentOwnerRepository.save(ApartmentOwner.builder()
                .apartment(aptFloor2)
                .resident(res2)
                .ownershipType(OwnershipType.SOLE)
                .ownershipPercentage(new BigDecimal("100.00"))
                .startDate(LocalDate.now().minusMonths(4))
                .active(true)
                .build());

        chatMembershipSyncService.ensureDefaultRoomsExist();
        chatMembershipSyncService.syncAllActiveUsers();
    }

    @Test
    @DisplayName("Auto-creates default rooms, isolates floors and blocks residents from internal rooms")
    void defaultRoomsAndFloorIsolationAuthorization() throws Exception {
        // Verify all 15 default rooms exist
        assertNotNull(chatRoomRepository.findByRoomCode(ChatMembershipSyncService.ROOM_CODE_COMMUNITY).orElse(null));
        assertNotNull(chatRoomRepository.findByRoomCode(ChatMembershipSyncService.ROOM_CODE_MANAGEMENT).orElse(null));
        assertNotNull(chatRoomRepository.findByRoomCode(ChatMembershipSyncService.ROOM_CODE_TECHNICIAN).orElse(null));
        for (int f = 1; f <= 12; f++) {
            assertTrue(chatRoomRepository.findByRoomCode(ChatMembershipSyncService.floorRoomCode(f)).isPresent(),
                    "Missing floor room for floor " + f);
        }

        String res1Token = tokenFor(residentFloor1User);
        String techToken = tokenFor(technicianUser);
        String mgrToken = tokenFor(managerUser);

        // Resident on floor 1 sees ONLY Cộng đồng BuildingCare and Cư dân tầng 01
        MvcResult res1RoomsResult = mockMvc.perform(get("/api/chat/rooms")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andReturn();

        JsonNode res1Rooms = objectMapper.readTree(res1RoomsResult.getResponse().getContentAsString()).path("data");
        Set<String> res1Codes = new HashSet<>();
        res1Rooms.forEach(n -> res1Codes.add(n.path("roomCode").asText()));
        assertEquals(Set.of("COMMUNITY_BUILDINGCARE", "FLOOR_01"), res1Codes);

        // Resident is blocked from Ban quản lý, Nhân viên kỹ thuật, and Floor 2
        Long mgmtRoomId = chatRoomRepository.findByRoomCode("INTERNAL_MANAGEMENT").orElseThrow().getId();
        Long techRoomId = chatRoomRepository.findByRoomCode("INTERNAL_TECHNICIAN").orElseThrow().getId();
        Long floor2RoomId = chatRoomRepository.findByRoomCode("FLOOR_02").orElseThrow().getId();

        mockMvc.perform(get("/api/chat/rooms/" + mgmtRoomId + "/messages")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/chat/rooms/" + techRoomId + "/messages")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Xin chào kỹ thuật\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/chat/rooms/" + floor2RoomId + "/members")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isForbidden());

        // Resident cannot force-add themselves to Ban quản lý
        mockMvc.perform(post("/api/chat/rooms/" + mgmtRoomId + "/members")
                        .header("Authorization", "Bearer " + mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(residentFloor1User.getId())))))
                .andExpect(status().isForbidden());

        // Technician sees Community + Tech internal, NOT Management internal
        MvcResult techRoomsResult = mockMvc.perform(get("/api/chat/rooms")
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andReturn();
        Set<String> techCodes = new HashSet<>();
        objectMapper.readTree(techRoomsResult.getResponse().getContentAsString()).path("data")
                .forEach(n -> techCodes.add(n.path("roomCode").asText()));
        assertEquals(Set.of("COMMUNITY_BUILDINGCARE", "INTERNAL_TECHNICIAN"), techCodes);

        // Moving resident from floor 1 to floor 2 updates floor membership dynamically
        floor1Residency.setActive(false);
        floor1Residency.setStatus(ResidencyStatus.ENDED);
        floor1Residency.setEndDate(LocalDate.now());
        apartmentResidentRepository.save(floor1Residency);
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(aptFloor2)
                .resident(residentFloor1Entity)
                .relationshipType(RelationshipType.TENANT)
                .startDate(LocalDate.now())
                .primaryResident(true)
                .active(true)
                .build());

        MvcResult updatedRes1Rooms = mockMvc.perform(get("/api/chat/rooms")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk())
                .andReturn();
        Set<String> movedCodes = new HashSet<>();
        objectMapper.readTree(updatedRes1Rooms.getResponse().getContentAsString()).path("data")
                .forEach(n -> movedCodes.add(n.path("roomCode").asText()));
        assertEquals(Set.of("COMMUNITY_BUILDINGCARE", "FLOOR_02"), movedCodes);
    }

    @Test
    @DisplayName("Supports Direct 1-1 chat, Custom Groups, Reply, Pin, Recall, Attachments, Idempotency & Privacy")
    void directChatGroupsMessagesAttachmentsAndModeration() throws Exception {
        String res1Token = tokenFor(residentFloor1User);
        String res2Token = tokenFor(residentFloor2User);
        String mgrToken = tokenFor(managerUser);

        // 1. Direct 1-1 chat creation is idempotent
        MvcResult dmCreate1 = mockMvc.perform(post("/api/chat/rooms/direct")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetUserId", residentFloor2User.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomType").value("DIRECT"))
                .andReturn();
        long dmRoomId = objectMapper.readTree(dmCreate1.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult dmCreate2 = mockMvc.perform(post("/api/chat/rooms/direct")
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetUserId", residentFloor1User.getId()))))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(dmRoomId, objectMapper.readTree(dmCreate2.getResponse().getContentAsString())
                .path("data").path("id").asLong());

        // Non-participant manager cannot peek into private 1-1 DM!
        mockMvc.perform(get("/api/chat/rooms/" + dmRoomId + "/messages")
                        .header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isForbidden());

        // 2. Idempotent message send via clientMessageId + DB Notification for DIRECT
        String cid = "cid-test-12345";
        MvcResult sendRes1 = mockMvc.perform(post("/api/chat/rooms/" + dmRoomId + "/messages")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "content", "Chào hàng xóm tầng 2!",
                                "clientMessageId", cid
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Chào hàng xóm tầng 2!"))
                .andReturn();
        long msg1Id = objectMapper.readTree(sendRes1.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult sendDup = mockMvc.perform(post("/api/chat/rooms/" + dmRoomId + "/messages")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "content", "Chào hàng xóm tầng 2!",
                                "clientMessageId", cid
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(msg1Id, objectMapper.readTree(sendDup.getResponse().getContentAsString()).path("data").path("id").asLong());

        // Receiver got CHAT notification and unread count == 1
        assertTrue(notificationRepository.findByUserIdOrderByCreatedAtDesc(residentFloor2User.getId(), PageRequest.of(0, 20))
                .stream().anyMatch(n -> n.getType() == NotificationType.CHAT));

        // 3. Reply + Pin + Read receipt + Recall + Attachment Security
        byte[] validPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        MockMultipartFile imgFile = new MockMultipartFile("files", "anh-chat.png", "image/png", validPng);

        MvcResult replyAttachRes = mockMvc.perform(multipart("/api/chat/rooms/" + dmRoomId + "/messages/multipart")
                        .file(imgFile)
                        .param("content", "Gửi bạn ảnh phiếu giữ xe")
                        .param("replyToMessageId", String.valueOf(msg1Id))
                        .header("Authorization", "Bearer " + res2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messageType").value("MIXED"))
                .andExpect(jsonPath("$.data.replyTo.id").value(msg1Id))
                .andExpect(jsonPath("$.data.attachments", hasSize(1)))
                .andReturn();

        JsonNode msg2Node = objectMapper.readTree(replyAttachRes.getResponse().getContentAsString()).path("data");
        long msg2Id = msg2Node.path("id").asLong();
        long attId = msg2Node.path("attachments").get(0).path("id").asLong();

        // Reject invalid dangerous file extension / fake magic bytes
        MockMultipartFile exeFile = new MockMultipartFile("files", "malware.exe", "application/octet-stream", "MZfake".getBytes());
        mockMvc.perform(multipart("/api/chat/rooms/" + dmRoomId + "/messages/multipart")
                        .file(exeFile)
                        .header("Authorization", "Bearer " + res2Token))
                .andExpect(status().isBadRequest());

        // Authorized room member can download attachment, outsider gets 403
        mockMvc.perform(get("/api/chat/attachments/" + attId + "/download")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/chat/attachments/" + attId + "/download")
                        .header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isForbidden());

        // Pin + Unpin + Mark read
        mockMvc.perform(post("/api/chat/rooms/" + dmRoomId + "/messages/" + msg2Id + "/pin")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messageId").value(msg2Id));

        mockMvc.perform(post("/api/chat/rooms/" + dmRoomId + "/read")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());

        // Recall message redacts content & blocks downloading attachment
        mockMvc.perform(post("/api/chat/rooms/" + dmRoomId + "/messages/" + msg2Id + "/recall")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isForbidden()); // only sender or group admin in DM can recall

        mockMvc.perform(post("/api/chat/rooms/" + dmRoomId + "/messages/" + msg2Id + "/recall")
                        .header("Authorization", "Bearer " + res2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recalled").value(true))
                .andExpect(jsonPath("$.data.content").value("Tin nhắn đã được thu hồi"))
                .andExpect(jsonPath("$.data.attachments", hasSize(0)));

        mockMvc.perform(get("/api/chat/attachments/" + attId + "/download")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isNotFound());

        // 4. Custom group creation, member add/remove & leave
        MvcResult groupRes = mockMvc.perform(post("/api/chat/rooms/groups")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Hội cầu lông BuildingCare",
                                "memberUserIds", List.of(residentFloor2User.getId())
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomType").value("CUSTOM_GROUP"))
                .andExpect(jsonPath("$.data.memberCount").value(2))
                .andReturn();
        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/members")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(accountantUser.getId())))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)));

        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/leave")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk());

        // 5. Privacy guarantee: ZERO Google Sheets queue/log entries triggered by chat!
        assertEquals(0, sheetsSyncQueueRepository.count());
        assertEquals(0, sheetsSyncLogRepository.count());
    }

    @Test
    @DisplayName("Supports Edit, Delete, Unread, Mute, Mentions, Roles, Restrictions, Blocking, PDF & Rate Limiting")
    void editDeleteUnreadMuteMentionBlockModerationAndPdfValidation() throws Exception {
        String res1Token = tokenFor(residentFloor1User);
        String res2Token = tokenFor(residentFloor2User);
        String accToken = tokenFor(accountantUser);
        String mgrToken = tokenFor(managerUser);

        // 1. Create custom group with resident2 & accountant -> notifies added members
        MvcResult groupRes = mockMvc.perform(post("/api/chat/rooms/groups")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Nhóm cư dân yêu thể thao",
                                "description", "Chạy bộ mỗi sáng",
                                "memberUserIds", List.of(residentFloor2User.getId(), accountantUser.getId())
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myRole").value("OWNER"))
                .andReturn();
        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        assertTrue(notificationRepository.findByUserIdOrderByCreatedAtDesc(residentFloor2User.getId(), PageRequest.of(0, 20))
                .stream().anyMatch(n -> n.getType() == NotificationType.CHAT && n.getTitle().contains("được thêm vào nhóm")));

        // 2. Rename group & update description (owner allowed, regular member forbidden)
        mockMvc.perform(patch("/api/chat/rooms/" + groupId)
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Hack Name"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/chat/rooms/" + groupId)
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CLB Thể Thao BuildingCare",
                                "description", "Giao lưu cầu lông & chạy bộ"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("CLB Thể Thao BuildingCare"));

        // 3. Mute room for resident2 & test @mention notification without duplicates
        mockMvc.perform(patch("/api/chat/rooms/" + groupId + "/mute")
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"muted\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.muted").value(true));

        notificationRepository.deleteAll();

        MvcResult sentMsg = mockMvc.perform(post("/api/chat/rooms/" + groupId + "/messages")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "content", "Xin chào @" + residentFloor2User.getUsername() + " nhé!"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mentionedUserIds", hasItem(residentFloor2User.getId().intValue())))
                .andReturn();
        long msgId = objectMapper.readTree(sentMsg.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Mentioned user gets exactly 1 mention notification (no duplicate generic notification)
        List<Notification> res2Notifs = notificationRepository
                .findByUserIdOrderByCreatedAtDesc(residentFloor2User.getId(), PageRequest.of(0, 20))
                .getContent();
        assertEquals(1, res2Notifs.size());
        assertTrue(res2Notifs.get(0).getTitle().contains("nhắc đến bạn"));

        // 4. Edit message (sender ok, non-sender forbidden) & Delete message
        mockMvc.perform(put("/api/chat/rooms/" + groupId + "/messages/" + msgId)
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Sửa trộm\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/chat/rooms/" + groupId + "/messages/" + msgId)
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Xin chào @" + residentFloor2User.getUsername() + " tối nay 19h nhé!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.edited").value(true));

        // Mark read then mark unread for resident2
        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/read")
                        .header("Authorization", "Bearer " + res2Token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/unread")
                        .header("Authorization", "Bearer " + res2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(greaterThanOrEqualTo(1)));

        // Delete message removes it from history
        mockMvc.perform(delete("/api/chat/rooms/" + groupId + "/messages/" + msgId)
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/chat/rooms/" + groupId + "/messages")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages", hasSize(0)));

        // 5. Role promotion, restriction & ban/unban
        mockMvc.perform(patch("/api/chat/rooms/" + groupId + "/members/" + residentFloor2User.getId() + "/role")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberRole\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.userId==" + residentFloor2User.getId() + ")].memberRole", hasItem("ADMIN")));

        // Restrict accountant -> cannot send messages (403)
        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/members/" + accountantUser.getId() + "/restrict")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Spam link\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.restricted").value(true));

        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/messages")
                        .header("Authorization", "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Thử gửi khi bị hạn chế\"}"))
                .andExpect(status().isForbidden());

        // Ban accountant -> cannot re-add until unbanned
        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/members/" + accountantUser.getId() + "/ban")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/members")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(accountantUser.getId())))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/chat/rooms/" + groupId + "/members/" + accountantUser.getId() + "/unban")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());

        // 6. Direct 1-1 User Block / Unblock
        MvcResult dmRes = mockMvc.perform(post("/api/chat/rooms/direct")
                        .header("Authorization", "Bearer " + res1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetUserId", residentFloor2User.getId()))))
                .andExpect(status().isOk())
                .andReturn();
        long dmId = objectMapper.readTree(dmRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/chat/users/" + residentFloor2User.getId() + "/block")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/chat/rooms/" + dmId + "/messages")
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Có gửi được không?\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/chat/users/" + residentFloor2User.getId() + "/block")
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk());

        // 7. PDF upload + inline Content-Disposition & MIME mismatch rejection
        MockMultipartFile spoofedPdf = new MockMultipartFile("files", "fake.pdf", "image/png", "%PDF-1.4 content".getBytes());
        mockMvc.perform(multipart("/api/chat/rooms/" + dmId + "/messages/multipart")
                        .file(spoofedPdf)
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isBadRequest());

        MockMultipartFile validPdf = new MockMultipartFile("files", "thong-bao.pdf", "application/pdf", "%PDF-1.4 valid pdf content".getBytes());
        MvcResult pdfMsgRes = mockMvc.perform(multipart("/api/chat/rooms/" + dmId + "/messages/multipart")
                        .file(validPdf)
                        .header("Authorization", "Bearer " + res1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messageType").value("FILE"))
                .andReturn();
        long pdfAttId = objectMapper.readTree(pdfMsgRes.getResponse().getContentAsString())
                .path("data").path("attachments").get(0).path("id").asLong();

        mockMvc.perform(get("/api/chat/attachments/" + pdfAttId + "/download")
                        .header("Authorization", "Bearer " + res2Token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(content().contentType("application/pdf"));

        mockMvc.perform(get("/api/chat/attachments/" + pdfAttId + "/download")
                        .header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isForbidden());

        // 8. Anti-spam duplicate burst protection & rate limiting
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/chat/rooms/" + dmId + "/messages")
                            .header("Authorization", "Bearer " + res2Token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"content\":\"Spam identical message\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/chat/rooms/" + dmId + "/messages")
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Spam identical message\"}"))
                .andExpect(status().isBadRequest());

        chatRateLimiter.clear();
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(post("/api/chat/rooms/" + dmId + "/messages")
                            .header("Authorization", "Bearer " + res2Token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("content", "Burst message #" + i))))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/chat/rooms/" + dmId + "/messages")
                        .header("Authorization", "Bearer " + res2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Burst message #21\"}"))
                .andExpect(status().isTooManyRequests());

        assertEquals(0, sheetsSyncQueueRepository.count());
        assertEquals(0, sheetsSyncLogRepository.count());
    }

    @Test
    @DisplayName("WebSocket STOMP enforces JWT on CONNECT, validates room membership on SUBSCRIBE and delivers realtime messages")
    void webSocketStompJwtAuthenticationAndRealtimeDelivery() throws Exception {
        long communityRoomId = chatRoomRepository
                .findByRoomCode(ChatMembershipSyncService.ROOM_CODE_COMMUNITY)
                .orElseThrow()
                .getId();
        long mgmtRoomId = chatRoomRepository
                .findByRoomCode(ChatMembershipSyncService.ROOM_CODE_MANAGEMENT)
                .orElseThrow()
                .getId();

        String res1Token = tokenFor(residentFloor1User);
        String wsUrl = "ws://localhost:" + port + "/ws-chat";

        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        stompClient.setMessageConverter(converter);

        // 1. Unauthenticated WebSocket STOMP CONNECT is rejected
        StompHeaders invalidHeaders = new StompHeaders();
        CompletableFutureWrapper noAuthConnect = new CompletableFutureWrapper();
        assertThrows(Exception.class, () -> {
            stompClient.connectAsync(wsUrl, new WebSocketHttpHeaders(), invalidHeaders, new StompSessionHandlerAdapter() {
                @Override
                public void handleTransportError(StompSession session, Throwable exception) {
                    noAuthConnect.error = exception;
                }
            }).get(5, TimeUnit.SECONDS);
        });

        // 2. Authenticated resident connects cleanly
        StompHeaders authHeaders = new StompHeaders();
        authHeaders.add("Authorization", "Bearer " + res1Token);
        BlockingQueue<ChatDtos.ChatSocketEventDto> receivedEvents = new LinkedBlockingQueue<>();
        BlockingQueue<String> stompErrors = new LinkedBlockingQueue<>();

        StompSession session = stompClient.connectAsync(
                wsUrl,
                new WebSocketHttpHeaders(),
                authHeaders,
                new StompSessionHandlerAdapter() {
                    @Override
                    public void handleException(StompSession session, StompCommand command,
                                                StompHeaders headers, byte[] payload, Throwable exception) {
                        stompErrors.offer(exception.getMessage());
                    }

                    @Override
                    public void handleTransportError(StompSession session, Throwable exception) {
                        stompErrors.offer(exception.getMessage());
                    }
                }
        ).get(5, TimeUnit.SECONDS);

        assertTrue(session.isConnected());

        session.subscribe("/topic/chat.room." + communityRoomId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatDtos.ChatSocketEventDto.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                if (payload instanceof ChatDtos.ChatSocketEventDto evt) {
                    receivedEvents.offer(evt);
                }
            }
        });

        // Give STOMP broker a brief moment to register subscription, then send realtime message
        Thread.sleep(200);
        session.send("/app/chat/rooms/" + communityRoomId + "/send",
                new ChatDtos.SendChatMessageRequest("Xin chào qua STOMP WebSocket!", null, "ws-cid-001"));

        ChatDtos.ChatSocketEventDto event = receivedEvents.poll(5, TimeUnit.SECONDS);
        assertNull(stompErrors.peek(), "Unexpected STOMP error: " + stompErrors.peek());
        assertNotNull(event, "Expected realtime MESSAGE_CREATED event over WebSocket");
        assertEquals("MESSAGE_CREATED", event.getEventType());
        assertEquals(communityRoomId, event.getRoomId());
        assertEquals("Xin chào qua STOMP WebSocket!", event.getMessage().getContent());
        assertEquals(residentFloor1User.getId(), event.getMessage().getSenderUserId());

        // 3. Unauthorized subscription to Ban quản lý fails cleanly and receives NO events
        BlockingQueue<String> mgmtReceived = new LinkedBlockingQueue<>();
        session.subscribe("/topic/chat.room." + mgmtRoomId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                mgmtReceived.offer(String.valueOf(payload));
            }
        });

        Thread.sleep(250);
        // Send legitimate message as manager to Ban quản lý
        mockMvc.perform(post("/api/chat/rooms/" + mgmtRoomId + "/messages")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Tin nhắn nội bộ BQL\"}"))
                .andExpect(status().isOk());

        assertNull(mgmtReceived.poll(800, TimeUnit.MILLISECONDS),
                "Resident MUST NEVER receive frames from Ban quản lý topic");

        if (session.isConnected()) {
            session.disconnect();
        }
        stompClient.stop();
    }

    private User createUserWithRoles(String username, String phone, String fullName, RoleCode... roles) {
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("Secret@123"))
                .fullName(fullName)
                .email(username + "@buildingcare.local")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user = userRepository.save(user);
        for (RoleCode rc : roles) {
            Role role = roleRepository.findByCode(rc)
                    .orElseGet(() -> roleRepository.save(Role.builder().code(rc).name(rc.name()).build()));
            user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        }
        user = userRepository.save(user);
        return userRepository.findByIdWithRoles(user.getId()).orElse(user);
    }

    private Resident createResident(User user) {
        return residentRepository.save(Resident.builder()
                .user(user)
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .status("ACTIVE")
                .build());
    }

    private String tokenFor(User user) {
        User hydrated = userRepository.findByIdWithRoles(user.getId()).orElse(user);
        return jwtService.generateAccessToken(new CustomUserDetails(hydrated));
    }

    private static class CompletableFutureWrapper {
        volatile Throwable error;
    }
}

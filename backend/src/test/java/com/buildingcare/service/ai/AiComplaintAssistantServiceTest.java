package com.buildingcare.service.ai;

import com.buildingcare.config.AiProperties;
import com.buildingcare.dto.ai.AiComplaintDtos;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.ComplaintCategory;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ServiceUnavailableException;
import com.buildingcare.exception.TooManyRequestsException;
import com.buildingcare.repository.ComplaintCategoryRepository;
import com.buildingcare.security.AiChatRateLimiter;
import com.buildingcare.service.BuildingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiComplaintAssistantServiceTest {

    private AiProperties aiProperties;
    private LlmProviderClient llmClient;
    private AiChatRateLimiter rateLimiter;
    private ComplaintCategoryRepository categoryRepository;
    private BuildingService buildingService;
    private AiComplaintAssistantService service;

    @BeforeEach
    void setUp() {
        aiProperties = new AiProperties();
        aiProperties.setEnabled(true);
        aiProperties.setMaxMessageLength(1000);
        aiProperties.setMaxHistoryMessages(20);
        aiProperties.setRateLimitMaxRequests(5);
        aiProperties.setRateLimitWindowSeconds(60);

        llmClient = mock(LlmProviderClient.class);
        when(llmClient.isConfigured()).thenReturn(true);

        rateLimiter = new AiChatRateLimiter(aiProperties);
        categoryRepository = mock(ComplaintCategoryRepository.class);
        buildingService = mock(BuildingService.class);

        when(categoryRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(
                ComplaintCategory.builder().id(1L).code("TECHNICAL").name("Kỹ thuật").description("Thang máy, cửa").active(true).build(),
                ComplaintCategory.builder().id(2L).code("UTILITIES").name("Điện nước").description("Điện, nước").active(true).build()
        ));
        when(buildingService.getMyApartments()).thenReturn(List.of(
                BuildingDtos.ApartmentResponse.builder().id(10L).apartmentCode("A0101").build()
        ));

        service = new AiComplaintAssistantService(
                aiProperties, llmClient, rateLimiter, categoryRepository, buildingService, new ObjectMapper());
    }

    @Test
    void analyzesValidMessageIntoStructuredDraftAndAutoSelectsSingleApartment() {
        when(llmClient.generateStructuredJson(any())).thenReturn("""
                ```json
                {
                  "assistantMessage": "Tôi đã tổng hợp sự cố rò rỉ nước để bạn xem trước.",
                  "title": "Rò rỉ nước dưới bồn rửa",
                  "summary": "Ống xả dưới bồn rửa bếp bị rò rỉ nước ra sàn.",
                  "description": "Nước rò rỉ liên tục dưới bồn rửa chén từ sáng nay.",
                  "categoryCode": "UTILITIES",
                  "prioritySuggestion": "HIGH",
                  "locationText": "Bồn rửa khu vực bếp",
                  "missingInformation": [],
                  "needsFollowUp": false,
                  "safetyWarning": null,
                  "confidence": 0.92
                }
                ```
                """);

        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Bồn rửa bếp nhà tôi bị rò nước từ sáng nay");

        AiComplaintDtos.ChatResponse resp = service.analyzeMessage(100L, req);

        assertTrue(resp.isReadyForReview());
        assertFalse(resp.isNeedsFollowUp());
        assertNull(resp.getSafetyWarning());
        assertEquals(10L, resp.getDraft().getApartmentId());
        assertEquals(2L, resp.getDraft().getCategoryId());
        assertEquals("UTILITIES", resp.getDraft().getCategoryCode());
        assertEquals(ComplaintPriority.HIGH, resp.getDraft().getPrioritySuggestion());
        assertEquals("Bộ phận Điện nước", resp.getDraft().getSuggestedDepartment());
        assertEquals("Rò rỉ nước dưới bồn rửa", resp.getDraft().getTitle());
    }

    @Test
    void normalizesInvalidCategoryAndPriorityAndMarksFollowUp() {
        when(llmClient.generateStructuredJson(any())).thenReturn("""
                {
                  "assistantMessage": "Bạn có thể cho biết rõ hơn sự cố xảy ra ở vị trí nào không?",
                  "title": "Sự cố chung cư",
                  "summary": "Cư dân báo sự cố chưa rõ loại.",
                  "description": "Có vấn đề cần kiểm tra",
                  "categoryCode": "NON_EXISTENT_CAT",
                  "prioritySuggestion": "SUPER_URGENT",
                  "locationText": null,
                  "missingInformation": ["Vị trí cụ thể"],
                  "needsFollowUp": false,
                  "confidence": 1.7
                }
                """);

        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Có vấn đề cần kiểm tra");

        AiComplaintDtos.ChatResponse resp = service.analyzeMessage(100L, req);

        assertFalse(resp.isReadyForReview());
        assertTrue(resp.isNeedsFollowUp());
        assertNull(resp.getDraft().getCategoryId());
        assertNull(resp.getDraft().getCategoryCode());
        assertNull(resp.getDraft().getPrioritySuggestion());
        assertEquals(1.0, resp.getDraft().getConfidence());
        assertTrue(resp.getMissingInformation().stream().anyMatch(m -> m.toLowerCase().contains("danh mục")));
    }

    @Test
    void triggersSafetyWarningOnEmergencyKeywordsEvenIfModelOmitsIt() {
        when(llmClient.generateStructuredJson(any())).thenReturn("""
                {
                  "assistantMessage": "Vui lòng xử lý khẩn cấp ngay.",
                  "title": "Nghi ngờ rò rỉ khí gas",
                  "summary": "Cư dân ngửi thấy mùi gas nồng nặc ở hành lang.",
                  "description": "Có mùi gas nồng nặc ở hành lang tầng 3.",
                  "categoryCode": "TECHNICAL",
                  "prioritySuggestion": "URGENT",
                  "locationText": "Hành lang tầng 3",
                  "missingInformation": [],
                  "needsFollowUp": false,
                  "safetyWarning": null,
                  "confidence": 0.95
                }
                """);

        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Hành lang tầng 3 có mùi gas rất nồng");

        AiComplaintDtos.ChatResponse resp = service.analyzeMessage(100L, req);

        assertNotNull(resp.getSafetyWarning());
        assertTrue(resp.getSafetyWarning().contains("114"));
    }

    @Test
    void throwsServiceUnavailableOnMalformedJson() {
        when(llmClient.generateStructuredJson(any())).thenReturn("not-valid-json");

        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Đèn hành lang bị tắt");

        assertThrows(ServiceUnavailableException.class, () -> service.analyzeMessage(100L, req));
    }

    @Test
    void rejectsUnauthorizedApartmentAndRateLimitAndTooLongMessage() {
        doThrow(new ForbiddenException("Không có quyền"))
                .when(buildingService).requireResidentApartmentAccess(100L, 999L);

        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Bóng đèn cháy");
        AiComplaintDtos.DraftStateDto draft = new AiComplaintDtos.DraftStateDto();
        draft.setApartmentId(999L);
        req.setCurrentDraft(draft);

        assertThrows(ForbiddenException.class, () -> service.analyzeMessage(100L, req));

        AiComplaintDtos.ChatRequest longReq = new AiComplaintDtos.ChatRequest();
        longReq.setMessage("a".repeat(1001));
        assertThrows(BusinessException.class, () -> service.analyzeMessage(100L, longReq));

        when(llmClient.generateStructuredJson(any())).thenReturn("""
                {"assistantMessage":"OK","missingInformation":[],"needsFollowUp":true}
                """);
        AiComplaintDtos.ChatRequest okReq = new AiComplaintDtos.ChatRequest();
        okReq.setMessage("Đèn hỏng");
        for (int i = 0; i < 5; i++) {
            service.analyzeMessage(200L, okReq);
        }
        assertThrows(TooManyRequestsException.class, () -> service.analyzeMessage(200L, okReq));
    }

    @Test
    void normalizesConversationTurnsAndStripsUnsafeHtmlAndUrlsFromModelOutput() {
        when(llmClient.generateStructuredJson(any())).thenReturn("""
                {
                  "assistantMessage": "Tôi đã ghi nhận <script>alert(1)</script> chi tiết tại https://evil.example/phish để bạn xem.",
                  "title": "Hỏng đèn <b>hành lang</b>",
                  "summary": "Đèn hành lang không sáng https://evil.example",
                  "description": "Đèn hành lang tầng 2 không bật được.",
                  "categoryCode": "UTILITIES",
                  "prioritySuggestion": "MEDIUM",
                  "locationText": "Hành lang tầng 2",
                  "missingInformation": [],
                  "needsFollowUp": false
                }
                """);

        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Đèn tầng 2 hỏng");
        req.setHistory(List.of(
                new AiComplaintDtos.ChatMessageDto("assistant", "Lời chào đầu"),
                new AiComplaintDtos.ChatMessageDto("user", "Tin 1"),
                new AiComplaintDtos.ChatMessageDto("user", "Tin 2")
        ));

        AiComplaintDtos.ChatResponse resp = service.analyzeMessage(100L, req);

        assertFalse(resp.getAssistantMessage().contains("<script>"));
        assertFalse(resp.getAssistantMessage().contains("https://"));
        assertEquals("Hỏng đèn hành lang", resp.getDraft().getTitle());
        assertFalse(resp.getDraft().getAiSummary().contains("https://"));

        ArgumentCaptor<LlmProviderClient.LlmPrompt> promptCaptor =
                ArgumentCaptor.forClass(LlmProviderClient.LlmPrompt.class);
        verify(llmClient).generateStructuredJson(promptCaptor.capture());
        List<LlmProviderClient.LlmTurn> turns = promptCaptor.getValue().turns();
        assertEquals(1, turns.size());
        assertEquals("user", turns.get(0).role());
        assertTrue(turns.get(0).text().contains("Tin 1"));
        assertTrue(turns.get(0).text().contains("Tin 2"));
        assertTrue(turns.get(0).text().contains("Đèn tầng 2 hỏng"));
    }

    @Test
    void doesNotFalseTriggerFireWarningOnWaterFlowPhrasesButDetectsRealFire() {
        when(llmClient.generateStructuredJson(any())).thenReturn("""
                {
                  "assistantMessage": "Tôi đã ghi nhận sự cố rò rỉ nước.",
                  "title": "Rò rỉ nước bồn rửa",
                  "summary": "Nước chảy liên tục dưới bồn rửa.",
                  "description": "Ở dưới bồn rửa nhà bếp, nước chảy liên tục ra sàn.",
                  "categoryCode": "UTILITIES",
                  "prioritySuggestion": "HIGH",
                  "locationText": "Nhà bếp",
                  "missingInformation": [],
                  "needsFollowUp": false,
                  "safetyWarning": null,
                  "confidence": 0.9
                }
                """);

        AiComplaintDtos.ChatRequest waterReq = new AiComplaintDtos.ChatRequest();
        waterReq.setMessage("Ở dưới bồn rửa nhà bếp, nước chảy liên tục");
        AiComplaintDtos.ChatResponse waterResp = service.analyzeMessage(100L, waterReq);
        assertNull(waterResp.getSafetyWarning());

        AiComplaintDtos.ChatRequest fireReq = new AiComplaintDtos.ChatRequest();
        fireReq.setMessage("Tủ điện tầng 2 đang bốc khói và có cháy");
        AiComplaintDtos.ChatResponse fireResp = service.analyzeMessage(101L, fireReq);
        assertNotNull(fireResp.getSafetyWarning());
        assertTrue(fireResp.getSafetyWarning().contains("114"));
    }

    @Test
    void rejectsModelResponseIfSanitizedAssistantMessageBecomesEmpty() {
        when(llmClient.generateStructuredJson(any())).thenReturn("""
                {"assistantMessage":"<script>alert(1)</script>","missingInformation":[],"needsFollowUp":true}
                """);
        AiComplaintDtos.ChatRequest req = new AiComplaintDtos.ChatRequest();
        req.setMessage("Đèn hỏng");

        assertThrows(ServiceUnavailableException.class, () -> service.analyzeMessage(100L, req));
    }
}

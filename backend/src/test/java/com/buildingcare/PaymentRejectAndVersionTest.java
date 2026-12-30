package com.buildingcare;

import com.buildingcare.config.DemoDataSeeder;
import com.buildingcare.entity.Payment;
import com.buildingcare.entity.enums.PaymentStatus;
import com.buildingcare.repository.PaymentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:payment_reject_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentRejectAndVersionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DemoDataSeeder demoDataSeeder;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;

    private String loginAsAccountant() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"accountant\",\"password\":\"1\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    @Test
    void seededPendingPaymentsHaveNonNullVersionAndSupportRejectAndConfirmAfterBackfill() throws Exception {
        demoDataSeeder.seedIfNeeded("1");
        String token = loginAsAccountant();

        List<Payment> pendingList = paymentRepository.findAll().stream()
                .filter(p -> p.getStatus() == PaymentStatus.PENDING)
                .toList();
        assertThat(pendingList).hasSizeGreaterThanOrEqualTo(2);
        assertThat(pendingList).allSatisfy(p -> assertThat(p.getVersion()).isNotNull());

        Payment first = pendingList.get(0);
        Payment second = pendingList.get(1);

        // Simulate legacy NULL version row and apply V15 backfill SQL
        jdbcTemplate.update("UPDATE payments SET version = NULL WHERE id = ?", first.getId());
        jdbcTemplate.update("UPDATE payments SET version = 0 WHERE version IS NULL");

        mockMvc.perform(post("/api/payments/{id}/reject", first.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Sai mã giao dịch\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/payments/{id}/confirm", second.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}

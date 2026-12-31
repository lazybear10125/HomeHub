package com.buildingcare;

import com.buildingcare.config.DataInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:register_username_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RegisterUsernameValidationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DataInitializer dataInitializer;

    @Test
    void registerRejectsUsernameContainingAtSign() throws Exception {
        dataInitializer.run();
        String uid = UUID.randomUUID().toString().substring(0, 6);
        String body = """
                {
                  "username": "user@domain",
                  "fullName": "Nguyễn Văn Test",
                  "email": "reg_%s@test.local",
                  "phone": "0912345%s",
                  "password": "Password@123",
                  "confirmPassword": "Password@123"
                }
                """.formatted(uid, Math.abs(uid.hashCode() % 900) + 100);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("@")));
    }

    @Test
    void registerRejectsCaseInsensitiveDuplicateUsernameAndAllowsUniqueUsername() throws Exception {
        dataInitializer.run();
        String uid = UUID.randomUUID().toString().substring(0, 6);
        String phoneSuffix = String.valueOf(Math.abs(uid.hashCode() % 900) + 100);

        // "admin" already exists from DataInitializer; "Admin" must be rejected as duplicate
        String duplicateBody = """
                {
                  "username": "Admin",
                  "fullName": "Nguyễn Văn Trùng",
                  "email": "dup_%s@test.local",
                  "phone": "0912346%s",
                  "password": "Password@123",
                  "confirmPassword": "Password@123"
                }
                """.formatted(uid, phoneSuffix);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Tên đăng nhập")));

        String validBody = """
                {
                  "username": "newuser_%s",
                  "fullName": "Nguyễn Văn Hợp Lệ",
                  "email": "ok_%s@test.local",
                  "phone": "0912347%s",
                  "password": "Password@123",
                  "confirmPassword": "Password@123"
                }
                """.formatted(uid, uid, phoneSuffix);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("newuser_" + uid));
    }
}

package com.buildingcare;

import com.buildingcare.service.ResidencyVerificationService;
import com.buildingcare.service.ScheduledOperationsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.lang.reflect.Method;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p13_tz_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "app.jobs.internal-secret=TestInternalJobSecretForP13!"
})
class P13TimezoneAndCronHardeningTest {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("JVM default timezone is Asia/Ho_Chi_Minh and all cron schedules declare Asia/Ho_Chi_Minh zone")
    void timezoneAndCronAnnotationsUseAsiaHoChiMinh() {
        assertEquals("Asia/Ho_Chi_Minh", TimeZone.getDefault().getID());

        for (Class<?> cls : new Class<?>[]{ScheduledOperationsService.class, ResidencyVerificationService.class}) {
            for (Method method : cls.getDeclaredMethods()) {
                Scheduled scheduled = method.getAnnotation(Scheduled.class);
                if (scheduled != null && !scheduled.cron().isBlank()) {
                    assertEquals("Asia/Ho_Chi_Minh", scheduled.zone(),
                            "Expected Asia/Ho_Chi_Minh zone on " + cls.getSimpleName() + "." + method.getName());
                }
            }
        }
    }

    @Test
    @DisplayName("Internal job trigger endpoint requires valid secret/ADMIN and runs idempotently")
    void internalJobEndpointAuthAndIdempotency() throws Exception {
        mockMvc.perform(post("/api/internal/jobs/run"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/internal/jobs/run")
                        .header("X-Job-Secret", "wrong-secret"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/internal/jobs/run")
                        .header("X-Job-Secret", "TestInternalJobSecretForP13!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.executed").value(true))
                .andExpect(jsonPath("$.data.timezone").value("Asia/Ho_Chi_Minh"));

        // Second call same day is idempotent (skipped)
        mockMvc.perform(post("/api/internal/jobs/run")
                        .header("X-Job-Secret", "TestInternalJobSecretForP13!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.executed").value(false))
                .andExpect(jsonPath("$.data.skipped").value(true));

        // Force run executes even on same day
        mockMvc.perform(post("/api/internal/jobs/run?force=true")
                        .header("X-Job-Secret", "TestInternalJobSecretForP13!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.executed").value(true));
    }
}

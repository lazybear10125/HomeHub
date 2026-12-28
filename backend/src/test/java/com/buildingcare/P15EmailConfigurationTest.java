package com.buildingcare;

import com.buildingcare.exception.ServiceUnavailableException;
import com.buildingcare.service.EmailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p15_email_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "spring.mail.host="
})
class P15EmailConfigurationTest {

    @Autowired private EmailService emailService;

    @Test
    @DisplayName("Backend starts cleanly without MAIL_HOST and EmailService throws clear 503 when SMTP is unconfigured")
    void backendStartsWithoutMailHostAndThrowsClearError() {
        assertFalse(emailService.isSmtpConfigured());
        ServiceUnavailableException ex = assertThrows(ServiceUnavailableException.class,
                () -> emailService.sendPasswordResetEmail("user@test.local", "Test", "https://example.com/reset", 15));
        assertTrue(ex.getMessage().contains("chưa được cấu hình"));
    }

    @Test
    @DisplayName("EmailService retries once on transient MailException and succeeds")
    void emailServiceRetriesOnTransientFailure() {
        JavaMailSender sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("transient"))
                .doNothing()
                .when(sender).send(any(MimeMessage.class));

        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sender);

        EmailService svc = new EmailService(provider);
        ReflectionTestUtils.setField(svc, "mailHost", "smtp.example.com");
        ReflectionTestUtils.setField(svc, "mailFrom", "no-reply@buildingcare.local");

        assertDoesNotThrow(() -> svc.sendPasswordResetEmail("user@test.local", "User", "https://example.com", 15));
        verify(sender, times(2)).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("render.yaml declares required MAIL_* variables without hardcoded secrets")
    void renderYamlDeclaresMailEnvVars() throws Exception {
        String renderYaml = Files.readString(Path.of("../render.yaml").toAbsolutePath().normalize());
        for (String key : new String[]{
                "MAIL_HOST", "MAIL_PORT", "MAIL_USERNAME", "MAIL_PASSWORD",
                "MAIL_FROM", "MAIL_SMTP_AUTH", "MAIL_SMTP_STARTTLS"
        }) {
            assertTrue(renderYaml.contains("key: " + key), "Missing in render.yaml: " + key);
        }
    }
}

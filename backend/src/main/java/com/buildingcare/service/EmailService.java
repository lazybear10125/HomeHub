package com.buildingcare.service;

import com.buildingcare.exception.ServiceUnavailableException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from:no-reply@buildingcare.local}")
    private String mailFrom;

    public boolean isSmtpConfigured() {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        return sender != null && mailHost != null && !mailHost.isBlank();
    }

    public void ensureSmtpConfigured() {
        if (!isSmtpConfigured()) {
            throw new ServiceUnavailableException(
                    "Dịch vụ gửi email chưa được cấu hình trên máy chủ. Vui lòng liên hệ quản trị viên");
        }
    }

    public void sendPasswordResetEmail(String toEmail, String fullName, String resetLink, long expirationMinutes) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null || mailHost == null || mailHost.isBlank()) {
            throw new ServiceUnavailableException(
                    "Dịch vụ gửi email chưa được cấu hình trên máy chủ. Vui lòng liên hệ quản trị viên");
        }

        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                MimeMessage message = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                helper.setFrom(mailFrom);
                helper.setTo(toEmail);
                helper.setSubject("[BuildingCare] Yêu cầu đặt lại mật khẩu");
                helper.setText(buildPasswordResetHtml(fullName, resetLink, expirationMinutes), true);
                sender.send(message);
                return;
            } catch (MailException ex) {
                if (attempt < maxAttempts) {
                    log.warn("Transient failure sending password reset email (attempt {}/{}): {}",
                            attempt, maxAttempts, ex.getClass().getSimpleName());
                    continue;
                }
                log.error("Failed to send password reset email after {} attempts: {}",
                        maxAttempts, ex.getClass().getSimpleName());
                throw new ServiceUnavailableException(
                        "Không thể gửi email đặt lại mật khẩu lúc này. Vui lòng thử lại sau");
            } catch (MessagingException ex) {
                log.error("Failed to compose password reset email: {}", ex.getClass().getSimpleName());
                throw new ServiceUnavailableException(
                        "Không thể gửi email đặt lại mật khẩu lúc này. Vui lòng thử lại sau");
            }
        }
    }

    private String buildPasswordResetHtml(String fullName, String resetLink, long expirationMinutes) {
        String safeName = HtmlUtils.htmlEscape(fullName != null ? fullName : "Cư dân");
        String safeLink = HtmlUtils.htmlEscape(resetLink);
        return """
                <div style="font-family:Inter,Arial,sans-serif;background:#f0fbfd;padding:24px;color:#0d1117;">
                  <div style="max-width:520px;margin:0 auto;background:#ffffff;border:1px solid #d4f3f8;border-radius:12px;padding:28px;">
                    <h2 style="margin:0 0 12px;color:#164e63;font-size:20px;">Đặt lại mật khẩu BuildingCare</h2>
                    <p style="margin:0 0 14px;font-size:14px;line-height:1.6;">Xin chào <strong>%s</strong>,</p>
                    <p style="margin:0 0 20px;font-size:14px;line-height:1.6;">
                      Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn. Nhấn vào nút bên dưới để tạo mật khẩu mới (liên kết có hiệu lực trong <strong>%d phút</strong>):
                    </p>
                    <p style="margin:0 0 22px;text-align:center;">
                      <a href="%s" style="display:inline-block;background:#007d9c;color:#ffffff;text-decoration:none;font-weight:600;font-size:14px;padding:12px 24px;border-radius:8px;">
                        Đặt lại mật khẩu
                      </a>
                    </p>
                    <p style="margin:0 0 10px;font-size:12px;color:#475569;line-height:1.5;">
                      Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này. Mật khẩu hiện tại của bạn sẽ không thay đổi.
                    </p>
                  </div>
                </div>
                """.formatted(safeName, expirationMinutes, safeLink);
    }
}

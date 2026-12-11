package duka.calpectechnologies.co.ke.service;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:noreply@calpexduka.com}")
    private String fromEmail;

    @Value("${app.name:Calpex Duka}")
    private String appName;

    @Async
    public void sendStaffWelcomeEmail(String toEmail, String staffName, String tempPassword, String tenantName) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("Welcome to " + appName + " - " + tenantName);
            message.setText(buildWelcomeEmailBody(staffName, toEmail, tempPassword, tenantName));
            
            mailSender.send(message);
            log.info("Welcome email sent successfully to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send welcome email to: {}. Error: {}", toEmail, e.getMessage());
            // Don't throw - email failure shouldn't block user creation
        }
    }

    @Async
    public void sendEmailWithAttachment(String toEmail, String subject, String body,
                                        byte[] attachment, String attachmentFilename) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(body);
            helper.addAttachment(attachmentFilename, new ByteArrayResource(attachment));

            mailSender.send(message);
            log.info("Email with attachment sent successfully to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send email with attachment to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    private String buildWelcomeEmailBody(String staffName, String email, String tempPassword, String tenantName) {
        return String.format("""
            Hello %s,
            
            Welcome to %s! You have been added as a staff member at %s.
            
            Your login credentials:
            Email: %s
            Temporary Password: %s
            
            IMPORTANT: You will be required to change your password on first login,
            before you can do anything else.
            
            Log in with either the mobile app or the web console. Your business owner
            can share the web address if you do not have it.
            
            If you did not expect this email, please contact your manager.
            
            Best regards,
            The %s Team
            """, 
            staffName, appName, tenantName, email, tempPassword, appName);
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String userName, String resetToken) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject(appName + " - Password Reset Request");
            message.setText(buildPasswordResetEmailBody(userName, resetToken));
            
            mailSender.send(message);
            log.info("Password reset email sent to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send password reset email to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    private String buildPasswordResetEmailBody(String userName, String resetToken) {
        return String.format("""
            Hello %s,
            
            We received a request to reset your password.
            
            Your password reset code: %s
            
            This code will expire in 1 hour.
            
            If you did not request this reset, please ignore this email.
            
            Best regards,
            The %s Team
            """,
            userName, resetToken, appName);
    }
}

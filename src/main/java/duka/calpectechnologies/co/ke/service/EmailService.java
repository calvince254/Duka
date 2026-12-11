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
    public void sendVerificationEmail(String toEmail, String ownerName, String businessName,
                                      String verificationLink) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("Verify your email - " + appName);
            helper.setText(buildVerificationEmailBody(ownerName, businessName, verificationLink), true);

            mailSender.send(message);
            log.info("Verification email sent to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send verification email to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    private String buildVerificationEmailBody(String ownerName, String businessName, String verificationLink) {
        return """
            <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:24px;color:#2b2b2b;">
              <h2 style="margin:0 0 4px;font-size:20px;">Welcome to %s</h2>
              <p style="margin:0 0 18px;color:#6b6b6b;font-size:14px;">One last step for <b>%s</b></p>
              <p style="font-size:15px;line-height:1.6;">Hello %s,</p>
              <p style="font-size:15px;line-height:1.6;">
                Your business account has been created. Click the button below to verify your email
                address and activate your account.
              </p>
              <p style="text-align:center;margin:28px 0;">
                <a href="%s"
                   style="background:#c99a2e;color:#ffffff;text-decoration:none;padding:13px 34px;
                          border-radius:8px;font-size:15px;font-weight:bold;display:inline-block;">
                  Verify my email
                </a>
              </p>
              <p style="font-size:13px;color:#6b6b6b;line-height:1.6;">
                If the button does not work, copy this link into your browser:<br>
                <a href="%s" style="color:#c99a2e;word-break:break-all;">%s</a>
              </p>
              <p style="font-size:13px;color:#6b6b6b;line-height:1.6;">
                If you did not create this account, you can safely ignore this email.
              </p>
              <p style="font-size:13px;color:#9a9a9a;margin-top:28px;">The %s Team</p>
            </div>
            """.formatted(appName, businessName, ownerName, verificationLink, verificationLink,
                verificationLink, appName);
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String userName, String resetToken,
                                       String resetLink) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("Reset your password - " + appName);
            helper.setText(buildPasswordResetEmailBody(userName, resetToken, resetLink), true);

            mailSender.send(message);
            log.info("Password reset email sent to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send password reset email to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    private String buildPasswordResetEmailBody(String userName, String resetToken, String resetLink) {
        return """
            <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;padding:24px;color:#2b2b2b;">
              <h2 style="margin:0 0 4px;font-size:20px;">Reset your password</h2>
              <p style="margin:0 0 18px;color:#6b6b6b;font-size:14px;">%s</p>
              <p style="font-size:15px;line-height:1.6;">Hello %s,</p>
              <p style="font-size:15px;line-height:1.6;">
                We received a request to reset the password for your account. Click the button
                below to choose a new password.
              </p>
              <p style="text-align:center;margin:28px 0;">
                <a href="%s"
                   style="background:#c99a2e;color:#ffffff;text-decoration:none;padding:13px 34px;
                          border-radius:8px;font-size:15px;font-weight:bold;display:inline-block;">
                  Reset my password
                </a>
              </p>
              <p style="font-size:13px;color:#6b6b6b;line-height:1.6;">
                If the button does not work, copy this link into your browser:<br>
                <a href="%s" style="color:#c99a2e;word-break:break-all;">%s</a>
              </p>
              <p style="font-size:14px;line-height:1.6;margin-top:24px;">
                Your reset code is:
              </p>
              <p style="font-family:Consolas,monospace;font-size:16px;font-weight:bold;
                        letter-spacing:1px;background:#f5f2ea;border-radius:8px;padding:12px 16px;
                        word-break:break-all;">%s</p>
              <p style="font-size:13px;color:#6b6b6b;line-height:1.6;">
                You can enter this code on the reset page if the link does not open.
                The code expires in 1 hour and can be used only once.
              </p>
              <p style="font-size:13px;color:#6b6b6b;line-height:1.6;">
                If you did not request a password reset, you can safely ignore this email.
              </p>
              <p style="font-size:13px;color:#9a9a9a;margin-top:28px;">The %s Team</p>
            </div>
            """.formatted(appName, userName, resetLink, resetLink, resetLink, resetToken, appName);
    }
}

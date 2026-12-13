package duka.calpectechnologies.co.ke.service;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:noreply@calpexduka.com}")
    private String fromEmail;

    @Value("${app.name:Calpex Duka}")
    private String appName;

    @Value("${app.frontend.base-url:http://localhost:4200}")
    private String frontendBaseUrl;

    @Value("${app.support.email:calpextechnologies@gmail.com}")
    private String supportEmail;

    public boolean sendStaffWelcomeEmail(String toEmail, String staffName, String tempPassword, String tenantName) {
        try {
            sendHtml(toEmail, "Welcome to " + appName + " - " + tenantName,
                    buildStaffWelcomeEmailBody(staffName, toEmail, tempPassword, tenantName));
            log.info("Welcome email sent successfully to: {}", toEmail);
            return true;
        } catch (Exception e) {
            log.error("Failed to send welcome email to: {}. Error: {}", toEmail, e.getMessage());
            return false;
        }
    }

    public boolean sendTenantOwnerWelcomeEmail(String toEmail, String ownerName, String tempPassword,
                                               String tenantName) {
        try {
            sendHtml(toEmail, "Your business account is ready - " + appName,
                    buildOwnerWelcomeEmailBody(ownerName, toEmail, tempPassword, tenantName));
            log.info("Tenant owner welcome email sent successfully to: {}", toEmail);
            return true;
        } catch (Exception e) {
            log.error("Failed to send tenant owner welcome email to: {}. Error: {}", toEmail, e.getMessage());
            return false;
        }
    }

    @Async
    public void sendVerificationEmail(String toEmail, String ownerName, String businessName,
                                      String verificationLink) {
        try {
            sendHtml(toEmail, "Verify your email - " + appName,
                    buildVerificationEmailBody(ownerName, businessName, verificationLink));
            log.info("Verification email sent to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send verification email to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String userName, String resetToken,
                                       String resetLink) {
        try {
            sendHtml(toEmail, "Reset your password - " + appName,
                    buildPasswordResetEmailBody(userName, resetToken, resetLink));
            log.info("Password reset email sent to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send password reset email to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    @Async
    public void sendReceiptEmail(String toEmail, String customerName, String receiptNumber, String date,
                                 String total, String businessName, byte[] attachment,
                                 String attachmentFilename) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("Receipt #" + receiptNumber);
            helper.setText(buildReceiptEmailBody(customerName, receiptNumber, date, total, businessName), true);
            helper.addAttachment(attachmentFilename, new ByteArrayResource(attachment));

            mailSender.send(message);
            log.info("Receipt email sent successfully to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send receipt email to: {}. Error: {}", toEmail, e.getMessage());
        }
    }

    private void sendHtml(String toEmail, String subject, String html) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        helper.setFrom(fromEmail);
        helper.setTo(toEmail);
        helper.setSubject(subject);
        helper.setText(html, true);
        mailSender.send(message);
    }

    private String buildStaffWelcomeEmailBody(String staffName, String email, String tempPassword, String tenantName) {
        String loginUrl = frontendBaseUrl + "/login";
        String content = paragraph("You have been added as a staff member at <b>" + esc(tenantName)
                + "</b>. Use the details below to sign in for the first time.")
                + credentialsCard(email, tempPassword)
                + warning("<b>Important:</b> you will be asked to change this password the first time you sign in, "
                + "before you can do anything else.")
                + button(loginUrl, "Sign in to " + appName)
                + fallback(loginUrl)
                + paragraph("You can also sign in with the " + esc(appName) + " mobile app using the same details.");
        return renderEmail("Staff invitation", "Welcome to " + appName + ", " + firstName(staffName), content,
                "If you did not expect this email, please contact your manager. Never share your password with anyone.");
    }

    private String buildOwnerWelcomeEmailBody(String ownerName, String email, String tempPassword,
                                              String tenantName) {
        String loginUrl = frontendBaseUrl + "/login";
        String content = paragraph("Your business <b>" + esc(tenantName)
                + "</b> has been created on " + esc(appName)
                + ". Use the details below to sign in for the first time.")
                + credentialsCard(email, tempPassword)
                + warning("<b>Important:</b> you will be asked to change this password the first time you sign in, "
                + "before you can do anything else.")
                + button(loginUrl, "Sign in to " + appName)
                + fallback(loginUrl)
                + paragraph("You can also sign in with the " + esc(appName) + " mobile app using the same details.");
        return renderEmail("Business account", "Welcome to " + appName + ", " + firstName(ownerName), content,
                "If you did not expect this email, please contact support. Never share your password with anyone.");
    }

    private String buildVerificationEmailBody(String ownerName, String businessName, String verificationLink) {
        String content = paragraph("<b>" + esc(businessName) + "</b> is almost ready, "
                + esc(firstName(ownerName)) + ". Confirm this email address to activate your account.")
                + button(verificationLink, "Verify my email")
                + fallback(verificationLink);
        return renderEmail("Verify email", "Verify your email address", content,
                "If you did not create this account, you can safely ignore this email. "
                        + "Never share your password with anyone.");
    }

    private String buildPasswordResetEmailBody(String userName, String resetToken, String resetLink) {
        String content = paragraph("We received a request to reset the password for <b>" + esc(userName)
                + "</b>. Choose a new password using the button below.")
                + button(resetLink, "Reset my password")
                + fallback(resetLink)
                + detailCard(detailRow("Reset code", resetToken),
                "Enter this code on the reset page if the link does not open. "
                        + "It expires in 1 hour and can be used only once.");
        return renderEmail("Password reset", "Reset your password", content,
                "If you did not request a password reset, you can safely ignore this email. "
                        + "Never share your password with anyone.");
    }

    private String buildReceiptEmailBody(String customerName, String receiptNumber, String date,
                                         String total, String businessName) {
        String greeting = businessName != null && !businessName.isBlank()
                ? "Dear " + esc(customerName) + ", thank you for shopping with <b>" + esc(businessName) + "</b>."
                : "Dear " + esc(customerName) + ", thank you for your purchase.";
        String content = paragraph(greeting + " Your receipt is attached to this email as a PDF.")
                + detailCard(detailRow("Receipt number", receiptNumber)
                + detailRow("Date", date)
                + detailRow("Total", total), null)
                + paragraph("Keep this receipt for your records. If you have any questions about this purchase, "
                + "contact the shop directly.");
        return renderEmail("Receipt", "Your receipt is ready", content,
                "You received this email because a receipt was requested for your purchase.");
    }

    private String renderEmail(String tag, String heading, String content, String footerNote) {
        String footerHtml = "<p style=\"margin:0;\">" + footerNote + "</p>"
                + "<p style=\"margin:14px 0 0;\">Need help? <a href=\"mailto:" + esc(supportEmail)
                + "\" style=\"color:#14443e;font-weight:bold;text-decoration:none;\">" + esc(supportEmail)
                + "</a></p>"
                + "<p style=\"margin:10px 0 0;font-size:13px;color:#9aa6a0;\">\u00A9 " + Year.now().getValue()
                + " " + esc(appName) + " \u00B7 Powered by Calpex Technologies</p>";
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>%s</title>
            </head>
            <body style="margin:0;padding:0;background:#eef1ee;">
            <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#eef1ee;">
              <tr><td align="center" style="padding:32px 16px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:700px;">
                  <tr><td style="background:#14443e;border-radius:14px 14px 0 0;padding:22px 32px;">
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                      <tr>
                        <td width="52" valign="middle">
                          <table role="presentation" cellpadding="0" cellspacing="0"><tr>
                            <td width="46" height="46" align="center" valign="middle" bgcolor="#d4a855"
                                style="background:#d4a855;border-radius:10px;font-family:Arial,Helvetica,sans-serif;
                                font-size:22px;font-weight:bold;color:#14443e;">C</td>
                          </tr></table>
                        </td>
                        <td valign="middle" style="padding-left:6px;font-family:Arial,Helvetica,sans-serif;
                            font-size:20px;font-weight:bold;color:#ffffff;">%s</td>
                        <td valign="middle" align="right" style="font-family:Arial,Helvetica,sans-serif;
                            font-size:13px;color:#a9c2bc;">%s</td>
                      </tr>
                    </table>
                  </td></tr>
                  <tr><td style="background:#ffffff;padding:36px 32px 30px;font-family:Arial,Helvetica,sans-serif;">
                    <h1 style="margin:0 0 16px;font-size:28px;line-height:1.25;font-weight:bold;color:#14443e;">%s</h1>
                    %s
                  </td></tr>
                </table>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:700px;">
                  <tr><td style="padding:22px 32px 0;font-family:Arial,Helvetica,sans-serif;
                      font-size:14px;line-height:1.6;color:#7d8a84;">%s</td></tr>
                </table>
              </td></tr>
            </table>
            </body>
            </html>
            """.formatted(esc(heading), esc(appName), esc(tag), esc(heading), content, footerHtml);
    }

    private String paragraph(String html) {
        return "<p style=\"margin:0 0 18px;font-size:16px;line-height:1.6;color:#3d4a45;\">" + html + "</p>";
    }

    private String credentialsCard(String email, String password) {
        return detailCard(detailRow("Email", email) + detailRow("Temporary password", password),
                "Tip: double-click, or press and hold on your phone, to select and copy.");
    }

    private String detailRow(String label, String value) {
        return "<p style=\"margin:0 0 5px;font-size:11px;letter-spacing:1.5px;color:#8a938d;\">"
                + esc(label).toUpperCase(Locale.ROOT) + "</p>"
                + "<p style=\"margin:0 0 16px;font-size:16px;font-weight:bold;color:#1c2a25;"
                + "word-break:break-all;\">" + esc(value) + "</p>";
    }

    private String detailCard(String rowsHtml, String tip) {
        String tipHtml = tip == null ? ""
                : "<p style=\"margin:2px 0 0;font-size:13px;color:#7d8a84;\">" + tip + "</p>";
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"margin:0 0 24px;\">"
                + "<tr><td style=\"padding:20px 24px;background:#f1f3f2;border-left:4px solid #d4a855;"
                + "border-radius:10px;font-family:Arial,Helvetica,sans-serif;\">"
                + rowsHtml + tipHtml + "</td></tr></table>";
    }

    private String warning(String html) {
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"margin:0 0 28px;\">"
                + "<tr><td style=\"padding:18px 22px;background:#fbf0d9;border-radius:10px;"
                + "font-family:Arial,Helvetica,sans-serif;font-size:15px;line-height:1.6;color:#5c4514;\">"
                + html + "</td></tr></table>";
    }

    private String button(String href, String label) {
        String target = esc(href);
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:2px 0 0;\"><tr>"
                + "<td align=\"center\" bgcolor=\"#d4a855\" style=\"background:#d4a855;border-radius:10px;\">"
                + "<a href=\"" + target + "\" style=\"display:inline-block;padding:16px 34px;"
                + "font-family:Arial,Helvetica,sans-serif;font-size:16px;font-weight:bold;color:#1c2a25;"
                + "text-decoration:none;border-radius:10px;\">" + esc(label) + "</a>"
                + "</td></tr></table>";
    }

    private String fallback(String href) {
        String target = esc(href);
        return "<p style=\"margin:20px 0 0;font-size:15px;line-height:1.6;color:#5c6661;\">"
                + "Button not working? Copy this link into your browser:<br>"
                + "<a href=\"" + target + "\" style=\"color:#16695c;word-break:break-all;\">"
                + target + "</a></p>";
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "there";
        }
        return fullName.trim().split("\\s+")[0];
    }

    private String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}

package com.rainbow.api.service;

import com.rainbow.api.entity.UserSec;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

@Service
public class EmailService implements IEmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String mailUsername;
    private final String frontendUrl;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${app.frontend.url:http://localhost:3000}") String frontendUrl
    ) {
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.mailUsername = mailUsername;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void sendWelcomeConfirmationEmail(UserSec user) {
        String subject = "¡Bienvenido/a a Rainbow Academy! 🌈";
        String content = "<p>Hola <strong>" + user.getFullName() + "</strong>,</p>"
                + "<p>Tu registro fue confirmado con éxito. Ya podés ingresar y comenzar a disfrutar de tus cursos.</p>"
                + "<p>Gracias por confiar en Rainbow Academy para tu crecimiento académico.</p>";
        sendEmail(user, subject, buildTemplate("Registro confirmado", content, "Ir a la plataforma", frontendUrl + "/login"),
                "Confirmación de registro enviada");
    }

    @Override
    public void sendInactivityReminderEmail(UserSec user) {
        String subject = "¡Tus cursos en Rainbow Academy te esperan para seguir! 🌈";
        String content = "<p>Hola <strong>" + user.getFullName() + "</strong>, notamos que hace un tiempo no ingresás a la plataforma.</p>"
                + "<p>¡Tus cursos te esperan para seguir! Aprovechá todo el progreso que has hecho hasta ahora y continuá avanzando a tu ritmo.</p>";
        sendEmail(
                user,
                subject,
                buildTemplate("Te estamos esperando", content, "Volver a iniciar sesión", frontendUrl + "/login"),
                "Recordatorio por inactividad de 60 días"
        );
    }

    @Override
    public void sendGraduationCertificateEmail(UserSec user) {
        String subject = "¡Felicitaciones por tu graduación en Rainbow Academy! 🎓";
        String content = "<p>Hola <strong>" + user.getFullName() + "</strong>,</p>"
                + "<p>¡Felicitaciones! Aprobaste tu examen final oral y te graduaste en Rainbow Academy.</p>"
                + "<p>Este logro refleja tu compromiso, constancia y crecimiento. Estamos orgullosos de acompañarte en este camino.</p>";
        sendEmail(user, subject, buildTemplate("Certificado de graduación", content, "Ingresar a Rainbow Academy", frontendUrl + "/login"),
                "Notificación de graduación y certificado");
    }

    private void sendEmail(UserSec user, String subject, String html, String summary) {
        String recipient = user.getUsername();
        if (!mailEnabled || !StringUtils.hasText(mailUsername)) {
            log.info("Correo simulado | destinatario={} | asunto={} | resumen={}", recipient, subject, summary);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );
            helper.setTo(recipient);
            helper.setFrom(mailUsername);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (MessagingException ex) {
            throw new IllegalStateException("No se pudo enviar el correo a " + recipient, ex);
        }
    }

    private String buildTemplate(String title, String bodyContent, String actionLabel, String actionUrl) {
        return "<!DOCTYPE html>"
                + "<html lang='es'>"
                + "<head><meta charset='UTF-8'><meta name='viewport' content='width=device-width, initial-scale=1.0'></head>"
                + "<body style='margin:0;padding:0;background:#f9f6ff;font-family:Arial,sans-serif;color:#3f3d56;'>"
                + "<table width='100%' cellpadding='0' cellspacing='0' style='padding:24px;'>"
                + "<tr><td align='center'>"
                + "<table width='620' cellpadding='0' cellspacing='0' style='max-width:620px;background:#ffffff;border-radius:18px;overflow:hidden;border:1px solid #e9dff7;'>"
                + "<tr><td style='background:linear-gradient(135deg,#d9f4ff,#f6dcff);padding:28px 30px;'>"
                + "<h1 style='margin:0;font-size:24px;color:#4a3f78;'>Rainbow Academy</h1>"
                + "<p style='margin:8px 0 0 0;font-size:14px;color:#6f67a1;'>Acompañando tu aprendizaje con calidez y excelencia</p>"
                + "</td></tr>"
                + "<tr><td style='padding:30px;'>"
                + "<h2 style='margin:0 0 18px 0;font-size:20px;color:#4a3f78;'>" + title + "</h2>"
                + bodyContent
                + "<div style='margin-top:24px;'>"
                + "<a href='" + actionUrl + "' style='display:inline-block;padding:12px 22px;background:#b790ff;color:#ffffff;text-decoration:none;border-radius:10px;font-weight:600;'>"
                + actionLabel
                + "</a>"
                + "</div>"
                + "<p style='margin-top:26px;font-size:12px;color:#8a86a8;'>Este es un correo automático de Rainbow Academy.</p>"
                + "</td></tr></table>"
                + "</td></tr></table>"
                + "</body></html>";
    }
}

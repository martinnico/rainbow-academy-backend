package com.rainbow.api.service;

import com.rainbow.api.entity.UserSec;

public interface IEmailService {
    void sendWelcomeConfirmationEmail(UserSec user);
    void sendInactivityReminderEmail(UserSec user);
    void sendGraduationCertificateEmail(UserSec user);
}

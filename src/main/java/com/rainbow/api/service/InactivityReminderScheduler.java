package com.rainbow.api.service;

import com.rainbow.api.entity.UserSec;
import com.rainbow.api.repository.IUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class InactivityReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(InactivityReminderScheduler.class);

    private final IUserRepository userRepository;
    private final IEmailService emailService;

    public InactivityReminderScheduler(IUserRepository userRepository, IEmailService emailService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    @Scheduled(cron = "0 0 9 * * *")
    @Transactional
    public void sendInactivityReminders() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime inactivityThreshold = now.minusDays(60);
        LocalDateTime reminderThreshold = now.minusDays(30);

        List<UserSec> students = userRepository.findInactiveStudentsForReminder(inactivityThreshold, reminderThreshold);
        for (UserSec student : students) {
            emailService.sendInactivityReminderEmail(student);
            student.setLastReminderSentAt(now);
        }
        userRepository.saveAll(students);
        log.info("Recordatorios de inactividad enviados: {}", students.size());
    }
}

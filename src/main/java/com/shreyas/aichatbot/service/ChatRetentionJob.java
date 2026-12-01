package com.shreyas.aichatbot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Optional automatic deletion of old chats (privacy by default for shared deployments).
 * Disabled unless CHAT_RETENTION_DAYS is greater than 0. Runs at start-up and every night at 03:30.
 */
@Component
public class ChatRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(ChatRetentionJob.class);

    private final PrivacyService privacyService;
    private final int retentionDays;

    public ChatRetentionJob(PrivacyService privacyService,
                            @Value("${app.privacy.retention-days:0}") int retentionDays) {
        this.privacyService = privacyService;
        this.retentionDays = retentionDays;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        purge();
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void purge() {
        if (retentionDays <= 0) {
            return;
        }
        int emptied = privacyService.purgeOlderThan(retentionDays);
        log.info("Retention clean-up done (older than {} days, {} empty conversations removed)", retentionDays, emptied);
    }
}

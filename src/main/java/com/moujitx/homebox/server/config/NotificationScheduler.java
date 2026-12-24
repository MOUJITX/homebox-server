package com.moujitx.homebox.server.config;

import com.moujitx.homebox.server.event.ConfigChangedEvent;
import com.moujitx.homebox.server.service.NotificationService;
import com.moujitx.homebox.server.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

import java.util.concurrent.ScheduledFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationScheduler {

    private static final String DEFAULT_CRON = "0 0 3 * * ?";

    private final NotificationService notificationService;
    private final SystemConfigService systemConfigService;

    private final ThreadPoolTaskScheduler taskScheduler = createScheduler();
    private ScheduledFuture<?> itemScheduledTask;
    private ScheduledFuture<?> assetScheduledTask;

    private static ThreadPoolTaskScheduler createScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("notification-");
        scheduler.initialize();
        return scheduler;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        scheduleFromConfig();
    }

    @EventListener
    public void onConfigChanged(ConfigChangedEvent event) {
        if ("notification".equals(event.getGroup())) {
            scheduleFromConfig();
        }
    }

    public void scheduleFromConfig() {
        itemScheduledTask = reschedule(
                itemScheduledTask,
                "notification.item-crontab",
                "Item expiry",
                this::runItemCheck
        );
        assetScheduledTask = reschedule(
                assetScheduledTask,
                "notification.asset-crontab",
                "Asset warranty",
                this::runAssetCheck
        );
    }

    private ScheduledFuture<?> reschedule(
            ScheduledFuture<?> existing,
            String configKey,
            String label,
            Runnable task
    ) {
        if (existing != null) {
            existing.cancel(false);
        }

        String cron = systemConfigService.get(configKey);
        if (cron.isEmpty()) {
            cron = DEFAULT_CRON;
        }
        cron = normalizeCron(cron);

        try {
            ScheduledFuture<?> scheduled = taskScheduler.schedule(
                    task,
                    new CronTrigger(cron, java.util.TimeZone.getDefault())
            );
            log.info("{} check scheduled with cron: {}", label, cron);
            return scheduled;
        } catch (Exception e) {
            log.error("Failed to schedule {} check with cron: {}", label, cron, e);
            return null;
        }
    }

    static String normalizeCron(String cron) {
        if (cron == null || cron.isEmpty()) return DEFAULT_CRON;
        String trimmed = cron.trim();
        // Count fields by whitespace
        int fields = trimmed.split("\\s+").length;
        if (fields == 5) {
            return "0 " + trimmed;
        }
        return trimmed;
    }

    public void runItemCheck() {
        try {
            notificationService.checkItemExpiryAndNotify();
        } catch (Exception e) {
            log.error("Item expiry notification check failed", e);
        }
    }

    public void runAssetCheck() {
        try {
            notificationService.checkAssetWarrantyAndNotify();
        } catch (Exception e) {
            log.error("Asset warranty notification check failed", e);
        }
    }
}

package com.example.docket_medaf.Config.DriveConfig;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.docket_medaf.Service.Drive.BackupService;

@Component
public class BackupScheduler {

    private final BackupService backupService;

    public BackupScheduler(BackupService backupService) {
        this.backupService = backupService;
    }

    // كل 30 ثانية كمثال (ولا استعمل اللي عندك فـ properties)
    @Scheduled(cron = "${medaf.backup.schedule.cron:0 */5 * * * *}")
    public void tick() {
        try {
            int n = backupService.runOnce();
            if (n > 0)
                System.out.println("BackupScheduler uploaded: " + n);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
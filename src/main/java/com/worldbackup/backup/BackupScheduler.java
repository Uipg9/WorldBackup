package com.worldbackup.backup;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.config.WorldBackupConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

public class BackupScheduler {
    private static int tickCounter = 0;
    private static volatile boolean backupInProgress = false;
    private static boolean firstBackupDone = false;
    private static int firstBackupTicks = 0;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BackupScheduler::onServerTick);
    }

    private static void onServerTick(MinecraftServer server) {
        if (server.getPlayerManager().getPlayerList().isEmpty()) return;
        if (backupInProgress) return;

        WorldBackupConfig config = WorldBackupConfig.get();

        // First backup shortly after joining
        if (!firstBackupDone && config.enableFirstBackupOnJoin) {
            firstBackupTicks++;
            int delayTicks = config.firstBackupDelaySeconds * 20;
            if (firstBackupTicks >= delayTicks) {
                firstBackupDone = true;
                performAutoBackup(server);
                return;
            }
        }

        // Regular interval auto-backups
        if (!config.enableAutoBackups) return;
        tickCounter++;
        int intervalTicks = config.backupIntervalMinutes * 60 * 20;
        if (tickCounter >= intervalTicks) {
            tickCounter = 0;
            performAutoBackup(server);
        }
    }

    private static void performAutoBackup(MinecraftServer server) {
        backupInProgress = true;
        try {
            BackupManager.createBackup(server, BackupMetadata.BackupType.AUTO);
        } catch (Exception e) {
            WorldBackupMod.LOGGER.error("Auto backup failed", e);
        } finally {
            backupInProgress = false;
        }
    }

    public static void resetCounter() { tickCounter = 0; }

    public static void resetFirstBackup() {
        firstBackupDone = false;
        firstBackupTicks = 0;
    }
}

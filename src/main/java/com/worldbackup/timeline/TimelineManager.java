package com.worldbackup.timeline;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.backup.BackupManager;
import com.worldbackup.backup.BackupMetadata;
import net.minecraft.server.MinecraftServer;

/**
 * Manages the backup timeline. When a restore is performed, the current world
 * state can optionally be preserved as a "Prior State" backup so you can
 * return to it later.
 */
public class TimelineManager {

    /**
     * Preserve the current world state before restoring to an older backup.
     * This creates a FUTURE-type backup that appears under the "Prior" tab.
     */
    public static void preserveCurrentState(MinecraftServer server) {
        try {
            BackupManager.createBackup(server, BackupMetadata.BackupType.FUTURE, "Prior State");
        } catch (Exception e) {
            WorldBackupMod.LOGGER.warn("Failed to preserve current state: {}", e.getMessage());
        }
    }
}

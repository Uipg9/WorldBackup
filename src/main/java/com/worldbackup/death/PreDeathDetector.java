package com.worldbackup.death;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.backup.BackupManager;
import com.worldbackup.backup.BackupMetadata;
import com.worldbackup.config.WorldBackupConfig;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Detects when a player is about to die and silently creates a pre-death snapshot.
 * No chat messages are sent — the backup is simply available in the GUI under "Deaths".
 */
public class PreDeathDetector {

    private static MinecraftServer currentServer = null;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> currentServer = server);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> currentServer = null);

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity && currentServer != null) {
                WorldBackupConfig config = WorldBackupMod.getConfig();
                if (!config.enablePreDeathSnapshots) return true;

                try {
                    BackupManager.createBackup(
                            currentServer,
                            BackupMetadata.BackupType.PRE_DEATH,
                            "Pre-Death"
                    );
                } catch (Exception e) {
                    WorldBackupMod.LOGGER.warn("Pre-death snapshot failed: {}", e.getMessage());
                }
            }
            return true; // always allow death to proceed
        });
    }
}

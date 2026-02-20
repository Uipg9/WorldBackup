package com.worldbackup;

import com.worldbackup.backup.BackupManager;
import com.worldbackup.backup.BackupScheduler;
import com.worldbackup.config.WorldBackupConfig;
import com.worldbackup.death.PreDeathDetector;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WorldBackupMod implements ModInitializer {
    public static final String MOD_ID = "worldbackup";
    public static final Logger LOGGER = LoggerFactory.getLogger("WorldBackup");

    @Override
    public void onInitialize() {
        WorldBackupConfig.load();
        BackupScheduler.init();
        PreDeathDetector.init();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            BackupManager.setGameDir(server.getRunDirectory());
        });

        LOGGER.info("World Backup initialized");
    }

    public static WorldBackupConfig getConfig() {
        return WorldBackupConfig.get();
    }
}

package com.worldbackup.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.worldbackup.WorldBackupMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class WorldBackupConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir().resolve("worldbackup.json");

    private static WorldBackupConfig INSTANCE = new WorldBackupConfig();

    // Auto-backup settings
    public int backupIntervalMinutes = 5;
    public int maxAutoBackups = 50;
    public int maxPreDeathBackups = 20;
    public boolean enableAutoBackups = true;
    public boolean enablePreDeathSnapshots = true;
    public int screenshotCaptureIntervalSeconds = 3;

    // Warp system
    public boolean enableWarpSystem = true;

    // First backup on join
    public boolean enableFirstBackupOnJoin = true;
    public int firstBackupDelaySeconds = 30;

    public static WorldBackupConfig get() { return INSTANCE; }

    public static void load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                INSTANCE = GSON.fromJson(json, WorldBackupConfig.class);
                if (INSTANCE == null) INSTANCE = new WorldBackupConfig();
            } else {
                INSTANCE = new WorldBackupConfig();
                save();
            }
        } catch (Exception e) {
            WorldBackupMod.LOGGER.error("Failed to load config, using defaults", e);
            INSTANCE = new WorldBackupConfig();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(INSTANCE));
        } catch (IOException e) {
            WorldBackupMod.LOGGER.error("Failed to save config", e);
        }
    }
}

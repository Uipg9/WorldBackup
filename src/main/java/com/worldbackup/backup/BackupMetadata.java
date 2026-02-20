package com.worldbackup.backup;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class BackupMetadata {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public enum BackupType {
        AUTO("Auto Save", 0xFF4CAF50),
        PRE_DEATH("Pre-Death", 0xFFF44336),
        MANUAL("Manual Save", 0xFF2196F3),
        FUTURE("Prior State", 0xFF9C27B0);

        public final String displayName;
        public final int color;

        BackupType(String displayName, int color) {
            this.displayName = displayName;
            this.color = color;
        }
    }

    public String id;
    public long timestamp;
    public String displayName;
    public String customName;
    public BackupType type;
    public String worldName;
    public String worldDirName;
    public double playerX, playerY, playerZ;
    public String dimension;
    public String screenshotFileName;
    public long worldTime;
    public String backupDirName;

    public BackupMetadata() {}

    public static BackupMetadata create(
            BackupType type, String worldName, String worldDirName,
            double x, double y, double z, String dimension, long worldTime) {
        return create(type, worldName, worldDirName, x, y, z, dimension, worldTime, null);
    }

    public static BackupMetadata create(
            BackupType type, String worldName, String worldDirName,
            double x, double y, double z, String dimension, long worldTime,
            String customName) {
        BackupMetadata meta = new BackupMetadata();
        meta.id = UUID.randomUUID().toString();
        meta.timestamp = System.currentTimeMillis();
        meta.type = type;
        meta.worldName = worldName;
        meta.worldDirName = worldDirName;
        meta.playerX = x;
        meta.playerY = y;
        meta.playerZ = z;
        meta.dimension = dimension;
        meta.worldTime = worldTime;
        meta.screenshotFileName = "screenshot.png";
        meta.backupDirName = "backup_" + meta.timestamp;
        meta.customName = customName;

        LocalDateTime dateTime = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(meta.timestamp), ZoneId.systemDefault());
        if (customName != null && !customName.isEmpty()) {
            meta.displayName = customName;
        } else {
            meta.displayName = type.displayName + " - " +
                    dateTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        }
        return meta;
    }

    public void saveTo(Path directory) throws IOException {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("metadata.json"), GSON.toJson(this));
    }

    public static BackupMetadata loadFrom(Path directory) throws IOException {
        Path metaFile = directory.resolve("metadata.json");
        if (Files.exists(metaFile)) {
            return GSON.fromJson(Files.readString(metaFile), BackupMetadata.class);
        }
        return null;
    }

    public String getRelativeTimeString() {
        long elapsed = System.currentTimeMillis() - timestamp;
        long seconds = elapsed / 1000;
        if (seconds < 60) return "Just now";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + " min ago";
        long hours = minutes / 60;
        if (hours < 24) return hours + "h ago";
        long days = hours / 24;
        return days + "d ago";
    }

    public String getFormattedTime() {
        LocalDateTime dateTime = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(timestamp), ZoneId.systemDefault());
        return dateTime.format(DateTimeFormatter.ofPattern("MMM dd, HH:mm:ss"));
    }

    public String getPositionString() {
        return String.format("%.0f, %.0f, %.0f", playerX, playerY, playerZ);
    }

    public String getShortDimension() {
        if (dimension == null) return "Overworld";
        return switch (dimension) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            default -> dimension;
        };
    }

    public Path getScreenshotPath(Path backupsDir) {
        return backupsDir.resolve(backupDirName).resolve(screenshotFileName);
    }

    public Path getWorldZipPath(Path backupsDir) {
        return backupsDir.resolve(backupDirName).resolve("world.zip");
    }

    public Path getBackupDir(Path backupsDir) {
        return backupsDir.resolve(backupDirName);
    }
}

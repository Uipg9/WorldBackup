package com.worldbackup.backup;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.config.WorldBackupConfig;
import com.worldbackup.screenshot.ScreenshotCapture;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.*;

public class BackupManager {
    private static Path gameDir;
    private static volatile BackupMetadata pendingRestore = null;

    public static void setGameDir(Path dir) { gameDir = dir; }
    public static Path getGameDir() { return gameDir; }

    public static void setPendingRestore(BackupMetadata metadata) { pendingRestore = metadata; }
    public static boolean hasPendingRestore() { return pendingRestore != null; }
    public static BackupMetadata consumePendingRestore() {
        BackupMetadata m = pendingRestore;
        pendingRestore = null;
        return m;
    }

    public static Path getBackupsBaseDir() {
        if (gameDir == null) return Path.of("worldbackup-saves");
        return gameDir.resolve("worldbackup-saves");
    }

    public static Path getBackupsDir(String worldName) {
        return getBackupsBaseDir().resolve(sanitizeName(worldName));
    }

    public static String getWorldDirName(MinecraftServer server) {
        Path savePath = server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
        return savePath.getFileName().toString();
    }

    // =========================================================================
    // BACKUP CREATION
    // =========================================================================

    public static BackupMetadata createBackup(MinecraftServer server, BackupMetadata.BackupType type) {
        return createBackup(server, type, null);
    }

    public static BackupMetadata createBackup(MinecraftServer server, BackupMetadata.BackupType type, String customName) {
        try {
            long startTime = System.currentTimeMillis();
            forceWorldSave(server);

            ServerPlayerEntity player = server.getPlayerManager().getPlayerList().stream()
                    .findFirst().orElse(null);

            double px = 0, py = 0, pz = 0;
            String dim = "minecraft:overworld";
            if (player != null) {
                px = player.getX(); py = player.getY(); pz = player.getZ();
                dim = player.getEntityWorld().getRegistryKey().getValue().toString();
            }

            String worldName = server.getSaveProperties().getLevelName();
            String worldDirName = getWorldDirName(server);
            long worldTime = server.getOverworld().getTime();

            BackupMetadata metadata = BackupMetadata.create(
                    type, worldName, worldDirName, px, py, pz, dim, worldTime, customName);

            Path backupsDir = getBackupsDir(worldName);
            Path backupDir = backupsDir.resolve(metadata.backupDirName);
            Files.createDirectories(backupDir);

            Path worldSaveDir = server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
            zipDirectory(worldSaveDir, backupDir.resolve("world.zip"));
            ScreenshotCapture.saveLatest(backupDir.resolve("screenshot.png"));
            metadata.saveTo(backupDir);
            enforceMaxBackups(worldName);

            long elapsed = System.currentTimeMillis() - startTime;
            WorldBackupMod.LOGGER.info("{} backup created in {}ms: {}",
                    type.displayName, elapsed, metadata.displayName);

            return metadata;
        } catch (Exception e) {
            WorldBackupMod.LOGGER.error("Failed to create backup", e);
            return null;
        }
    }

    private static void forceWorldSave(MinecraftServer server) {
        server.getPlayerManager().saveAllPlayerData();
        for (ServerWorld world : server.getWorlds()) {
            try { world.save(null, true, false); }
            catch (Exception e) {
                WorldBackupMod.LOGGER.warn("Save failed for {}", world.getRegistryKey().getValue(), e);
            }
        }
    }

    // =========================================================================
    // BACKUP RESTORATION
    // =========================================================================

    public static boolean restoreBackup(BackupMetadata metadata) {
        try {
            Path backupsDir = getBackupsDir(metadata.worldName);
            Path zipPath = metadata.getWorldZipPath(backupsDir);

            if (!Files.exists(zipPath)) {
                WorldBackupMod.LOGGER.error("Backup zip not found: {}", zipPath);
                return false;
            }

            String dirName = metadata.worldDirName != null ? metadata.worldDirName
                    : sanitizeName(metadata.worldName);
            Path savesDir = gameDir.resolve("saves").resolve(dirName);

            if (!Files.exists(savesDir)) {
                Files.createDirectories(savesDir);
            }

            deleteDirectoryContents(savesDir);
            unzipToDirectory(zipPath, savesDir);

            WorldBackupMod.LOGGER.info("Restore complete: {}", metadata.displayName);
            return true;
        } catch (Exception e) {
            WorldBackupMod.LOGGER.error("Restore failed", e);
            return false;
        }
    }

    // =========================================================================
    // WARP (teleport to saved coordinates)
    // =========================================================================

    public static void warpToBackup(MinecraftServer server, BackupMetadata metadata) {
        server.execute(() -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayerList().stream()
                    .findFirst().orElse(null);
            if (player == null) return;
            player.requestTeleport(metadata.playerX, metadata.playerY, metadata.playerZ);
        });
    }

    // =========================================================================
    // BACKUP LISTING & MANAGEMENT
    // =========================================================================

    public static List<BackupMetadata> loadAllBackups(String worldName) {
        List<BackupMetadata> backups = new ArrayList<>();
        Path backupsDir = getBackupsDir(worldName);

        if (!Files.exists(backupsDir)) return backups;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(backupsDir)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry) && entry.getFileName().toString().startsWith("backup_")) {
                    try {
                        BackupMetadata meta = BackupMetadata.loadFrom(entry);
                        if (meta != null) backups.add(meta);
                    } catch (Exception e) {
                        WorldBackupMod.LOGGER.warn("Failed to load backup from {}", entry, e);
                    }
                }
            }
        } catch (IOException e) {
            WorldBackupMod.LOGGER.error("Failed to list backups", e);
        }

        backups.sort(Comparator.comparingLong(b -> b.timestamp));
        return backups;
    }

    public static void deleteBackup(BackupMetadata metadata) {
        deleteBackup(metadata.worldName, metadata.backupDirName);
    }

    public static void deleteBackup(String worldName, String backupDirName) {
        try {
            Path backupDir = getBackupsDir(worldName).resolve(backupDirName);
            if (Files.exists(backupDir)) {
                deleteDirectory(backupDir);
            }
        } catch (IOException e) {
            WorldBackupMod.LOGGER.error("Failed to delete backup", e);
        }
    }

    private static void enforceMaxBackups(String worldName) {
        WorldBackupConfig config = WorldBackupConfig.get();
        List<BackupMetadata> all = loadAllBackups(worldName);

        List<BackupMetadata> autoBackups = all.stream()
                .filter(b -> b.type == BackupMetadata.BackupType.AUTO)
                .sorted(Comparator.comparingLong(b -> b.timestamp)).toList();
        if (autoBackups.size() > config.maxAutoBackups) {
            int toRemove = autoBackups.size() - config.maxAutoBackups;
            for (int i = 0; i < toRemove; i++) deleteBackup(autoBackups.get(i));
        }

        List<BackupMetadata> preDeathBackups = all.stream()
                .filter(b -> b.type == BackupMetadata.BackupType.PRE_DEATH)
                .sorted(Comparator.comparingLong(b -> b.timestamp)).toList();
        if (preDeathBackups.size() > config.maxPreDeathBackups) {
            int toRemove = preDeathBackups.size() - config.maxPreDeathBackups;
            for (int i = 0; i < toRemove; i++) deleteBackup(preDeathBackups.get(i));
        }
    }

    // =========================================================================
    // ZIP UTILITIES
    // =========================================================================

    public static void zipDirectory(Path sourceDir, Path zipFile) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(
                new BufferedOutputStream(Files.newOutputStream(zipFile)))) {
            zos.setLevel(1);
            Files.walkFileTree(sourceDir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    String name = sourceDir.relativize(file).toString().replace('\\', '/');
                    if (name.equals("session.lock") || name.startsWith("worldbackup-saves"))
                        return FileVisitResult.CONTINUE;
                    try {
                        zos.putNextEntry(new ZipEntry(name));
                        Files.copy(file, zos);
                        zos.closeEntry();
                    } catch (IOException e) { /* skip locked files */ }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    String name = sourceDir.relativize(dir).toString().replace('\\', '/');
                    if (name.startsWith("worldbackup-saves")) return FileVisitResult.SKIP_SUBTREE;
                    if (!name.isEmpty()) {
                        zos.putNextEntry(new ZipEntry(name + "/"));
                        zos.closeEntry();
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    public static void unzipToDirectory(Path zipFile, Path targetDir) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(
                new BufferedInputStream(Files.newInputStream(zipFile)))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path targetPath = targetDir.resolve(entry.getName()).normalize();
                if (!targetPath.startsWith(targetDir))
                    throw new IOException("Zip-slip: " + entry.getName());
                if (entry.isDirectory()) {
                    Files.createDirectories(targetPath);
                } else {
                    Files.createDirectories(targetPath.getParent());
                    Files.copy(zis, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }
                zis.closeEntry();
            }
        }
    }

    private static void deleteDirectoryContents(Path directory) throws IOException {
        if (!Files.exists(directory)) return;

        for (int attempt = 1; attempt <= 3; attempt++) {
            boolean allDeleted = true;
            try (Stream<Path> paths = Files.walk(directory)) {
                List<Path> toDelete = paths.sorted(Comparator.reverseOrder())
                        .filter(p -> !p.equals(directory))
                        .toList();
                for (Path p : toDelete) {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException e) {
                        allDeleted = false;
                    }
                }
            }
            if (allDeleted) return;
            if (attempt < 3) {
                try { Thread.sleep(1000); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
        }
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) return;
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException e) {} });
        }
    }

    private static String sanitizeName(String name) {
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}

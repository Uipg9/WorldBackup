package com.worldbackup;

import com.worldbackup.backup.BackupManager;
import com.worldbackup.backup.BackupMetadata;
import com.worldbackup.config.WorldBackupConfig;
import com.worldbackup.gui.BackupScreen;
import com.worldbackup.screenshot.ScreenshotCapture;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class WorldBackupClient implements ClientModInitializer {

    private static KeyBinding openGuiKey;
    private static KeyBinding manualSaveKey;
    private int screenshotTickCounter = 0;

    // Pending manual save (deferred until GUI closes and world renders for screenshot)
    private static volatile String pendingManualSaveName = null;
    private static int pendingSaveDelayTicks = 0;
    private static final int SAVE_DELAY_TICKS = 5;

    // Restore delay (wait for Windows file locks to release after server stops)
    private static int restoreDelayTicks = -1;
    private static final int RESTORE_DELAY_TICKS = 40;

    // Welcome message — shown once per world session
    private static boolean welcomeShown = false;
    private static int welcomeDelayTicks = 0;
    private static final int WELCOME_DELAY = 60; // ~3 seconds

    public static void schedulePendingSave(String saveName) {
        pendingManualSaveName = saveName;
        pendingSaveDelayTicks = SAVE_DELAY_TICKS;
    }

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("worldbackup", "keybinds"));

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.worldbackup.open_gui",
                GLFW.GLFW_KEY_J,
                category
        ));

        manualSaveKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.worldbackup.manual_save",
                GLFW.GLFW_KEY_K,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(MinecraftClient client) {
        // ── Deferred restore (runs after server fully stops + delay for file locks) ──
        if (BackupManager.hasPendingRestore() && client.getServer() == null && client.world == null) {
            if (restoreDelayTicks < 0) {
                restoreDelayTicks = RESTORE_DELAY_TICKS;
            }
            if (restoreDelayTicks > 0) {
                restoreDelayTicks--;
                return;
            }
            restoreDelayTicks = -1;
            BackupMetadata pending = BackupManager.consumePendingRestore();
            boolean success = BackupManager.restoreBackup(pending);
            WorldBackupMod.LOGGER.info("Restore {}: {}", success ? "succeeded" : "failed", pending.displayName);
            return;
        }

        if (client.player == null) {
            welcomeShown = false;
            welcomeDelayTicks = 0;
            return;
        }

        // ── Welcome message (once per world session) ──
        if (!welcomeShown) {
            welcomeDelayTicks++;
            if (welcomeDelayTicks >= WELCOME_DELAY) {
                welcomeShown = true;
                client.player.sendMessage(
                    Text.literal("\u00A77[\u00A7aWorld Backup\u00A77] \u00A7fPress \u00A7eJ\u00A7f to manage your saves for this world."),
                    false
                );
            }
        }

        // ── Deferred manual save (waits for GUI to close + world to render) ──
        if (pendingManualSaveName != null && client.currentScreen == null) {
            if (pendingSaveDelayTicks > 0) {
                pendingSaveDelayTicks--;
                return;
            }
            ScreenshotCapture.captureFrame(client);
            String name = pendingManualSaveName;
            pendingManualSaveName = null;
            MinecraftServer server = client.getServer();
            if (server != null) {
                server.execute(() -> BackupManager.createBackup(server, BackupMetadata.BackupType.MANUAL, name));
            }
            return;
        }

        // ── Periodic screenshot capture (only when no GUI is open) ──
        if (client.currentScreen == null) {
            WorldBackupConfig config = WorldBackupMod.getConfig();
            screenshotTickCounter++;
            int screenshotInterval = config.screenshotCaptureIntervalSeconds * 20;
            if (screenshotInterval > 0 && screenshotTickCounter >= screenshotInterval) {
                screenshotTickCounter = 0;
                ScreenshotCapture.captureFrame(client);
            }
        }

        // ── Keybinds ──
        if (openGuiKey.wasPressed()) {
            client.setScreen(new BackupScreen());
        }

        if (manualSaveKey.wasPressed()) {
            MinecraftServer server = client.getServer();
            if (server != null) {
                server.execute(() -> BackupManager.createBackup(server, BackupMetadata.BackupType.MANUAL, "Quick Save"));
            }
        }
    }
}

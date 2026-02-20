package com.worldbackup.screenshot;

import com.worldbackup.WorldBackupMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.NativeImage;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Captures the current game frame as a screenshot for backup thumbnails.
 * Only captures when no GUI is open so screenshots show actual gameplay.
 */
public class ScreenshotCapture {

    private static NativeImage latestFrame = null;
    private static final Object LOCK = new Object();

    /**
     * Capture the current framebuffer. Call from the render thread only.
     */
    public static void captureFrame(MinecraftClient client) {
        try {
            Framebuffer fb = client.getFramebuffer();
            if (fb == null) return;
            // Use consumer-based API for MC 1.21.11
            net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(fb, img -> {
                synchronized (LOCK) {
                    if (latestFrame != null) latestFrame.close();
                    latestFrame = img;
                }
            });
        } catch (Exception e) {
            WorldBackupMod.LOGGER.warn("Screenshot capture failed: {}", e.getMessage());
        }
    }

    /**
     * Save the latest captured frame to the given path.
     * Returns true on success.
     */
    public static boolean saveLatest(Path destination) {
        synchronized (LOCK) {
            if (latestFrame == null) return false;
            try {
                Files.createDirectories(destination.getParent());
                latestFrame.writeTo(destination);
                return true;
            } catch (Exception e) {
                WorldBackupMod.LOGGER.warn("Failed to save screenshot: {}", e.getMessage());
                return false;
            }
        }
    }

    /**
     * Check if a frame has been captured.
     */
    public static boolean hasFrame() {
        synchronized (LOCK) { return latestFrame != null; }
    }
}

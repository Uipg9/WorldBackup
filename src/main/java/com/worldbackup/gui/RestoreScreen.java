package com.worldbackup.gui;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.backup.BackupManager;
import com.worldbackup.backup.BackupMetadata;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class RestoreScreen extends Screen {

    private static final int BG       = 0xE8101020;
    private static final int PANEL    = 0xFF0D1B30;
    private static final int ACCENT   = 0xFF44AAFF;
    private static final int BORDER   = 0xFF2A3A5A;
    private static final int C_WARN   = 0xFFFF9800;
    private static final int C_DANGER = 0xFFFF4444;

    private final BackupMetadata backup;
    private final String worldName;
    private boolean confirmed = false;

    public RestoreScreen(BackupMetadata backup, String worldName) {
        super(Text.literal("Confirm Restore"));
        this.backup = backup;
        this.worldName = worldName;
    }

    @Override
    protected void init() {
        super.init();

        int cx = this.width / 2;
        int py = this.height / 2 - 72;
        int by = py + 130;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("\u00A7cCancel"), btn -> close())
                .dimensions(cx - 114, by, 108, 24).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("\u00A7aYes, Restore"), btn -> doRestore())
                .dimensions(cx + 6, by, 108, 24).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, this.width, this.height, BG);

        int cx = this.width / 2;
        int pw = 300, ph = 168;
        int px = cx - pw / 2, py = this.height / 2 - 72;

        // Panel background — drawn FIRST so buttons remain visible
        ctx.fill(px, py, px + pw, py + ph, PANEL);
        ctx.fill(px, py, px + pw, py + 2, C_WARN);
        ctx.fill(px, py + ph - 1, px + pw, py + ph, BORDER);
        ctx.fill(px, py, px + 1, py + ph, BORDER);
        ctx.fill(px + pw - 1, py, px + pw, py + ph, BORDER);

        // Title
        ctx.drawCenteredTextWithShadow(textRenderer, "\u26A0 Confirm Restore \u26A0", cx, py + 12, C_WARN);

        // Backup name
        String name = backup.customName != null && !backup.customName.isEmpty()
                ? backup.customName : backup.displayName;
        ctx.drawCenteredTextWithShadow(textRenderer, "\u00A7f\"" + name + "\"", cx, py + 30, 0xFFFFFFFF);

        // Time and position
        ctx.drawCenteredTextWithShadow(textRenderer, backup.getFormattedTime(), cx, py + 44, 0xFF999999);
        String pos = String.format("Position: %.0f, %.0f, %.0f (%s)",
                backup.playerX, backup.playerY, backup.playerZ, backup.getShortDimension());
        ctx.drawCenteredTextWithShadow(textRenderer, pos, cx, py + 58, 0xFF888888);

        // Divider
        ctx.fill(px + 20, py + 73, px + pw - 20, py + 74, 0xFF333333);

        // Warning text — only 2 lines, well above the buttons
        ctx.drawCenteredTextWithShadow(textRenderer, "\u00A7cThis will overwrite your current world!", cx, py + 84, C_DANGER);
        ctx.drawCenteredTextWithShadow(textRenderer, "\u00A7cAll progress since this save will be lost.", cx, py + 98, C_DANGER);

        // Subtle hint below warnings, still above buttons
        ctx.drawCenteredTextWithShadow(textRenderer, "\u00A78You will be disconnected and must rejoin.", cx, py + 114, 0xFF555555);

        if (confirmed) {
            ctx.drawCenteredTextWithShadow(textRenderer, "\u00A7eRestoring...", cx, py + ph + 8, 0xFFFFFF00);
        }

        // Render widgets AFTER panel so buttons are visible
        for (var child : this.children()) {
            if (child instanceof net.minecraft.client.gui.Drawable drawable)
                drawable.render(ctx, mx, my, delta);
        }
    }

    private void doRestore() {
        if (confirmed) return;
        confirmed = true;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;

        BackupManager.setPendingRestore(backup);
        mc.setScreen(null);
        mc.world.disconnect(Text.literal("Restoring backup..."));
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(null);
        }
    }
}

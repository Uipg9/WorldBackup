package com.worldbackup.gui;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.config.WorldBackupConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class SettingsScreen extends Screen {

    private static final int BG     = 0xE8101020;
    private static final int PANEL  = 0xFF0D1B30;
    private static final int ACCENT = 0xFF44AAFF;
    private static final int BORDER = 0xFF2A3A5A;

    private final Screen parent;
    private WorldBackupConfig config;

    private boolean autoBackups;
    private int intervalMin;
    private boolean preDeathEnabled;
    private boolean warpEnabled;
    private int screenshotSec;
    private int maxAuto;
    private int maxPreDeath;
    private boolean firstBackup;

    public SettingsScreen(Screen parent) {
        super(Text.literal("Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        config = WorldBackupMod.getConfig();

        autoBackups     = config.enableAutoBackups;
        intervalMin     = config.backupIntervalMinutes;
        preDeathEnabled = config.enablePreDeathSnapshots;
        warpEnabled     = config.enableWarpSystem;
        screenshotSec   = config.screenshotCaptureIntervalSeconds;
        maxAuto         = config.maxAutoBackups;
        maxPreDeath     = config.maxPreDeathBackups;
        firstBackup     = config.enableFirstBackupOnJoin;

        buildWidgets();
    }

    private void buildWidgets() {
        this.clearChildren();

        int cx = this.width / 2;
        int y = 50;
        int gap = 24;

        addToggle(cx, y, "Auto-Backups", autoBackups, v -> { autoBackups = v; buildWidgets(); });
        y += gap;

        addCycler(cx, y, "Interval", intervalMin + " min",
                () -> { intervalMin = Math.max(1, intervalMin - 1); buildWidgets(); },
                () -> { intervalMin = Math.min(60, intervalMin + 1); buildWidgets(); });
        y += gap;

        addToggle(cx, y, "First Backup on Join", firstBackup, v -> { firstBackup = v; buildWidgets(); });
        y += gap;

        addToggle(cx, y, "Pre-Death Snapshots", preDeathEnabled, v -> { preDeathEnabled = v; buildWidgets(); });
        y += gap;

        addToggle(cx, y, "Warp System", warpEnabled, v -> { warpEnabled = v; buildWidgets(); });
        y += gap;

        addCycler(cx, y, "Screenshot Interval", screenshotSec + " sec",
                () -> { screenshotSec = Math.max(1, screenshotSec - 1); buildWidgets(); },
                () -> { screenshotSec = Math.min(30, screenshotSec + 1); buildWidgets(); });
        y += gap;

        addCycler(cx, y, "Max Auto-Saves", String.valueOf(maxAuto),
                () -> { maxAuto = Math.max(5, maxAuto - 5); buildWidgets(); },
                () -> { maxAuto = Math.min(200, maxAuto + 5); buildWidgets(); });
        y += gap;

        addCycler(cx, y, "Max Death Saves", String.valueOf(maxPreDeath),
                () -> { maxPreDeath = Math.max(5, maxPreDeath - 5); buildWidgets(); },
                () -> { maxPreDeath = Math.min(100, maxPreDeath + 5); buildWidgets(); });
        y += gap + 8;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Save & Close"), btn -> saveAndClose())
                .dimensions(cx - 60, y, 120, 20).build());
    }

    private void addToggle(int cx, int y, String label, boolean value, java.util.function.Consumer<Boolean> setter) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal(value ? "\u00A7aON" : "\u00A7cOFF"),
                btn -> setter.accept(!value)
        ).dimensions(cx + 40, y, 50, 18).build());
    }

    private void addCycler(int cx, int y, String label, String display, Runnable dec, Runnable inc) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal("<"), btn -> dec.run())
                .dimensions(cx + 40, y, 18, 18).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal(">"), btn -> inc.run())
                .dimensions(cx + 112, y, 18, 18).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, this.width, this.height, BG);

        for (var child : this.children()) {
            if (child instanceof net.minecraft.client.gui.Drawable drawable)
                drawable.render(ctx, mx, my, delta);
        }

        int cx = this.width / 2;

        ctx.fill(0, 0, width, 28, PANEL);
        ctx.fill(0, 27, width, 28, ACCENT);
        ctx.drawCenteredTextWithShadow(textRenderer, "\u2699 Settings", cx, 10, 0xFFFFFFFF);

        int y = 50, gap = 24;

        drawLabel(ctx, cx, y, "Auto-Backups");         y += gap;
        drawLabel(ctx, cx, y, "Interval");
        ctx.drawCenteredTextWithShadow(textRenderer, intervalMin + " min", cx + 89, y + 5, 0xFFFFFFFF);
        y += gap;
        drawLabel(ctx, cx, y, "First Backup on Join"); y += gap;
        drawLabel(ctx, cx, y, "Pre-Death Snapshots");  y += gap;
        drawLabel(ctx, cx, y, "Warp System");          y += gap;
        drawLabel(ctx, cx, y, "Screenshot Interval");
        ctx.drawCenteredTextWithShadow(textRenderer, screenshotSec + " sec", cx + 89, y + 5, 0xFFFFFFFF);
        y += gap;
        drawLabel(ctx, cx, y, "Max Auto-Saves");
        ctx.drawCenteredTextWithShadow(textRenderer, String.valueOf(maxAuto), cx + 89, y + 5, 0xFFFFFFFF);
        y += gap;
        drawLabel(ctx, cx, y, "Max Death Saves");
        ctx.drawCenteredTextWithShadow(textRenderer, String.valueOf(maxPreDeath), cx + 89, y + 5, 0xFFFFFFFF);
    }

    private void drawLabel(DrawContext ctx, int cx, int y, String text) {
        ctx.drawTextWithShadow(textRenderer, text, cx - 110, y + 5, 0xFFCCCCCC);
    }

    private void saveAndClose() {
        config.enableAutoBackups              = autoBackups;
        config.backupIntervalMinutes          = intervalMin;
        config.enablePreDeathSnapshots        = preDeathEnabled;
        config.enableWarpSystem               = warpEnabled;
        config.screenshotCaptureIntervalSeconds = screenshotSec;
        config.maxAutoBackups                 = maxAuto;
        config.maxPreDeathBackups             = maxPreDeath;
        config.enableFirstBackupOnJoin        = firstBackup;
        config.save();
        close();
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parent);
    }
}

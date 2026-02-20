package com.worldbackup.gui;

import com.worldbackup.WorldBackupClient;
import com.worldbackup.WorldBackupMod;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class ManualSaveScreen extends Screen {

    private static final int BG     = 0xE8101020;
    private static final int PANEL  = 0xFF0D1B30;
    private static final int ACCENT = 0xFF44AAFF;
    private static final int BORDER = 0xFF2A3A5A;

    private final Screen parent;
    private TextFieldWidget nameField;

    public ManualSaveScreen(Screen parent) {
        super(Text.literal("Create Save"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();

        int cx = this.width / 2;
        int cy = this.height / 2;

        nameField = new TextFieldWidget(this.textRenderer, cx - 100, cy - 10, 200, 20, Text.literal("Save Name"));
        nameField.setMaxLength(50);
        nameField.setPlaceholder(Text.literal("Enter save name..."));
        nameField.setFocused(true);
        this.addDrawableChild(nameField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("\u00A7aSave"), btn -> doSave())
                .dimensions(cx - 104, cy + 22, 100, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> close())
                .dimensions(cx + 4, cy + 22, 100, 20).build());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, this.width, this.height, BG);

        int cx = this.width / 2;
        int cy = this.height / 2;

        // Panel (draw BEFORE widgets)
        int pw = 260, ph = 100;
        int px = cx - pw / 2, py = cy - 50;
        ctx.fill(px, py, px + pw, py + ph, PANEL);
        ctx.fill(px, py, px + pw, py + 1, ACCENT);
        ctx.fill(px, py + ph - 1, px + pw, py + ph, BORDER);
        ctx.fill(px, py, px + 1, py + ph, BORDER);
        ctx.fill(px + pw - 1, py, px + pw, py + ph, BORDER);

        ctx.drawCenteredTextWithShadow(textRenderer, "Create Save Point", cx, py + 6, 0xFFFF9800);
        ctx.drawCenteredTextWithShadow(textRenderer, "Name your save (optional)", cx, py + 20, 0xFF888888);

        // Render widgets AFTER panel
        for (var child : this.children()) {
            if (child instanceof net.minecraft.client.gui.Drawable drawable)
                drawable.render(ctx, mx, my, delta);
        }
    }

    private void doSave() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) name = "Manual Save";

        WorldBackupClient.schedulePendingSave(name);

        if (this.client != null) this.client.setScreen(null);
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parent);
    }
}

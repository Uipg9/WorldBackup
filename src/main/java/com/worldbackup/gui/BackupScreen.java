package com.worldbackup.gui;

import com.worldbackup.WorldBackupMod;
import com.worldbackup.backup.BackupManager;
import com.worldbackup.backup.BackupMetadata;
import com.worldbackup.config.WorldBackupConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class BackupScreen extends Screen {

    // ═══════════════════ COLOUR PALETTE ═══════════════════
    private static final int BG           = 0xE8101020;
    private static final int HEADER_BG    = 0xFF0D1B30;
    private static final int PANEL_BG     = 0xC0182038;
    private static final int ACCENT       = 0xFF44AAFF;
    private static final int BORDER_CLR   = 0xFF2A3A5A;
    private static final int C_AUTO       = 0xFF4CAF50;
    private static final int C_MANUAL     = 0xFF2196F3;
    private static final int C_DEATH      = 0xFFF44336;
    private static final int C_FUTURE     = 0xFF9C27B0;

    // ═══════════════════ LAYOUT ═══════════════════
    private static final int HEADER_H  = 28;
    private static final int TAB_H     = 24;
    private static final int FOOTER_H  = 34;
    private static final int PREVIEW_W = 280;
    private static final int PREVIEW_H = 158;
    private static final int ARROW_SZ  = 24;

    // ═══════════════════ TABS ═══════════════════
    private enum Tab {
        ALL("All", 0xFFCCCCCC, null),
        AUTO("Auto", C_AUTO, BackupMetadata.BackupType.AUTO),
        MANUAL("Manual", C_MANUAL, BackupMetadata.BackupType.MANUAL),
        DEATHS("Deaths", C_DEATH, BackupMetadata.BackupType.PRE_DEATH),
        PRIOR("Prior", C_FUTURE, BackupMetadata.BackupType.FUTURE);
        final String label;
        final int color;
        final BackupMetadata.BackupType filter;
        Tab(String l, int c, BackupMetadata.BackupType f) { label = l; color = c; filter = f; }
    }

    // ═══════════════════ STATE ═══════════════════
    private Tab currentTab = Tab.ALL;
    private List<BackupMetadata> allBackups  = new ArrayList<>();
    private List<BackupMetadata> filtered    = new ArrayList<>();
    private int idx = 0;
    private String worldName = "";
    private long lastLoadTime = 0;

    // Texture cache
    private record Tex(Identifier id, int w, int h) {}
    private final Map<String, Tex> texCache = new HashMap<>();

    // Hit-boxes populated each frame
    private final int[][] tabBox = new int[Tab.values().length][4];
    private int[] arrowL = new int[4], arrowR = new int[4];
    private record Btn(int x, int y, int w, int h, String label, int col, Runnable act) {}
    private final List<Btn> footBtns = new ArrayList<>();

    // Delete dialog
    private boolean confirmOpen = false;
    private int[] confirmYes = new int[4], confirmNo = new int[4];

    // Tab counts
    private final int[] tabCounts = new int[Tab.values().length];

    // ═══════════════════ CTOR / LIFECYCLE ═══════════════════

    public BackupScreen() { super(Text.literal("World Backup")); }

    @Override
    protected void init() {
        super.init();
        loadBackups();
        buildFooter();
    }

    private void loadBackups() {
        long now = System.currentTimeMillis();
        if (now - lastLoadTime < 500 && !allBackups.isEmpty()) return;
        lastLoadTime = now;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getServer() != null) {
            worldName = mc.getServer().getSaveProperties().getLevelName();
        } else if (mc.getCurrentServerEntry() != null) {
            worldName = mc.getCurrentServerEntry().name;
        } else {
            worldName = "unknown";
        }

        allBackups = BackupManager.loadAllBackups(worldName);
        allBackups.sort(Comparator.comparingLong(b -> -b.timestamp));

        for (int i = 0; i < Tab.values().length; i++) {
            Tab t = Tab.values()[i];
            tabCounts[i] = t.filter == null ? allBackups.size()
                    : (int) allBackups.stream().filter(b -> b.type == t.filter).count();
        }
        applyFilter();
    }

    private void applyFilter() {
        filtered = currentTab.filter == null ? new ArrayList<>(allBackups)
                : allBackups.stream().filter(b -> b.type == currentTab.filter)
                  .collect(java.util.stream.Collectors.toList());
        if (idx >= filtered.size()) idx = Math.max(0, filtered.size() - 1);
    }

    private void buildFooter() {
        footBtns.clear();
        boolean warp = WorldBackupMod.getConfig().enableWarpSystem;
        int n = warp ? 4 : 3;
        int bw = 78, bh = 20, gap = 6;
        int totalW = n * bw + (n - 1) * gap;
        int sx = (this.width - totalW) / 2;
        int by = this.height - FOOTER_H + 7;

        footBtns.add(new Btn(sx, by, bw, bh, "+ New Save", 0xFFFF9800, this::openManualSave)); sx += bw + gap;
        footBtns.add(new Btn(sx, by, bw, bh, "Restore",    C_AUTO,     this::openRestore));    sx += bw + gap;
        if (warp) { footBtns.add(new Btn(sx, by, bw, bh, "Warp", C_MANUAL, this::doWarp));     sx += bw + gap; }
        footBtns.add(new Btn(sx, by, bw, bh, "Delete",     C_DEATH,    this::askDelete));
    }

    @Override
    public void removed() {
        super.removed();
        for (Tex t : texCache.values())
            MinecraftClient.getInstance().getTextureManager().destroyTexture(t.id);
        texCache.clear();
    }

    // ═══════════════════ RENDER ═══════════════════

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        // We draw our own background to avoid the blur crash
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, this.width, this.height, BG);
        drawHeader(ctx, mx, my);
        drawTabs(ctx, mx, my);
        if (filtered.isEmpty()) drawEmpty(ctx);
        else { drawGallery(ctx, mx, my); drawInfo(ctx); }
        drawFooter(ctx, mx, my);
        if (confirmOpen) drawConfirm(ctx, mx, my);
    }

    // ─── header ───
    private void drawHeader(DrawContext ctx, int mx, int my) {
        ctx.fill(0, 0, width, HEADER_H, HEADER_BG);
        ctx.fill(0, HEADER_H - 1, width, HEADER_H, ACCENT);
        ctx.drawTextWithShadow(textRenderer, "WORLD BACKUP", 8, (HEADER_H - 8) / 2, 0xFFFFFFFF);

        // settings gear
        String stxt = "\u2699";
        int sw = textRenderer.getWidth(stxt);
        int sx = width - sw - 22;
        boolean sh = mx >= sx - 2 && mx <= sx + sw + 2 && my >= 2 && my < HEADER_H - 2;
        ctx.drawTextWithShadow(textRenderer, stxt, sx, (HEADER_H - 8) / 2, sh ? ACCENT : 0xFFAAAAAA);

        // close
        int cx = width - 12;
        boolean ch = mx >= cx - 4 && mx <= cx + 10 && my >= 2 && my < HEADER_H - 2;
        ctx.drawTextWithShadow(textRenderer, "\u2715", cx, (HEADER_H - 8) / 2, ch ? 0xFFFF4444 : 0xFFAAAAAA);
    }

    // ─── tabs ───
    private void drawTabs(DrawContext ctx, int mx, int my) {
        int ty = HEADER_H + 2, tx = 6;
        ctx.fill(0, HEADER_H, width, HEADER_H + TAB_H + 4, 0xC0101828);
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            String lbl = t.label + " (" + tabCounts[i] + ")";
            int lw = textRenderer.getWidth(lbl), tw = lw + 12;
            boolean sel = t == currentTab;
            boolean hov = mx >= tx && mx < tx + tw && my >= ty && my < ty + TAB_H;
            if (sel) {
                ctx.fill(tx, ty, tx + tw, ty + TAB_H, 0x30FFFFFF);
                ctx.fill(tx, ty + TAB_H - 2, tx + tw, ty + TAB_H, t.color);
            } else if (hov) ctx.fill(tx, ty, tx + tw, ty + TAB_H, 0x15FFFFFF);
            int tc = sel ? 0xFFFFFFFF : hov ? 0xFFCCCCCC : 0xFF777777;
            ctx.drawCenteredTextWithShadow(textRenderer, lbl, tx + tw / 2, ty + (TAB_H - 8) / 2, tc);
            tabBox[i] = new int[]{tx, ty, tx + tw, ty + TAB_H};
            tx += tw + 4;
        }
    }

    // ─── gallery ───
    private void drawGallery(DrawContext ctx, int mx, int my) {
        if (idx >= filtered.size()) return;
        BackupMetadata bk = filtered.get(idx);

        int top = HEADER_H + TAB_H + 8;
        int px = (width - PREVIEW_W) / 2, py = top + 4;

        // border
        ctx.fill(px - 2, py - 2, px + PREVIEW_W + 2, py + PREVIEW_H + 2, BORDER_CLR);
        ctx.fill(px - 1, py - 1, px + PREVIEW_W + 1, py + PREVIEW_H + 1, 0xFF000000);

        // screenshot or placeholder
        Tex tex = loadTex(bk);
        if (tex != null) {
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex.id,
                    px, py, 0f, 0f, PREVIEW_W, PREVIEW_H, PREVIEW_W, PREVIEW_H);
        } else {
            ctx.fill(px, py, px + PREVIEW_W, py + PREVIEW_H, 0xFF1A1A2E);
            ctx.drawCenteredTextWithShadow(textRenderer, "No Preview",
                    px + PREVIEW_W / 2, py + PREVIEW_H / 2 - 4, 0xFF555555);
        }
        // category bar
        ctx.fill(px, py, px + PREVIEW_W, py + 2, catColor(bk.type));

        // left arrow
        int ay = py + PREVIEW_H / 2 - ARROW_SZ / 2;
        int alx = px - ARROW_SZ - 12;
        boolean le = idx > 0;
        boolean lh = le && mx >= alx && mx < alx + ARROW_SZ && my >= ay && my < ay + ARROW_SZ;
        arrowL = new int[]{alx, ay, alx + ARROW_SZ, ay + ARROW_SZ};
        if (le) {
            ctx.fill(alx, ay, alx + ARROW_SZ, ay + ARROW_SZ, lh ? 0x40FFFFFF : 0x20FFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, "\u25C4",
                    alx + ARROW_SZ / 2, ay + (ARROW_SZ - 8) / 2, lh ? 0xFFFFFFFF : 0xFFAAAAAA);
        }

        // right arrow
        int arx = px + PREVIEW_W + 12;
        boolean re = idx < filtered.size() - 1;
        boolean rh = re && mx >= arx && mx < arx + ARROW_SZ && my >= ay && my < ay + ARROW_SZ;
        arrowR = new int[]{arx, ay, arx + ARROW_SZ, ay + ARROW_SZ};
        if (re) {
            ctx.fill(arx, ay, arx + ARROW_SZ, ay + ARROW_SZ, rh ? 0x40FFFFFF : 0x20FFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, "\u25BA",
                    arx + ARROW_SZ / 2, ay + (ARROW_SZ - 8) / 2, rh ? 0xFFFFFFFF : 0xFFAAAAAA);
        }
    }

    // ─── info text ───
    private void drawInfo(DrawContext ctx) {
        if (idx >= filtered.size()) return;
        BackupMetadata bk = filtered.get(idx);
        int y = HEADER_H + TAB_H + 8 + 4 + PREVIEW_H + 8;
        int cx = width / 2;

        String name = (bk.customName != null && !bk.customName.isEmpty())
                ? bk.customName + " \u2014 " + prettyType(bk.type) : bk.displayName;
        ctx.drawCenteredTextWithShadow(textRenderer, name, cx, y, catColor(bk.type));

        String dim = bk.dimension.contains(":") ? bk.dimension.substring(bk.dimension.indexOf(':') + 1) : bk.dimension;
        String info = relTime(bk.timestamp) + "  \u00B7  "
                + String.format("%.0f, %.0f, %.0f", bk.playerX, bk.playerY, bk.playerZ)
                + "  \u00B7  " + dim;
        ctx.drawCenteredTextWithShadow(textRenderer, info, cx, y + 12, 0xFF999999);

        ctx.drawCenteredTextWithShadow(textRenderer, (idx + 1) + " / " + filtered.size(),
                cx, y + 24, 0xFF666666);
    }

    // ─── empty state ───
    private void drawEmpty(DrawContext ctx) {
        int cx = width / 2, cy = height / 2 - 16;
        ctx.drawCenteredTextWithShadow(textRenderer, "No Saves Yet", cx, cy, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, "Press K for a quick save, or wait for auto-backup", cx, cy + 14, 0xFF666666);
        ctx.drawCenteredTextWithShadow(textRenderer, "Your first auto-save will be created shortly", cx, cy + 26, 0xFF555555);
    }

    // ─── footer ───
    private void drawFooter(DrawContext ctx, int mx, int my) {
        int fy = height - FOOTER_H;
        ctx.fill(0, fy, width, height, HEADER_BG);
        ctx.fill(0, fy, width, fy + 1, BORDER_CLR);
        for (Btn b : footBtns) {
            boolean dis = filtered.isEmpty() && !b.label.equals("+ New Save");
            boolean hov = !dis && mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h;
            ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, dis ? 0x30333333 : hov ? brighten(b.col, .3f) : darken(b.col, .4f));
            border(ctx, b.x, b.y, b.w, b.h, dis ? 0x40555555 : b.col);
            ctx.drawCenteredTextWithShadow(textRenderer, b.label, b.x + b.w / 2, b.y + (b.h - 8) / 2,
                    dis ? 0xFF555555 : hov ? 0xFFFFFFFF : 0xFFDDDDDD);
        }
    }

    // ─── delete dialog ───
    private void drawConfirm(DrawContext ctx, int mx, int my) {
        ctx.fill(0, 0, width, height, 0xA0000000);
        int dw = 220, dh = 80;
        int dx = (width - dw) / 2, dy = (height - dh) / 2;
        ctx.fill(dx, dy, dx + dw, dy + dh, 0xFF1A1A2E);
        border(ctx, dx, dy, dw, dh, C_DEATH);
        ctx.drawCenteredTextWithShadow(textRenderer, "Delete this backup?", dx + dw / 2, dy + 10, 0xFFFF4444);
        ctx.drawCenteredTextWithShadow(textRenderer, "This cannot be undone.", dx + dw / 2, dy + 24, 0xFF999999);

        int bw = 70, bh = 18, by = dy + dh - bh - 10;
        int noX = dx + dw / 2 - bw - 8, yesX = dx + dw / 2 + 8;
        boolean nh = hit(mx, my, noX, by, bw, bh), yh = hit(mx, my, yesX, by, bw, bh);
        ctx.fill(noX, by, noX + bw, by + bh, nh ? 0x40AAAAAA : 0x20AAAAAA);
        border(ctx, noX, by, bw, bh, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, "Cancel", noX + bw / 2, by + 5, 0xFFCCCCCC);
        ctx.fill(yesX, by, yesX + bw, by + bh, yh ? 0x60FF4444 : 0x30FF4444);
        border(ctx, yesX, by, bw, bh, C_DEATH);
        ctx.drawCenteredTextWithShadow(textRenderer, "Delete", yesX + bw / 2, by + 5, 0xFFFF6666);
        confirmNo  = new int[]{noX, by, noX + bw, by + bh};
        confirmYes = new int[]{yesX, by, yesX + bw, by + bh};
    }

    // ═══════════════════ INPUT ═══════════════════

    @Override
    public boolean mouseClicked(Click click, boolean bl) {
        int button = click.button();
        int mx = (int) click.x(), my = (int) click.y();
        if (button != 0) return super.mouseClicked(click, bl);

        if (confirmOpen) {
            if (in(mx, my, confirmYes)) { doDelete(); confirmOpen = false; return true; }
            if (in(mx, my, confirmNo))  { confirmOpen = false; return true; }
            confirmOpen = false; return true;
        }

        // settings gear
        String stxt = "\u2699";
        int sw = textRenderer.getWidth(stxt), sx = width - sw - 22;
        if (mx >= sx - 2 && mx <= sx + sw + 2 && my >= 2 && my < HEADER_H - 2) { openSettings(); return true; }

        // close
        int cx = width - 12;
        if (mx >= cx - 4 && mx <= cx + 10 && my >= 2 && my < HEADER_H - 2) { close(); return true; }

        // tabs
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++)
            if (in(mx, my, tabBox[i])) { currentTab = tabs[i]; applyFilter(); return true; }

        // arrows
        if (idx > 0 && in(mx, my, arrowL)) { idx--; return true; }
        if (idx < filtered.size() - 1 && in(mx, my, arrowR)) { idx++; return true; }

        // footer
        for (Btn b : footBtns) {
            if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) {
                boolean dis = filtered.isEmpty() && !b.label.equals("+ New Save");
                if (!dis) { b.act.run(); return true; }
            }
        }
        return super.mouseClicked(click, bl);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        int key = keyInput.key();
        if (confirmOpen) { if (key == 256) confirmOpen = false; return true; }
        if (key == 263 && idx > 0)                      { idx--; return true; }
        if (key == 262 && idx < filtered.size() - 1)    { idx++; return true; }
        return super.keyPressed(keyInput);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (confirmOpen) return true;
        if (v > 0 && idx > 0)                     { idx--; return true; }
        if (v < 0 && idx < filtered.size() - 1)   { idx++; return true; }
        return super.mouseScrolled(mx, my, h, v);
    }

    // ═══════════════════ ACTIONS ═══════════════════

    private void openManualSave()  { client.setScreen(new ManualSaveScreen(this)); }
    private void openRestore()     { if (cur() != null) client.setScreen(new RestoreScreen(cur(), worldName)); }
    private void openSettings()    { client.setScreen(new SettingsScreen(this)); }
    private void askDelete()       { if (cur() != null) confirmOpen = true; }

    private void doWarp() {
        BackupMetadata bk = cur();
        if (bk == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getServer() == null) return;
        mc.getServer().execute(() -> BackupManager.warpToBackup(mc.getServer(), bk));
        close();
    }

    private void doDelete() {
        BackupMetadata bk = cur();
        if (bk == null) return;
        BackupManager.deleteBackup(worldName, bk.backupDirName);
        Tex rem = texCache.remove(bk.backupDirName);
        if (rem != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(rem.id);
        lastLoadTime = 0;
        loadBackups();
    }

    // ═══════════════════ HELPERS ═══════════════════

    private BackupMetadata cur() {
        return (idx >= 0 && idx < filtered.size()) ? filtered.get(idx) : null;
    }

    private Tex loadTex(BackupMetadata bk) {
        String key = bk.backupDirName;
        if (texCache.containsKey(key)) return texCache.get(key);
        Path p = BackupManager.getBackupsDir(worldName).resolve(bk.backupDirName).resolve("screenshot.png");
        if (!Files.exists(p)) return null;
        try (InputStream is = Files.newInputStream(p)) {
            NativeImage img = NativeImage.read(is);
            NativeImageBackedTexture t = new NativeImageBackedTexture(() -> "wb_" + key, img);
            Identifier id = Identifier.of("worldbackup", "thumb_" + san(key));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, t);
            Tex info = new Tex(id, img.getWidth(), img.getHeight());
            texCache.put(key, info);
            return info;
        } catch (Exception e) {
            return null;
        }
    }

    private static int catColor(BackupMetadata.BackupType t) {
        return switch (t) { case AUTO -> C_AUTO; case MANUAL -> C_MANUAL; case PRE_DEATH -> C_DEATH; case FUTURE -> C_FUTURE; };
    }

    private static String prettyType(BackupMetadata.BackupType t) {
        return switch (t) { case AUTO -> "Auto"; case MANUAL -> "Manual"; case PRE_DEATH -> "Death"; case FUTURE -> "Prior"; };
    }

    private static String relTime(long ts) {
        long d = (System.currentTimeMillis() - ts) / 1000;
        if (d < 0) return "just now";
        if (d < 60) return d + "s ago";
        if (d < 3600) return (d / 60) + "m ago";
        if (d < 86400) return (d / 3600) + "h ago";
        return (d / 86400) + "d ago";
    }

    private static boolean in(int mx, int my, int[] b) {
        return b != null && b.length >= 4 && mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3];
    }
    private static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void border(DrawContext c, int x, int y, int w, int h, int col) {
        c.fill(x, y, x + w, y + 1, col);
        c.fill(x, y + h - 1, x + w, y + h, col);
        c.fill(x, y, x + 1, y + h, col);
        c.fill(x + w - 1, y, x + w, y + h, col);
    }

    private static int brighten(int c, float a) {
        int al = (c >> 24) & 0xFF;
        return (al << 24) | (clamp((c >> 16 & 0xFF) * (1 + a)) << 16) | (clamp((c >> 8 & 0xFF) * (1 + a)) << 8) | clamp((c & 0xFF) * (1 + a));
    }
    private static int darken(int c, float a) {
        int al = (c >> 24) & 0xFF;
        return (al << 24) | (clamp((c >> 16 & 0xFF) * (1 - a)) << 16) | (clamp((c >> 8 & 0xFF) * (1 - a)) << 8) | clamp((c & 0xFF) * (1 - a));
    }
    private static int clamp(float v) { return Math.min(255, Math.max(0, (int) v)); }
    private static String san(String s) { return s.replaceAll("[^a-zA-Z0-9_]", "_").toLowerCase(); }
}

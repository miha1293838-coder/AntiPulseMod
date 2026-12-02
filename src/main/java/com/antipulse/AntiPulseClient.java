package com.antipulse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.*;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.particle.*;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.*;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;

public class AntiPulseClient implements ClientModInitializer {
    public static final Mod[] MODS = new Mod[64];
    private static final boolean[] KEYS = new boolean[512];
    private static final Path CFG = MinecraftClient.getInstance().runDirectory.toPath().resolve("antipulse.txt");

    @Override
    public void onInitializeClient() {
        Mod[] all = {
            new Watermark(), new ArrayListMod(), new Coords(), new FpsPing(),
            new SpeedHud(), new WorldSnow(), new BiomeHud(), new DeathCoords(),
            new TargetHud(), new ArmorHud(), new Totems(), new Keystrokes(),
            new Crosshair(), new ReachHud(), new HandItems(), new PotionHud(),
            new CsKnife(), new KnifeInspect(), new SpinSwing(), new KnifePullSound(),
            new HitSound(), new KillSound(), new ClickSound(), new HurtSound(),
            new ChinaHat(), new Wings(), new AuraRing(), new TargetHalo(),
            new JumpCircles(), new Trails(), new DoubleHat(), new FeetSpiral(),
            new HitParticles(), new EnchantHits(), new HeartHits(), new FlameHits(),
            new SoulHits(), new TotemHits(), new PortalHits(), new NoteHits(),
            new FlameTrail(), new SnowTrail(), new SoulTrail(), new PortalAura(),
            new SparkleAura(), new DragonAura(), new CherryTrail(), new BubbleTrail(),
            new Fullbright(), new Zoom(), new SuperZoom(), new AutoSprint(),
            new DynamicFov(), new ScreenSnow(), new CleanHud(), new CenterTag(),
            new RainbowGui(), new MiniHud(), new LowHealthAlert(), new HudBg(),
            new HungerAlert(), new ArmorAlert(), new PingAlert(), new SessionTime()
        };
        System.arraycopy(all, 0, MODS, 0, 64);
        loadCfg();

        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> saveCfg());

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.world == null) return;
            long win = mc.getWindow().getHandle();
            if (mc.currentScreen == null && InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_RIGHT_SHIFT)) mc.setScreen(new Gui());
            for (Mod m : MODS) {
                if (m.key > 0 && mc.currentScreen == null) {
                    boolean p = InputUtil.isKeyPressed(win, m.key);
                    if (m.hold) m.on = p; else if (p && !KEYS[m.key]) { m.toggle(); saveCfg(); }
                    KEYS[m.key] = p;
                }
                if (m.on) try { m.tick(); } catch (Exception ignored) {}
            }
        });

        HudRenderCallback.EVENT.register((ctx, tc) -> {
            var mc = MinecraftClient.getInstance();
            if (mc.player != null && !mc.options.hudHidden)
                for (Mod m : MODS) if (m.on) try { m.hud(ctx); } catch (Exception ignored) {}
        });

        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            var mc = MinecraftClient.getInstance();
            if (mc.player != null && mc.world != null)
                for (Mod m : MODS) if (m.on) try { m.world(ctx); } catch (Exception ignored) {}
        });
    }

    public static boolean isModOn(String name) {
        for (Mod m : MODS) if (m != null && m.name.equals(name)) return m.on;
        return false;
    }

    static void saveCfg() {
        try {
            StringBuilder sb = new StringBuilder();
            for (Mod m : MODS) sb.append(m.name).append("=").append(m.on ? 1 : 0).append(":").append(m.key).append("\n");
            Files.writeString(CFG, sb.toString());
        } catch (Exception ignored) {}
    }

    static void loadCfg() {
        try {
            if (!Files.exists(CFG)) return;
            for (String line : Files.readAllLines(CFG)) {
                String[] p = line.split("=");
                if (p.length != 2) continue;
                String[] v = p[1].split(":");
                for (Mod m : MODS) if (m.name.equals(p[0])) {
                    m.on = "1".equals(v[0]);
                    if (v.length > 1) m.key = Integer.parseInt(v[1]);
                }
            }
        } catch (Exception ignored) {}
    }

    static int themeColor() {
        if (isModOn("RainbowTheme"))
            return MathHelper.hsvToRgb((System.currentTimeMillis() % 3000) / 3000f, 0.85f, 1f) | 0xFF000000;
        return 0xFFFF4444;
    }

    static abstract class Mod {
        final MinecraftClient mc = MinecraftClient.getInstance();
        final String name; int key; boolean on, hold;
        Mod(String n, int k, boolean def, boolean h) { name = n; key = k; on = def; hold = h; }
        void toggle() {
            on = !on;
            if (isModOn("ClickSound") && mc.player != null)
                mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, on ? 1.4f : 0.9f);
            if (on) enable(); else disable();
        }
        void enable() {} void disable() {} void tick() {} void hud(DrawContext c) {} void world(WorldRenderContext c) {}
    }

    static class Gui extends Screen {
        Mod bind = null;
        Gui() { super(Text.literal("GUI")); }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            renderBackground(c, mx, my, d);
            int col = themeColor(), cols = 8, w = 74, h = 15;
            int startX = Math.max(4, (width - cols * (w + 3)) / 2);
            String[] titles = {"HUD", "COMBAT", "CS/SOUND", "3D", "HITS", "AURAS", "VIEW", "MISC"};
            for (int colIdx = 0; colIdx < cols; colIdx++) {
                int x = startX + colIdx * (w + 3), y = 18;
                c.fill(x, y, x + w, y + 16, col);
                c.drawCenteredTextWithShadow(textRenderer, titles[colIdx], x + w / 2, y + 4, -1);
                for (int i = 0; i < 8; i++) {
                    Mod m = MODS[colIdx * 8 + i]; y += h;
                    c.fill(x, y, x + w, y + h, m.on ? 0xDD351515 : 0xDD121212);
                    String lbl = bind == m ? "Key..." : (m.name.length() > 10 ? m.name.substring(0, 10) : m.name);
                    c.drawTextWithShadow(textRenderer, lbl, x + 3, y + 4, m.on ? col : -1);
                }
            }
        }
        @Override public boolean mouseClicked(double mx, double my, int b) {
            int cols = 8, w = 74, h = 15, startX = Math.max(4, (width - cols * (w + 3)) / 2);
            for (int colIdx = 0; colIdx < cols; colIdx++) {
                int x = startX + colIdx * (w + 3), y = 18;
                for (int i = 0; i < 8; i++) {
                    Mod m = MODS[colIdx * 8 + i]; y += h;
                    if (mx >= x && mx <= x + w && my >= y && my < y + h) {
                        if (b == 0) { m.toggle(); saveCfg(); } else bind = m;
                        return true;
                    }
                }
            }
            return super.mouseClicked(mx, my, b);
        }
        @Override public boolean keyPressed(int k, int s, int m) {
            if (bind != null) { bind.key = k == GLFW.GLFW_KEY_ESCAPE ? -1 : k; bind = null; saveCfg(); return true; }
            return super.keyPressed(k, s, m);
        }
        @Override public boolean shouldPause() { return false; }
    }
        // 1. HUD
    static class Watermark extends Mod {
        Watermark() { super("Watermark", 0, true, false); }
        @Override void hud(DrawContext c) {
            String t = "AntiPulse CS 1.21.4";
            if (isModOn("HudBackground")) c.fill(3, 3, 7 + mc.textRenderer.getWidth(t), 15, 0x80000000);
            c.drawTextWithShadow(mc.textRenderer, t, 5, 5, themeColor());
        }
    }
    static class ArrayListMod extends Mod {
        ArrayListMod() { super("ArrayList", 0, true, false); }
        @Override void hud(DrawContext c) {
            int sw = mc.getWindow().getScaledWidth(), y = 5, col = themeColor();
            for (Mod m : MODS) if (m.on) {
                int w = mc.textRenderer.getWidth(m.name);
                if (isModOn("HudBackground")) c.fill(sw - w - 8, y - 1, sw - 3, y + 9, 0x80000000);
                c.drawTextWithShadow(mc.textRenderer, m.name, sw - w - 6, y, col);
                y += 10;
            }
        }
    }
    static class Coords extends Mod {
        Coords() { super("Coords", 0, true, false); }
        @Override void hud(DrawContext c) {
            c.drawTextWithShadow(mc.textRenderer, String.format("XYZ: %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ()), 5, 17, -1);
        }
    }
    static class FpsPing extends Mod {
        FpsPing() { super("FPS & Ping", 0, true, false); }
        @Override void hud(DrawContext c) {
            PlayerListEntry e = mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null;
            c.drawTextWithShadow(mc.textRenderer, "FPS: " + mc.getCurrentFps() + " | " + (e != null ? e.getLatency() : 0) + "ms", 5, 28, 0xFFCCCCCC);
        }
    }
    static class SpeedHud extends Mod {
        SpeedHud() { super("SpeedBPS", 0, true, false); }
        @Override void hud(DrawContext c) {
            double bps = Math.hypot(mc.player.getX() - mc.player.prevX, mc.player.getZ() - mc.player.prevZ) * 20;
            c.drawTextWithShadow(mc.textRenderer, String.format("%.1f b/s", bps), 5, 39, 0xFFAAAAAA);
        }
    }
    static class WorldSnow extends Mod {
        WorldSnow() { super("WorldSnow", 0, true, false); }
        @Override void tick() {
            for (int i = 0; i < 18; i++)
                mc.world.addParticle(ParticleTypes.SNOWFLAKE, mc.player.getX() + (Math.random() - 0.5) * 24, mc.player.getY() + 2 + Math.random() * 10, mc.player.getZ() + (Math.random() - 0.5) * 24, 0, -0.05, 0);
        }
    }
    static class BiomeHud extends Mod {
        BiomeHud() { super("Dimension", 0, false, false); }
        @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, mc.world.getRegistryKey().getValue().getPath(), 5, 61, 0xFFAAAAAA); }
    }
    static class DeathCoords extends Mod {
        boolean d = false;
        DeathCoords() { super("DeathCoords", 0, true, false); }
        @Override void tick() {
            if (!mc.player.isAlive() && !d) { d = true; mc.player.sendMessage(Text.literal(String.format("§c[Death] %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ())), false); }
            else if (mc.player.isAlive()) d = false;
        }
    }

    // 2. COMBAT
    static class TargetHud extends Mod {
        PlayerEntity t; long time;
        TargetHud() { super("TargetHUD", GLFW.GLFW_KEY_J, true, false); }
        @Override void tick() {
            if (mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() instanceof PlayerEntity p) { t = p; time = System.currentTimeMillis(); }
            if (System.currentTimeMillis() - time > 3000) t = null;
        }
        @Override void hud(DrawContext c) {
            if (t != null && t.isAlive()) {
                int x = mc.getWindow().getScaledWidth() / 2 + 10, y = mc.getWindow().getScaledHeight() / 2 + 10;
                c.fill(x, y, x + 105, y + 22, 0x90151515);
                c.drawTextWithShadow(mc.textRenderer, t.getName().getString() + " " + (int) t.getHealth() + "HP", x + 4, y + 7, -1);
            }
        }
    }
    static class ArmorHud extends Mod {
        ArmorHud() { super("ArmorHUD", GLFW.GLFW_KEY_K, true, false); }
        @Override void hud(DrawContext c) {
            int x = mc.getWindow().getScaledWidth() / 2 + 10, y = mc.getWindow().getScaledHeight() - 55;
            for (int i = 3; i >= 0; i--) { ItemStack s = mc.player.getInventory().getArmorStack(i); if (!s.isEmpty()) { c.drawItem(s, x, y); x += 16; } }
        }
    }
    static class Totems extends Mod {
        Totems() { super("Totems", GLFW.GLFW_KEY_V, true, false); }
        @Override void hud(DrawContext c) {
            int cnt = 0; for (int i = 0; i < mc.player.getInventory().size(); i++) if (mc.player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) cnt += mc.player.getInventory().getStack(i).getCount();
            if (cnt > 0) { int x = mc.getWindow().getScaledWidth() / 2 - 8, y = mc.getWindow().getScaledHeight() - 68; c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), x, y); c.drawTextWithShadow(mc.textRenderer, "" + cnt, x + 14, y + 6, 0xFFFFD700); }
        }
    }
    static class Keystrokes extends Mod {
        Keystrokes() { super("Keystrokes", GLFW.GLFW_KEY_L, false, false); }
        @Override void hud(DrawContext c) {
            k(c, "W", 28, 80, mc.options.forwardKey.isPressed()); k(c, "A", 8, 100, mc.options.leftKey.isPressed());
            k(c, "S", 28, 100, mc.options.backKey.isPressed()); k(c, "D", 48, 100, mc.options.rightKey.isPressed());
        }
        void k(DrawContext c, String s, int x, int y, boolean p) { c.fill(x, y, x + 18, y + 18, p ? themeColor() : 0x80101010); c.drawTextWithShadow(mc.textRenderer, s, x + 6, y + 5, -1); }
    }
    static class Crosshair extends Mod {
        Crosshair() { super("Crosshair+", 0, false, false); }
        @Override void hud(DrawContext c) { int cx = mc.getWindow().getScaledWidth() / 2, cy = mc.getWindow().getScaledHeight() / 2; c.fill(cx - 5, cy, cx + 6, cy + 1, themeColor()); c.fill(cx, cy - 5, cx + 1, cy + 6, themeColor()); }
    }
    static class ReachHud extends Mod {
        ReachHud() { super("TargetDist", 0, false, false); }
        @Override void hud(DrawContext c) { if (mc.crosshairTarget instanceof EntityHitResult h) c.drawTextWithShadow(mc.textRenderer, String.format("%.1fm", mc.player.distanceTo(h.getEntity())), mc.getWindow().getScaledWidth() / 2 + 8, mc.getWindow().getScaledHeight() / 2 - 10, themeColor()); }
    }
    static class HandItems extends Mod {
        HandItems() { super("HandCount", 0, false, false); }
        @Override void hud(DrawContext c) { ItemStack s = mc.player.getMainHandStack(); if (!s.isEmpty()) c.drawTextWithShadow(mc.textRenderer, s.getName().getString() + " x" + s.getCount(), mc.getWindow().getScaledWidth() / 2 - 40, mc.getWindow().getScaledHeight() - 78, -1); }
    }
    static class PotionHud extends Mod {
        PotionHud() { super("Potions", 0, true, false); }
        @Override void hud(DrawContext c) { int y = mc.getWindow().getScaledHeight() - 25; for (StatusEffectInstance e : mc.player.getStatusEffects()) { c.drawTextWithShadow(mc.textRenderer, e.getEffectType().value().getName().getString() + " " + (e.getDuration() / 20) + "s", 5, y, -1); y -= 10; } }
    }

    // 3. CS & SOUNDS
    static class CsKnife extends Mod { CsKnife() { super("CS_Knife", 0, true, false); } }
    static class KnifeInspect extends Mod { KnifeInspect() { super("KnifeInspect", GLFW.GLFW_KEY_F, false, true); } }
    static class SpinSwing extends Mod { SpinSwing() { super("SpinSwing", 0, true, false); } }
    static class KnifePullSound extends Mod {
        int lastSlot = -1;
        KnifePullSound() { super("KnifeSound", 0, true, false); }
        @Override void tick() {
            int slot = mc.player.getInventory().selectedSlot;
            if (slot != lastSlot) { lastSlot = slot; if (mc.player.getMainHandStack().getItem() instanceof SwordItem) mc.player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 0.8f, 1.6f); }
        }
    }
    static class HitSound extends Mod {
        long cd = 0; HitSound() { super("HitSound", 0, true, false); }
        @Override void tick() { if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult && System.currentTimeMillis() - cd > 250) { cd = System.currentTimeMillis(); mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f); } }
    }
    static class KillSound extends Mod {
        long cd = 0; KillSound() { super("BellHit", 0, false, false); }
        @Override void tick() { if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult && System.currentTimeMillis() - cd > 300) { cd = System.currentTimeMillis(); mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.9f, 1.8f); } }
    }
    static class ClickSound extends Mod { ClickSound() { super("ClickSound", 0, true, false); } }
    static class HurtSound extends Mod {
        int lastHp = 20; HurtSound() { super("OofSound", 0, false, false); }
        @Override void tick() { int hp = (int) mc.player.getHealth(); if (hp < lastHp) mc.player.playSound(SoundEvents.ENTITY_PLAYER_HURT, 0.7f, 0.6f); lastHp = hp; }
    }

    // 4. 3D COSMETICS
    static class ChinaHat extends Mod {
        ChinaHat() { super("ChinaHat", 0, true, false); }
        @Override void world(WorldRenderContext c) {
            if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null || c.consumers() == null) return;
            Vec3d cam = c.camera().getPos(); int col = themeColor();
            c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
            float tx = (float) (mc.player.getX() - cam.x), ty = (float) (mc.player.getY() + mc.player.getHeight() + 0.35 - cam.y), tz = (float) (mc.player.getZ() - cam.z);
            for (int i = 0; i < 36; i++) {
                                                                 double a1 = Math.toRadians(i * 10), a2 = Math.toRadians((i + 1) * 10);
float bx1 = (float) (tx + Math.cos(a1) * 0.55), bz1 = (float) (tz + Math.sin(a1) * 0.55), by = ty - 0.25f;
lines.vertex(entry, tx, ty, tz).color(col).normal(0, 1, 0); lines.vertex(entry, bx1, by, bz1).color(col).normal(0, 1, 0);
lines.vertex(entry, bx1, by, bz1).color(col).normal(0, 1, 0); lines.vertex(entry, (float) (tx + Math.cos(a2) * 0.55), by, (float) (tz + Math.sin(a2) * 0.55)).color(col).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class Wings extends Mod {
Wings() { super("Wings", 0, true, false); }
@Override void world(WorldRenderContext c) {
if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); int col = themeColor();
double yaw = Math.toRadians(mc.player.bodyYaw + 90);
float flap = (float) Math.sin(System.currentTimeMillis() / 180.0) * 0.25f;
float bx = (float) (mc.player.getX() - Math.cos(yaw) * 0.18 - cam.x), by = (float) (mc.player.getY() + 1.25 - cam.y), bz = (float) (mc.player.getZ() - Math.sin(yaw) * 0.18 - cam.z);
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
for (int side : new int[]{-1, 1}) {
double ang = yaw + side * (1.1 + flap);
float tx = (float) (bx + Math.cos(ang) * 0.9), tz = (float) (bz + Math.sin(ang) * 0.9);
lines.vertex(entry, bx, by, bz).color(col).normal(0, 1, 0); lines.vertex(entry, tx, by + 0.45f, tz).color(col).normal(0, 1, 0);
lines.vertex(entry, tx, by + 0.45f, tz).color(col).normal(0, 1, 0); lines.vertex(entry, tx, by - 0.35f, tz).color(col).normal(0, 1, 0);
lines.vertex(entry, tx, by - 0.35f, tz).color(col).normal(0, 1, 0); lines.vertex(entry, bx, by - 0.2f, bz).color(col).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class AuraRing extends Mod {
AuraRing() { super("AuraRing", 0, false, false); }
@Override void world(WorldRenderContext c) {
if (c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); int col = themeColor();
float wave = (float) Math.sin(System.currentTimeMillis() / 300.0) * 0.6f + 0.8f;
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
float y = (float) (mc.player.getY() + wave - cam.y);
for (int k = 0; k < 36; k++) {
double a1 = Math.toRadians(k * 10), a2 = Math.toRadians((k + 1) * 10);
lines.vertex(entry, (float) (mc.player.getX() + Math.cos(a1) * 0.6 - cam.x), y, (float) (mc.player.getZ() + Math.sin(a1) * 0.6 - cam.z)).color(col).normal(0, 1, 0);
lines.vertex(entry, (float) (mc.player.getX() + Math.cos(a2) * 0.6 - cam.x), y, (float) (mc.player.getZ() + Math.sin(a2) * 0.6 - cam.z)).color(col).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class TargetHalo extends Mod {
TargetHalo() { super("TargetHalo", 0, true, false); }
@Override void world(WorldRenderContext c) {
if (!(mc.crosshairTarget instanceof EntityHitResult h) || c.matrixStack() == null || c.consumers() == null) return;
Entity e = h.getEntity(); Vec3d cam = c.camera().getPos(); int col = themeColor();
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
float y = (float) (e.getY() + e.getHeight() + 0.25 - cam.y);
for (int k = 0; k < 36; k++) {
double a1 = Math.toRadians(k * 10), a2 = Math.toRadians((k + 1) * 10);
lines.vertex(entry, (float) (e.getX() + Math.cos(a1) * 0.45 - cam.x), y, (float) (e.getZ() + Math.sin(a1) * 0.45 - cam.z)).color(col).normal(0, 1, 0);
lines.vertex(entry, (float) (e.getX() + Math.cos(a2) * 0.45 - cam.x), y, (float) (e.getZ() + Math.sin(a2) * 0.45 - cam.z)).color(col).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class JumpCircles extends Mod {
final double[] cx = new double[16], cy = new double[16], cz = new double[16]; final long[] ct = new long[16]; int idx = 0; boolean ground = true;
JumpCircles() { super("JumpCircles", GLFW.GLFW_KEY_N, true, false); }
@Override void tick() { if (ground && !mc.player.isOnGround() && mc.player.getVelocity().y > 0.1) { cx[idx] = mc.player.getX(); cy[idx] = mc.player.getY(); cz[idx] = mc.player.getZ(); ct[idx] = System.currentTimeMillis(); idx = (idx + 1) % 16; } ground = mc.player.isOnGround(); }
@Override void world(WorldRenderContext c) {
if (c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); long now = System.currentTimeMillis(); int col = themeColor();
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
for (int i = 0; i < 16; i++) {
long age = now - ct[i]; if (ct[i] == 0 || age > 800) continue;
float r = 0.2f + age / 600f, y = (float) (cy[i] + 0.02 - cam.y);
for (int k = 0; k < 36; k++) {
double a1 = Math.toRadians(k * 10), a2 = Math.toRadians((k + 1) * 10);
lines.vertex(entry, (float) (cx[i] + Math.cos(a1) * r - cam.x), y, (float) (cz[i] + Math.sin(a1) * r - cam.z)).color(col).normal(0, 1, 0);
lines.vertex(entry, (float) (cx[i] + Math.cos(a2) * r - cam.x), y, (float) (cz[i] + Math.sin(a2) * r - cam.z)).color(col).normal(0, 1, 0);
}
}
c.matrixStack().pop();
}
}
static class Trails extends Mod {
final double[] px = new double[40], py = new double[40], pz = new double[40]; final long[] pt = new long[40]; int head = 0;
Trails() { super("Trails", GLFW.GLFW_KEY_M, true, false); }
@Override void tick() { px[head] = mc.player.getX(); py[head] = mc.player.getY() + 0.1; pz[head] = mc.player.getZ(); pt[head] = System.currentTimeMillis(); head = (head + 1) % 40; }
@Override void world(WorldRenderContext c) {
if (c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); long now = System.currentTimeMillis(); int col = themeColor();
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
for (int i = 0; i < 39; i++) {
int a = (head + i) % 40, b = (head + i + 1) % 40;
if (pt[a] == 0 || pt[b] == 0 || now - pt[a] > 1000 || now - pt[b] > 1000) continue;
lines.vertex(entry, (float) (px[a] - cam.x), (float) (py[a] - cam.y), (float) (pz[a] - cam.z)).color(col).normal(0, 1, 0);
lines.vertex(entry, (float) (px[b] - cam.x), (float) (py[b] - cam.y), (float) (pz[b] - cam.z)).color(col).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class DoubleHat extends Mod {
DoubleHat() { super("HaloHat", 0, false, false); }
@Override void world(WorldRenderContext c) {
if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); int col = themeColor();
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
float y = (float) (mc.player.getY() + mc.player.getHeight() + 0.45 - cam.y);
for (int k = 0; k < 36; k++) {
double a1 = Math.toRadians(k * 10), a2 = Math.toRadians((k + 1) * 10);
lines.vertex(entry, (float) (mc.player.getX() + Math.cos(a1) * 0.35 - cam.x), y, (float) (mc.player.getZ() + Math.sin(a1) * 0.35 - cam.z)).color(col).normal(0, 1, 0);
lines.vertex(entry, (float) (mc.player.getX() + Math.cos(a2) * 0.35 - cam.x), y, (float) (mc.player.getZ() + Math.sin(a2) * 0.35 - cam.z)).color(col).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class FeetSpiral extends Mod {
FeetSpiral() { super("Spiral", 0, false, false); }
@Override void tick() {
double ang = (System.currentTimeMillis() % 1000) / 1000.0 * Math.PI * 2;
mc.world.addParticle(ParticleTypes.END_ROD, mc.player.getX() + Math.cos(ang) * 0.5, mc.player.getY() + 0.2, mc.player.getZ() + Math.sin(ang) * 0.5, 0, 0.02, 0);
}
}
// 5-8: PARTICLES, VIEW, MISC
static class HitParticles extends Mod { HitParticles() { super("CritHits", 0, true, false); } @Override void tick() { spawnHit(ParticleTypes.CRIT); } }
static class EnchantHits extends Mod { EnchantHits() { super("MagicHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.ENCHANTED_HIT); } }
static class HeartHits extends Mod { HeartHits() { super("HeartHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.HEART); } }
static class FlameHits extends Mod { FlameHits() { super("FlameHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.FLAME); } }
static class SoulHits extends Mod { SoulHits() { super("SoulHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.SOUL_FIRE_FLAME); } }
static class TotemHits extends Mod { TotemHits() { super("TotemHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.TOTEM_OF_UNDYING); } }
static class PortalHits extends Mod { PortalHits() { super("PortalHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.PORTAL); } }
static class NoteHits extends Mod { NoteHits() { super("NoteHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.NOTE); } }
static void spawnHit(ParticleEffect p) { var mc = MinecraftClient.getInstance(); if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult h) { Entity e = h.getEntity(); for (int i = 0; i < 4; i++) mc.world.addParticle(p, e.getX() + (Math.random() - 0.5), e.getY() + 1, e.getZ() + (Math.random() - 0.5), 0, 0.1, 0); } }
static class FlameTrail extends Mod { FlameTrail() { super("FlameWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.FLAME); } }
static class SnowTrail extends Mod { SnowTrail() { super("SnowWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.SNOWFLAKE); } }
static class SoulTrail extends Mod { SoulTrail() { super("SoulWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.SOUL_FIRE_FLAME); } }
static class PortalAura extends Mod { PortalAura() { super("PortalAura", 0, false, false); } @Override void tick() { step(ParticleTypes.PORTAL); } }
static class SparkleAura extends Mod { SparkleAura() { super("Sparkles", 0, false, false); } @Override void tick() { step(ParticleTypes.END_ROD); } }
static class DragonAura extends Mod { DragonAura() { super("DragonAura", 0, false, false); } @Override void tick() { step(ParticleTypes.DRAGON_BREATH); } }
static class CherryTrail extends Mod { CherryTrail() { super("CherryWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.CHERRY_LEAVES); } }
static class BubbleTrail extends Mod { BubbleTrail() { super("BubbleWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.BUBBLE_POP); } }
static void step(ParticleEffect p) { var mc = MinecraftClient.getInstance(); mc.world.addParticle(p, mc.player.getX() + (Math.random() - 0.5) * 0.4, mc.player.getY() + 0.1, mc.player.getZ() + (Math.random() - 0.5) * 0.4, 0, 0.02, 0); }
static class Fullbright extends Mod { Fullbright() { super("Fullbright", GLFW.GLFW_KEY_G, true, false); } @Override void tick() { mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false)); } @Override void disable() { mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION); } }
static class Zoom extends Mod { int fov = 70; Zoom() { super("Zoom", GLFW.GLFW_KEY_C, false, true); } @Override void enable() { fov = mc.options.getFov().getValue(); mc.options.getFov().setValue(30); } @Override void disable() { mc.options.getFov().setValue(fov); } }
static class SuperZoom extends Mod { int fov = 70; SuperZoom() { super("SuperZoom", GLFW.GLFW_KEY_Z, false, true); } @Override void enable() { fov = mc.options.getFov().getValue(); mc.options.getFov().setValue(12); } @Override void disable() { mc.options.getFov().setValue(fov); } }
static class AutoSprint extends Mod { AutoSprint() { super("AutoSprint", GLFW.GLFW_KEY_I, true, false); } @Override void tick() { if (mc.player.forwardSpeed > 0 && !mc.player.isSneaking()) mc.player.setSprinting(true); } }
static class DynamicFov extends Mod { DynamicFov() { super("FovBoost", 0, false, false); } @Override void enable() { mc.options.getFov().setValue(95); } @Override void disable() { mc.options.getFov().setValue(70); } }
static class ScreenSnow extends Mod {
final float[] sx = new float[60], sy = new float[60], sp = new float[60]; boolean init = false;
ScreenSnow() { super("ScreenSnow", 0, false, false); }
@Override void hud(DrawContext c) {
int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
if (!init) { for (int i = 0; i < 60; i++) { sx[i] = (float) (Math.random() * w); sy[i] = (float) (Math.random() * h); sp[i] = 0.5f + (float) Math.random() * 1.2f; } init = true; }
for (int i = 0; i < 60; i++) { sy[i] += sp[i]; sx[i] += (float) Math.sin(sy[i] / 20.0) * 0.3f; if (sy[i] > h) { sy[i] = -2; sx[i] = (float) (Math.random() * w); } c.fill((int) sx[i], (int) sy[i], (int) sx[i] + 2, (int) sy[i] + 2, 0xCCFFFFFF); }
}
}
static class CleanHud extends Mod { CleanHud() { super("NoChatBg", 0, false, false); } @Override void enable() { mc.options.getTextBackgroundOpacity().setValue(0.0); } @Override void disable() { mc.options.getTextBackgroundOpacity().setValue(0.5); } }
static class CenterTag extends Mod { CenterTag() { super("BrandTag", 0, false, false); } @Override void hud(DrawContext c) { c.drawCenteredTextWithShadow(mc.textRenderer, "ANTIPULSE", mc.getWindow().getScaledWidth() / 2, 6, themeColor()); } }
static class RainbowGui extends Mod { RainbowGui() { super("RainbowTheme", 0, true, false); } }
static class MiniHud extends Mod { MiniHud() { super("HealthBar", 0, true, false); } @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, "HP: " + (int) mc.player.getHealth(), mc.getWindow().getScaledWidth() / 2 - 40, mc.getWindow().getScaledHeight() - 45, themeColor()); } }
static class LowHealthAlert extends Mod { LowHealthAlert() { super("LowHPAlert", 0, true, false); } @Override void hud(DrawContext c) { if (mc.player.getHealth() <= 6f) c.drawCenteredTextWithShadow(mc.textRenderer, "! LOW HP !", mc.getWindow().getScaledWidth() / 2, 35, 0xFFFF0000); } }
static class HudBg extends Mod { HudBg() { super("HudBackground", 0, true, false); } }
static class HungerAlert extends Mod { HungerAlert() { super("FoodAlert", 0, false, false); } @Override void hud(DrawContext c) { if (mc.player.getHungerManager().getFoodLevel() <= 6) c.drawCenteredTextWithShadow(mc.textRenderer, "! EAT FOOD !", mc.getWindow().getScaledWidth() / 2, 46, 0xFFFFAA00); } }
static class ArmorAlert extends Mod { ArmorAlert() { super("ArmorAlert", 0, false, false); } @Override void hud(DrawContext c) { for (int i = 0; i < 4; i++) { ItemStack s = mc.player.getInventory().getArmorStack(i); if (!s.isEmpty() && s.getMaxDamage() - s.getDamage() < 25) { c.drawCenteredTextWithShadow(mc.textRenderer, "! LOW ARMOR !", mc.getWindow().getScaledWidth() / 2, 57, 0xFFFF5555); break; } } } }
static class PingAlert extends Mod { PingAlert() { super("LagAlert", 0, false, false); } @Override void hud(DrawContext c) { PlayerListEntry e = mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null; if (e != null && e.getLatency() > 150) c.drawCenteredTextWithShadow(mc.textRenderer, "HIGH PING: " + e.getLatency() + "ms", mc.getWindow().getScaledWidth() / 2, 68, 0xFFFF8800); } }
static class SessionTime extends Mod { final long start = System.currentTimeMillis(); SessionTime() { super("PlayTime", 0, false, false); } @Override void hud(DrawContext c) { long sec = (System.currentTimeMillis() - start) / 1000; c.drawTextWithShadow(mc.textRenderer, String.format("Time: %02d:%02d", sec / 60, sec % 60), 5, 72, 0xFFAAAAAA); } }
                             }


package com.antipulse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.particle.*;
import net.minecraft.registry.tag.ItemTags;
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

    // Трекер последней цели для 3D-эффектов убийства
    public static LivingEntity LAST_TARGET = null;
    public static long LAST_HIT_TIME = 0;

    @Override
    public void onInitializeClient() {
        Mod[] all = {
            // 1. HUD (8)
            new Watermark(), new ArrayListMod(), new Coords(), new FpsPing(),
            new SpeedHud(), new WorldSnow(), new BiomeHud(), new DeathCoords(),
            // 2. COMBAT (8)
            new TargetHud(), new ArmorHud(), new Totems(), new Keystrokes(),
            new Crosshair(), new ReachHud(), new HandItems(), new PotionHud(),
            // 3. CS & SOUNDS (8)
            new CsKnife(), new KnifeInspect(), new SpinSwing(), new KnifePullSound(),
            new HitSound(), new KillSound(), new ClickSound(), new HurtSound(),
            // 4. 3D POLY COSMETICS (8)
            new ChinaHat3D(), new Wings3D(), new AuraRing3D(), new TargetHalo3D(),
            new JumpWaves3D(), new FloorDisc3D(), new Crown3D(), new FeetSpiral(),
            // 5. 3D KILL EFFECTS (8)
            new KillBeam3D(), new KillShockwave3D(), new KillVortex3D(), new KillBolt3D(),
            new KillTotemBurst(), new KillSoulRise(), new KillSoundBoom(), new KillHearts(),
            // 6. HIT & WALK AURAS (8)
            new HitParticles(), new EnchantHits(), new FlameHits(), new SoulHits(),
            new FlameTrail(), new SnowTrail(), new CherryTrail(), new SparkleAura(),
            // 7. CAMERA & VIEW (8)
            new Fullbright(), new Zoom(), new SuperZoom(), new AutoSprint(),
            new DynamicFov(), new ScreenSnow(), new CleanHud(), new CenterTag(),
            // 8. THEME & ALERTS (8)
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

            if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity le) {
                LAST_TARGET = le;
                LAST_HIT_TIME = System.currentTimeMillis();
            }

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

        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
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
        return 0xFFFF3344;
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
            String[] titles = {"HUD", "COMBAT", "CS/SOUND", "3D POLY", "3D KILLS", "AURAS", "VIEW", "MISC"};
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
            String t = "AntiPulse 3D 1.21.4";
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
    static class Coords extends Mod { Coords() { super("Coords", 0, true, false); } @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, String.format("XYZ: %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ()), 5, 17, -1); } }
    static class FpsPing extends Mod { FpsPing() { super("FPS & Ping", 0, true, false); } @Override void hud(DrawContext c) { PlayerListEntry e = mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null; c.drawTextWithShadow(mc.textRenderer, "FPS: " + mc.getCurrentFps() + " | " + (e != null ? e.getLatency() : 0) + "ms", 5, 28, 0xFFCCCCCC); } }
    static class SpeedHud extends Mod { SpeedHud() { super("SpeedBPS", 0, true, false); } @Override void hud(DrawContext c) { double bps = Math.hypot(mc.player.getX() - mc.player.prevX, mc.player.getZ() - mc.player.prevZ) * 20; c.drawTextWithShadow(mc.textRenderer, String.format("%.1f b/s", bps), 5, 39, 0xFFAAAAAA); } }
    static class WorldSnow extends Mod { WorldSnow() { super("WorldSnow", 0, true, false); } @Override void tick() { for (int i = 0; i < 18; i++) mc.world.addParticle(ParticleTypes.SNOWFLAKE, mc.player.getX() + (Math.random() - 0.5) * 24, mc.player.getY() + 2 + Math.random() * 10, mc.player.getZ() + (Math.random() - 0.5) * 24, 0, -0.05, 0); } }
    static class BiomeHud extends Mod { BiomeHud() { super("Dimension", 0, false, false); } @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, mc.world.getRegistryKey().getValue().getPath(), 5, 61, 0xFFAAAAAA); } }
    static class DeathCoords extends Mod { boolean d = false; DeathCoords() { super("DeathCoords", 0, true, false); } @Override void tick() { if (!mc.player.isAlive() && !d) { d = true; mc.player.sendMessage(Text.literal(String.format("§c[Death] %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ())), false); } else if (mc.player.isAlive()) d = false; } }

    // 2. COMBAT
    static class TargetHud extends Mod { PlayerEntity t; long time; TargetHud() { super("TargetHUD", GLFW.GLFW_KEY_J, true, false); } @Override void tick() { if (mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() instanceof PlayerEntity p) { t = p; time = System.currentTimeMillis(); } if (System.currentTimeMillis() - time > 3000) t = null; } @Override void hud(DrawContext c) { if (t != null && t.isAlive()) { int x = mc.getWindow().getScaledWidth() / 2 + 10, y = mc.getWindow().getScaledHeight() / 2 + 10; c.fill(x, y, x + 105, y + 22, 0x90151515); c.drawTextWithShadow(mc.textRenderer, t.getName().getString() + " " + (int) t.getHealth() + "HP", x + 4, y + 7, -1); } } }
    static class ArmorHud extends Mod { ArmorHud() { super("ArmorHUD", GLFW.GLFW_KEY_K, true, false); } @Override void hud(DrawContext c) { int x = mc.getWindow().getScaledWidth() / 2 + 10, y = mc.getWindow().getScaledHeight() - 55; for (int i = 3; i >= 0; i--) { ItemStack s = mc.player.getInventory().getArmorStack(i); if (!s.isEmpty()) { c.drawItem(s, x, y); x += 16; } } } }
    static class Totems extends Mod { Totems() { super("Totems", GLFW.GLFW_KEY_V, true, false); } @Override void hud(DrawContext c) { int cnt = 0; for (int i = 0; i < mc.player.getInventory().size(); i++) if (mc.player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) cnt += mc.player.getInventory().getStack(i).getCount(); if (cnt > 0) { int x = mc.getWindow().getScaledWidth() / 2 - 8, y = mc.getWindow().getScaledHeight() - 68; c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), x, y); c.drawTextWithShadow(mc.textRenderer, "" + cnt, x + 14, y + 6, 0xFFFFD700); } } }
    static class Keystrokes extends Mod { Keystrokes() { super("Keystrokes", GLFW.GLFW_KEY_L, false, false); } @Override void hud(DrawContext c) { k(c, "W", 28, 80, mc.options.forwardKey.isPressed()); k(c, "A", 8, 100, mc.options.leftKey.isPressed()); k(c, "S", 28, 100, mc.options.backKey.isPressed()); k(c, "D", 48, 100, mc.options.rightKey.isPressed()); } void k(DrawContext c, String s, int x, int y, boolean p) { c.fill(x, y, x + 18, y + 18, p ? themeColor() : 0x80101010); c.drawTextWithShadow(mc.textRenderer, s, x + 6, y + 5, -1); } }
    static class Crosshair extends Mod { Crosshair() { super("Crosshair+", 0, false, false); } @Override void hud(DrawContext c) { int cx = mc.getWindow().getScaledWidth() / 2, cy = mc.getWindow().getScaledHeight() / 2; c.fill(cx - 5, cy, cx + 6, cy + 1, themeColor()); c.fill(cx, cy - 5, cx + 1, cy + 6, themeColor()); } }
    static class ReachHud extends Mod { ReachHud() { super("TargetDist", 0, false, false); } @Override void hud(DrawContext c) { if (mc.crosshairTarget instanceof EntityHitResult h) c.drawTextWithShadow(mc.textRenderer, String.format("%.1fm", mc.player.distanceTo(h.getEntity())), mc.getWindow().getScaledWidth() / 2 + 8, mc.getWindow().getScaledHeight() / 2 - 10, themeColor()); } }
    static class HandItems extends Mod { HandItems() { super("HandCount", 0, false, false); } @Override void hud(DrawContext c) { ItemStack s = mc.player.getMainHandStack(); if (!s.isEmpty()) c.drawTextWithShadow(mc.textRenderer, s.getName().getString() + " x" + s.getCount(), mc.getWindow().getScaledWidth() / 2 - 40, mc.getWindow().getScaledHeight() - 78, -1); } }
    static class PotionHud extends Mod { PotionHud() { super("Potions", 0, true, false); } @Override void hud(DrawContext c) { int y = mc.getWindow().getScaledHeight() - 25; for (StatusEffectInstance e : mc.player.getStatusEffects()) { c.drawTextWithShadow(mc.textRenderer, e.getEffectType().value().getName().getString() + " " + (e.getDuration() / 20) + "s", 5, y, -1); y -= 10; } } }

    // 3. CS & SOUNDS
    static class CsKnife extends Mod { CsKnife() { super("CS_Knife", 0, true, false); } }
    static class KnifeInspect extends Mod { KnifeInspect() { super("KnifeInspect", GLFW.GLFW_KEY_F, false, true); } }
    static class SpinSwing extends Mod { SpinSwing() { super("SpinSwing", 0, true, false); } }
    static class KnifePullSound extends Mod {
        int lastSlot = -1;
        KnifePullSound() { super("KnifeSound", 0, true, false); }
        @Override void tick() {
            int slot = mc.player.getInventory().selectedSlot;
            if (slot != lastSlot) {
                lastSlot = slot;
                if (mc.player.getMainHandStack().isIn(ItemTags.SWORDS))
                    mc.player.playSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 0.8f, 1.6f);
            }
        }
    }
    static class HitSound extends Mod { long cd = 0; HitSound() { super("HitSound", 0, true, false); } @Override void tick() { if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult && System.currentTimeMillis() - cd > 250) { cd = System.currentTimeMillis(); mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f); } } }
    static class KillSound extends Mod { long cd = 0; KillSound() { super("BellHit", 0, false, false); } @Override void tick() { if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult && System.currentTimeMillis() - cd > 300) { cd = System.currentTimeMillis(); mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.9f, 1.8f); } } }
    static class ClickSound extends Mod { ClickSound() { super("ClickSound", 0, true, false); } }
    static class HurtSound extends Mod { int lastHp = 20; HurtSound() { super("OofSound", 0, false, false); } @Override void tick() { int hp = (int) mc.player.getHealth(); if (hp < lastHp) mc.player.playSound(SoundEvents.ENTITY_PLAYER_HURT, 0.7f, 0.6f); lastHp = hp; } }

    // 4. 3D POLY COSMETICS (БЕЗ ПОЛОС — ЗАЛИТЫЕ 3D ПОЛИГОНЫ)
    static class ChinaHat3D extends Mod {
        ChinaHat3D() { super("ChinaHat3D", 0, true, false); }
        @Override void world(WorldRenderContext c) {
            if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null) return;
            Render3D.drawFilledCone(c.matrixStack(), c.camera().getPos(), mc.player.getX(), mc.player.getY() + mc.player.getHeight() + 0.08, mc.player.getZ(), 0.62f, 0.30f, themeColor(), 170);
        }
    }
    static class Wings3D extends Mod {
        Wings3D() { super("Wings3D", 0, true, false); }
        @Override void world(WorldRenderContext c) {
            if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null) return;
            Render3D.drawWingPoly(c.matrixStack(), c.camera().getPos(), mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.bodyYaw, themeColor(), 175);
        }
    }
    static class AuraRing3D extends Mod {
        AuraRing3D() { super("AuraRing3D", 0, true, false); }
        @Override void world(WorldRenderContext c) {
            if (c.matrixStack() == null) return;
            float wave = (float) Math.sin(System.currentTimeMillis() / 280.0) * 0.75f + 0.9f;
                                        Render3D.drawFilledRing(c.matrixStack(), c.camera().getPos(), mc.player.getX(), mc.player.getY() + wave, mc.player.getZ(), 0.48f, 0.68f, themeColor(), 180);
}
}
static class TargetHalo3D extends Mod {
TargetHalo3D() { super("TargetHalo3D", 0, true, false); }
@Override void world(WorldRenderContext c) {
if (!(mc.crosshairTarget instanceof EntityHitResult h) || c.matrixStack() == null) return;
Entity e = h.getEntity();
Render3D.drawFilledRing(c.matrixStack(), c.camera().getPos(), e.getX(), e.getY() + e.getHeight() + 0.25, e.getZ(), 0.35f, 0.55f, themeColor(), 190);
}
}
static class JumpWaves3D extends Mod {
final double[] cx = new double[12], cy = new double[12], cz = new double[12]; final long[] ct = new long[12]; int idx = 0; boolean ground = true;
JumpWaves3D() { super("JumpWaves3D", GLFW.GLFW_KEY_N, true, false); }
@Override void tick() { if (ground && !mc.player.isOnGround() && mc.player.getVelocity().y > 0.1) { cx[idx] = mc.player.getX(); cy[idx] = mc.player.getY(); cz[idx] = mc.player.getZ(); ct[idx] = System.currentTimeMillis(); idx = (idx + 1) % 12; } ground = mc.player.isOnGround(); }
@Override void world(WorldRenderContext c) {
if (c.matrixStack() == null) return; long now = System.currentTimeMillis(); int col = themeColor();
for (int i = 0; i < 12; i++) {
long age = now - ct[i]; if (ct[i] == 0 || age > 900) continue;
float r = 0.2f + age / 500f;
int alpha = (int) (200 * (1f - age / 900f));
Render3D.drawFilledRing(c.matrixStack(), c.camera().getPos(), cx[i], cy[i] + 0.03, cz[i], r, r + 0.32f, col, alpha);
}
}
}
static class FloorDisc3D extends Mod {
FloorDisc3D() { super("FloorDisc3D", 0, false, false); }
@Override void world(WorldRenderContext c) {
if (c.matrixStack() == null) return;
Render3D.drawFilledRing(c.matrixStack(), c.camera().getPos(), mc.player.getX(), mc.player.getY() + 0.02, mc.player.getZ(), 0.05f, 0.75f, themeColor(), 130);
}
}
static class Crown3D extends Mod {
Crown3D() { super("Crown3D", 0, false, false); }
@Override void world(WorldRenderContext c) {
if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null) return;
Render3D.drawBeam(c.matrixStack(), c.camera().getPos(), mc.player.getX(), mc.player.getY() + mc.player.getHeight() + 0.15, mc.player.getY() + mc.player.getHeight() + 0.32, mc.player.getZ(), 0.28f, themeColor(), 200);
}
}
static class FeetSpiral extends Mod {
FeetSpiral() { super("Spiral", 0, false, false); }
@Override void tick() {
double ang = (System.currentTimeMillis() % 1000) / 1000.0 * Math.PI * 2;
mc.world.addParticle(ParticleTypes.END_ROD, mc.player.getX() + Math.cos(ang) * 0.5, mc.player.getY() + 0.2, mc.player.getZ() + Math.sin(ang) * 0.5, 0, 0.02, 0);
}
}
// 5. 3D KILL EFFECTS (КАСТОМНЫЕ 3D ЭФФЕКТЫ ПРИ УБИЙСТВЕ)
static class KillBeam3D extends Mod {
double kx, ky, kz; long kt = 0;
KillBeam3D() { super("KillBeam3D", 0, true, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000) {
kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY(); kz = LAST_TARGET.getZ(); kt = System.currentTimeMillis();
LAST_TARGET = null;
}
}
@Override void world(WorldRenderContext c) {
long age = System.currentTimeMillis() - kt;
if (kt == 0 || age > 1800 || c.matrixStack() == null) return;
int alpha = (int) (220 * (1f - age / 1800f));
Render3D.drawBeam(c.matrixStack(), c.camera().getPos(), kx, ky, ky + 14.0, kz, 0.45f, themeColor(), alpha);
}
}
static class KillShockwave3D extends Mod {
double kx, ky, kz; long kt = 0;
KillShockwave3D() { super("KillWave3D", 0, true, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000) {
kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY(); kz = LAST_TARGET.getZ(); kt = System.currentTimeMillis();
}
}
@Override void world(WorldRenderContext c) {
long age = System.currentTimeMillis() - kt;
if (kt == 0 || age > 1200 || c.matrixStack() == null) return;
float r = 0.3f + age / 220f;
int alpha = (int) (230 * (1f - age / 1200f));
Render3D.drawFilledRing(c.matrixStack(), c.camera().getPos(), kx, ky + 0.05, kz, r, r + 0.65f, themeColor(), alpha);
}
}
static class KillVortex3D extends Mod {
double kx, ky, kz; long kt = 0;
KillVortex3D() { super("KillVortex", 0, true, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000) {
kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY(); kz = LAST_TARGET.getZ(); kt = System.currentTimeMillis();
}
long age = System.currentTimeMillis() - kt;
if (kt > 0 && age < 1500) {
double ang = age / 60.0;
double h = (age / 1500.0) * 3.0;
mc.world.addParticle(ParticleTypes.END_ROD, kx + Math.cos(ang) * 0.7, ky + h, kz + Math.sin(ang) * 0.7, 0, 0.05, 0);
}
}
}
static class KillBolt3D extends Mod {
double kx, ky, kz; long kt = 0;
KillBolt3D() { super("KillBolt3D", 0, false, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000) {
kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY(); kz = LAST_TARGET.getZ(); kt = System.currentTimeMillis();
mc.player.playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.4f);
}
}
@Override void world(WorldRenderContext c) {
long age = System.currentTimeMillis() - kt;
if (kt == 0 || age > 450 || c.matrixStack() == null) return;
Render3D.drawBeam(c.matrixStack(), c.camera().getPos(), kx, ky, ky + 25.0, kz, 0.25f, 0xFFFFFFFF, 240);
}
}
static class KillTotemBurst extends Mod {
long kt = 0; double kx, ky, kz;
KillTotemBurst() { super("KillTotem", 0, false, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000 && System.currentTimeMillis() - kt > 2000) {
kt = System.currentTimeMillis(); kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY() + 1; kz = LAST_TARGET.getZ();
for (int i = 0; i < 25; i++) mc.world.addParticle(ParticleTypes.TOTEM_OF_UNDYING, kx, ky, kz, (Math.random() - 0.5) * 0.6, Math.random() * 0.6, (Math.random() - 0.5) * 0.6);
}
}
}
static class KillSoulRise extends Mod {
long kt = 0; double kx, ky, kz;
KillSoulRise() { super("KillSouls", 0, false, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000 && System.currentTimeMillis() - kt > 2000) {
kt = System.currentTimeMillis(); kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY() + 0.5; kz = LAST_TARGET.getZ();
for (int i = 0; i < 15; i++) mc.world.addParticle(ParticleTypes.SOUL, kx + (Math.random() - 0.5), ky, kz + (Math.random() - 0.5), 0, 0.15, 0);
}
}
}
static class KillSoundBoom extends Mod {
long kt = 0;
KillSoundBoom() { super("KillBoom", 0, true, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000 && System.currentTimeMillis() - kt > 2000) {
kt = System.currentTimeMillis();
mc.player.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.9f, 1.2f);
}
}
}
static class KillHearts extends Mod {
long kt = 0; double kx, ky, kz;
KillHearts() { super("KillHearts", 0, false, false); }
@Override void tick() {
if (LAST_TARGET != null && !LAST_TARGET.isAlive() && System.currentTimeMillis() - LAST_HIT_TIME < 4000 && System.currentTimeMillis() - kt > 2000) {
kt = System.currentTimeMillis(); kx = LAST_TARGET.getX(); ky = LAST_TARGET.getY() + 1; kz = LAST_TARGET.getZ();
for (int i = 0; i < 16; i++) mc.world.addParticle(ParticleTypes.HEART, kx + (Math.random() - 0.5) * 1.5, ky + Math.random(), kz + (Math.random() - 0.5) * 1.5, 0, 0.1, 0);
}
}
}
// 6-8: AURAS, VIEW, MISC
static class HitParticles extends Mod { HitParticles() { super("CritHits", 0, true, false); } @Override void tick() { spawnHit(ParticleTypes.CRIT); } }
static class EnchantHits extends Mod { EnchantHits() { super("MagicHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.ENCHANTED_HIT); } }
static class FlameHits extends Mod { FlameHits() { super("FlameHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.FLAME); } }
static class SoulHits extends Mod { SoulHits() { super("SoulHits", 0, false, false); } @Override void tick() { spawnHit(ParticleTypes.SOUL_FIRE_FLAME); } }
static void spawnHit(ParticleEffect p) { var mc = MinecraftClient.getInstance(); if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof EntityHitResult h) { Entity e = h.getEntity(); for (int i = 0; i < 4; i++) mc.world.addParticle(p, e.getX() + (Math.random() - 0.5), e.getY() + 1, e.getZ() + (Math.random() - 0.5), 0, 0.1, 0); } }
static class FlameTrail extends Mod { FlameTrail() { super("FlameWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.FLAME); } }
static class SnowTrail extends Mod { SnowTrail() { super("SnowWalk", 0, false, false); } @Override void tick() { step(ParticleTypes.SNOWFLAKE); } }
static class CherryTrail extends Mod { CherryTrail() { super("CherryWalk", 0, true, false); } @Override void tick() { step(ParticleTypes.CHERRY_LEAVES); } }
static class SparkleAura extends Mod { SparkleAura() { super("Sparkles", 0, false, false); } @Override void tick() { step(ParticleTypes.END_ROD); } }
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
static class CenterTag extends Mod { CenterTag() { super("BrandTag", 0, true, false); } @Override void hud(DrawContext c) { c.drawCenteredTextWithShadow(mc.textRenderer, "ANTIPULSE", mc.getWindow().getScaledWidth() / 2, 6, themeColor()); } }
static class RainbowGui extends Mod { RainbowGui() { super("RainbowTheme", 0, true, false); } }
static class MiniHud extends Mod { MiniHud() { super("HealthBar", 0, true, false); } @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, "HP: " + (int) mc.player.getHealth(), mc.getWindow().getScaledWidth() / 2 - 40, mc.getWindow().getScaledHeight() - 45, themeColor()); } }
static class LowHealthAlert extends Mod { LowHealthAlert() { super("LowHPAlert", 0, true, false); } @Override void hud(DrawContext c) { if (mc.player.getHealth() <= 6f) c.drawCenteredTextWithShadow(mc.textRenderer, "! LOW HP !", mc.getWindow().getScaledWidth() / 2, 35, 0xFFFF0000); } }
static class HudBg extends Mod { HudBg() { super("HudBackground", 0, true, false); } }
static class HungerAlert extends Mod { HungerAlert() { super("FoodAlert", 0, false, false); } @Override void hud(DrawContext c) { if (mc.player.getHungerManager().getFoodLevel() <= 6) c.drawCenteredTextWithShadow(mc.textRenderer, "! EAT FOOD !", mc.getWindow().getScaledWidth() / 2, 46, 0xFFFFAA00); } }
static class ArmorAlert extends Mod { ArmorAlert() { super("ArmorAlert", 0, false, false); } @Override void hud(DrawContext c) { for (int i = 0; i < 4; i++) { ItemStack s = mc.player.getInventory().getArmorStack(i); if (!s.isEmpty() && s.getMaxDamage() - s.getDamage() < 25) { c.drawCenteredTextWithShadow(mc.textRenderer, "! LOW ARMOR !", mc.getWindow().getScaledWidth() / 2, 57, 0xFFFF5555); break; } } } }
static class PingAlert extends Mod { PingAlert() { super("LagAlert", 0, false, false); } @Override void hud(DrawContext c) { PlayerListEntry e = mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null; if (e != null && e.getLatency() > 150) c.drawCenteredTextWithShadow(mc.textRenderer, "HIGH PING: " + e.getLatency() + "ms", mc.getWindow().getScaledWidth() / 2, 68, 0xFFFF8800); } }
static class SessionTime extends Mod { final long start = System.currentTimeMillis(); SessionTime() { super("PlayTime", 0, false, false); } @Override void hud(DrawContext c) { long sec = (System.currentTimeMillis() - start) / 1000; c.drawTextWithShadow(mc.textRenderer, String.format("Time: %02d:%02d", sec / 60, sec % 60), 5, 72, 0xFFAAAAAA); } }
                      }

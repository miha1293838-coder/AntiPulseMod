package com.antipulse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.*;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class AntiPulseClient implements ClientModInitializer {
    public static final List<Mod> MODS = new ArrayList<>();
    private static final boolean[] KEYS = new boolean[512];

    @Override
    public void onInitializeClient() {
        MODS.addAll(List.of(
            // Колонка 1: HUD и Инфо (8 модулей)
            new Hud(), new Watermark(), new ArrayListMod(), new Coords(),
            new FpsPing(), new SpeedHud(), new ClockHud(), new BiomeHud(),
            // Колонка 2: Бой и Инвентарь (8 модулей)
            new TargetHud(), new ArmorHud(), new Totems(), new Keystrokes(),
            new Crosshair(), new ReachHud(), new HandItems(), new PotionHud(),
            // Колонка 3: Подсветка и Мир (8 модулей)
            new PlayerEsp(), new MobEsp(), new AnimalEsp(), new ItemEsp(),
            new Tracers(), new Fullbright(), new Zoom(), new SuperZoom(),
            // Колонка 4: Эффекты и Движение (8 модулей)
            new JumpCircles(), new Trails(), new ChinaHat(), new AutoSprint(),
            new RainbowGui(), new MiniHud(), new LowHealthAlert(), new NoFogGlow()
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.world == null) return;
            long win = mc.getWindow().getHandle();
            if (mc.currentScreen == null && InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_RIGHT_SHIFT)) mc.setScreen(new Gui());
            for (Mod m : MODS) {
                if (m.key > 0 && mc.currentScreen == null) {
                    boolean p = InputUtil.isKeyPressed(win, m.key);
                    if (m.hold) m.on = p; else if (p && !KEYS[m.key]) m.toggle();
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

    static int themeColor() {
        for (Mod m : MODS) if (m instanceof RainbowGui && m.on)
            return java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 3000) / 3000f, 0.8f, 1f);
        return 0xFFFF4444;
    }

    static abstract class Mod {
        final MinecraftClient mc = MinecraftClient.getInstance();
        final String name; int key; boolean on, hold;
        Mod(String n, int k, boolean def, boolean h) { name = n; key = k; on = def; hold = h; }
        void toggle() { on = !on; if (on) enable(); else disable(); }
        void enable() {} void disable() {} void tick() {} void hud(DrawContext c) {} void world(WorldRenderContext c) {}
    }

    static class Gui extends Screen {
        Mod bind = null;
        Gui() { super(Text.literal("GUI")); }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            renderBackground(c, mx, my, d);
            int col = themeColor(), cols = 4, w = 95, h = 16;
            int startX = (width - cols * (w + 6)) / 2;
            String[] titles = {"HUD", "COMBAT", "VISUALS", "MISC"};
            for (int colIdx = 0; colIdx < cols; colIdx++) {
                int x = startX + colIdx * (w + 6), y = 20;
                c.fill(x, y, x + w, y + 18, col);
                c.drawCenteredTextWithShadow(textRenderer, titles[colIdx], x + w / 2, y + 5, -1);
                for (int i = 0; i < 8; i++) {
                    Mod m = MODS.get(colIdx * 8 + i); y += h;
                    c.fill(x, y, x + w, y + h, m.on ? 0xDD351515 : 0xDD121212);
                    c.drawTextWithShadow(textRenderer, bind == m ? "Key..." : m.name, x + 4, y + 4, m.on ? col : -1);
                }
            }
        }
        @Override public boolean mouseClicked(double mx, double my, int b) {
            int cols = 4, w = 95, h = 16, startX = (width - cols * (w + 6)) / 2;
            for (int colIdx = 0; colIdx < cols; colIdx++) {
                int x = startX + colIdx * (w + 6), y = 20;
                for (int i = 0; i < 8; i++) {
                    Mod m = MODS.get(colIdx * 8 + i); y += h;
                    if (mx >= x && mx <= x + w && my >= y && my < y + h) {
                        if (b == 0) m.toggle(); else bind = m;
                        return true;
                    }
                }
            }
            return super.mouseClicked(mx, my, b);
        }
        @Override public boolean keyPressed(int k, int s, int m) {
            if (bind != null) { bind.key = k == GLFW.GLFW_KEY_ESCAPE ? -1 : k; bind = null; return true; }
            return super.keyPressed(k, s, m);
        }
        @Override public boolean shouldPause() { return false; }
    }

    // 1-8: HUD и Инфо
    static class Hud extends Mod { Hud() { super("MasterHUD", GLFW.GLFW_KEY_H, true, false); } }
    static class Watermark extends Mod {
        Watermark() { super("Watermark", 0, true, false); }
        @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, "AntiPulse 1.21.4", 5, 5, themeColor()); }
    }
    static class ArrayListMod extends Mod {
        ArrayListMod() { super("ArrayList", 0, true, false); }
        @Override void hud(DrawContext c) {
            int sw = mc.getWindow().getScaledWidth(), y = 5;
            for (Mod m : MODS) if (m.on) { int w = mc.textRenderer.getWidth(m.name); c.drawTextWithShadow(mc.textRenderer, m.name, sw - w - 5, y, themeColor()); y += 10; }
        }
    }
    static class Coords extends Mod {
        Coords() { super("Coords", 0, true, false); }
        @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, String.format("XYZ: %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ()), 5, 16, -1); }
    }
    static class FpsPing extends Mod {
        FpsPing() { super("FPS & Ping", 0, true, false); }
        @Override void hud(DrawContext c) {
            PlayerListEntry e = mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) : null;
            c.drawTextWithShadow(mc.textRenderer, "FPS: " + mc.getCurrentFps() + " | " + (e != null ? e.getLatency() : 0) + "ms", 5, 27, 0xFFCCCCCC);
        }
    }
    static class SpeedHud extends Mod {
        SpeedHud() { super("SpeedBPS", 0, true, false); }
        @Override void hud(DrawContext c) {
            double bps = Math.hypot(mc.player.getX() - mc.player.prevX, mc.player.getZ() - mc.player.prevZ) * 20;
            c.drawTextWithShadow(mc.textRenderer, String.format("%.1f b/s", bps), 5, 38, 0xFFAAAAAA);
        }
    }
    static class ClockHud extends Mod {
        ClockHud() { super("WorldTime", 0, false, false); }
        @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, "Tick: " + (mc.world.getTimeOfDay() % 24000), 5, 49, 0xFFAAAAAA); }
    }
    static class BiomeHud extends Mod {
        BiomeHud() { super("Dimension", 0, false, false); }
        @Override void hud(DrawContext c) { c.drawTextWithShadow(mc.textRenderer, mc.world.getRegistryKey().getValue().getPath(), 5, 60, 0xFFAAAAAA); }
    }

    // 9-16: Бой и Инвентарь
    static class TargetHud extends Mod {
        PlayerEntity t; long time;
        TargetHud() { super("TargetHUD", GLFW.GLFW_KEY_J, true, false); }
        @Override void tick() { if (mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() instanceof PlayerEntity p) { t = p; time = System.currentTimeMillis(); } if (System.currentTimeMillis() - time > 3000) t = null; }
        @Override void hud(DrawContext c) {
            if (t == null || !t.isAlive()) return;
            int x = mc.getWindow().getScaledWidth() / 2 + 10, y = mc.getWindow().getScaledHeight() / 2 + 10;
            c.fill(x, y, x + 105, y + 22, 0x90151515); c.drawTextWithShadow(mc.textRenderer, t.getName().getString() + " " + (int) t.getHealth() + "HP", x + 4, y + 7, -1);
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
// 17-24: Подсветка и Мир
static class PlayerEsp extends Mod {
PlayerEsp() { super("PlayerESP", GLFW.GLFW_KEY_O, true, false); }
@Override void tick() { for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player) p.setGlowing(true); }
@Override void disable() { if (mc.world != null) for (PlayerEntity p : mc.world.getPlayers()) p.setGlowing(false); }
}
static class MobEsp extends Mod {
MobEsp() { super("MobESP", 0, false, false); }
@Override void tick() { for (Entity e : mc.world.getEntities()) if (e instanceof HostileEntity) e.setGlowing(true); }
@Override void disable() { if (mc.world != null) for (Entity e : mc.world.getEntities()) if (e instanceof HostileEntity) e.setGlowing(false); }
}
static class AnimalEsp extends Mod {
AnimalEsp() { super("AnimalESP", 0, false, false); }
@Override void tick() { for (Entity e : mc.world.getEntities()) if (e instanceof PassiveEntity) e.setGlowing(true); }
@Override void disable() { if (mc.world != null) for (Entity e : mc.world.getEntities()) if (e instanceof PassiveEntity) e.setGlowing(false); }
}
static class ItemEsp extends Mod {
ItemEsp() { super("ItemESP", 0, false, false); }
@Override void tick() { for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity) e.setGlowing(true); }
@Override void disable() { if (mc.world != null) for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity) e.setGlowing(false); }
}
static class Tracers extends Mod {
Tracers() { super("Tracers", GLFW.GLFW_KEY_P, false, false); }
@Override void hud(DrawContext c) {
int cx = mc.getWindow().getScaledWidth() / 2, cy = mc.getWindow().getScaledHeight() / 2;
for (PlayerEntity p : mc.world.getPlayers()) {
if (p == mc.player || !p.isAlive()) continue;
double a = Math.atan2(p.getZ() - mc.player.getZ(), p.getX() - mc.player.getX()) - Math.toRadians(mc.player.getYaw() + 90);
c.fill(cx + (int) (Math.cos(a) * 45) - 2, cy + (int) (Math.sin(a) * 45) - 2, cx + (int) (Math.cos(a) * 45) + 2, cy + (int) (Math.sin(a) * 45) + 2, themeColor());
}
}
}
static class Fullbright extends Mod {
Fullbright() { super("Fullbright", GLFW.GLFW_KEY_G, true, false); }
@Override void tick() { mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false)); }
@Override void disable() { mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION); }
}
static class Zoom extends Mod {
int fov = 70; Zoom() { super("Zoom", GLFW.GLFW_KEY_C, false, true); }
@Override void enable() { fov = mc.options.getFov().getValue(); mc.options.getFov().setValue(30); }
@Override void disable() { mc.options.getFov().setValue(fov); }
}
static class SuperZoom extends Mod {
int fov = 70; SuperZoom() { super("SuperZoom", GLFW.GLFW_KEY_Z, false, true); }
@Override void enable() { fov = mc.options.getFov().getValue(); mc.options.getFov().setValue(12); }
@Override void disable() { mc.options.getFov().setValue(fov); }
}
// 25-32: Эффекты и Движение
static class JumpCircles extends Mod {
final List pos = new ArrayList<>(); final List t = new ArrayList<>(); boolean ground = true;
JumpCircles() { super("JumpCircles", GLFW.GLFW_KEY_N, true, false); }
@Override void tick() { if (ground && !mc.player.isOnGround() && mc.player.getVelocity().y > 0.1) { pos.add(mc.player.getPos()); t.add(System.currentTimeMillis()); } ground = mc.player.isOnGround(); }
@Override void world(WorldRenderContext c) {
if (pos.isEmpty() || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); long now = System.currentTimeMillis();
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
for (int i = pos.size() - 1; i >= 0; i--) {
long age = now - t.get(i); if (age > 800) { pos.remove(i); t.remove(i); continue; }
float r = 0.2f + age / 600f, y = (float) (pos.get(i).y + 0.02 - cam.y);
for (int k = 0; k < 36; k++) {
double a1 = Math.toRadians(k * 10), a2 = Math.toRadians((k + 1) * 10);
lines.vertex(entry, (float) (pos.get(i).x + Math.cos(a1) * r - cam.x), y, (float) (pos.get(i).z + Math.sin(a1) * r - cam.z)).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
lines.vertex(entry, (float) (pos.get(i).x + Math.cos(a2) * r - cam.x), y, (float) (pos.get(i).z + Math.sin(a2) * r - cam.z)).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
}
}
c.matrixStack().pop();
}
}
static class Trails extends Mod {
final List pts = new ArrayList<>(); final List t = new ArrayList<>();
Trails() { super("Trails", GLFW.GLFW_KEY_M, true, false); }
@Override void tick() { Vec3d p = mc.player.getPos().add(0, 0.1, 0); if (pts.isEmpty() || pts.get(pts.size() - 1).squaredDistanceTo(p) > 0.01) { pts.add(p); t.add(System.currentTimeMillis()); } }
@Override void world(WorldRenderContext c) {
if (pts.size() < 2 || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); long now = System.currentTimeMillis();
while (!t.isEmpty() && now - t.get(0) > 1000) { t.remove(0); pts.remove(0); }
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
for (int i = 0; i < pts.size() - 1; i++) {
lines.vertex(entry, (float) (pts.get(i).x - cam.x), (float) (pts.get(i).y - cam.y), (float) (pts.get(i).z - cam.z)).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
lines.vertex(entry, (float) (pts.get(i + 1).x - cam.x), (float) (pts.get(i + 1).y - cam.y), (float) (pts.get(i + 1).z - cam.z)).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
}
c.matrixStack().pop();
}
}
static class ChinaHat extends Mod {
ChinaHat() { super("ChinaHat", 0, false, false); }
@Override void world(WorldRenderContext c) {
if (mc.options.getPerspective().isFirstPerson() || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos();
c.matrixStack().push(); var lines = c.consumers().getBuffer(RenderLayer.getLines()); var entry = c.matrixStack().peek();
float tx = (float) (mc.player.getX() - cam.x), ty = (float) (mc.player.getY() + mc.player.getHeight() + 0.35 - cam.y), tz = (float) (mc.player.getZ() - cam.z);
for (int i = 0; i < 36; i++) {
double a1 = Math.toRadians(i * 10), a2 = Math.toRadians((i + 1) * 10);
float bx1 = (float) (tx + Math.cos(a1) * 0.55), bz1 = (float) (tz + Math.sin(a1) * 0.55), by = ty - 0.25f;
lines.vertex(entry, tx, ty, tz).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
lines.vertex(entry, bx1, by, bz1).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
lines.vertex(entry, bx1, by, bz1).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
lines.vertex(entry, (float) (tx + Math.cos(a2) * 0.55), by, (float) (tz + Math.sin(a2) * 0.55)).color(255, 60, 60, 255).normal(entry, 0, 1, 0);
}
c.matrixStack().pop();
}
}
static class AutoSprint extends Mod {
AutoSprint() { super("AutoSprint", GLFW.GLFW_KEY_I, true, false); }
@Override void tick() { if (mc.player.forwardSpeed > 0 && !mc.player.isSneaking()) mc.player.setSprinting(true); }
}
static class RainbowGui extends Mod { RainbowGui() { super("RainbowTheme", 0, false, false); } }
static class MiniHud extends Mod {
MiniHud() { super("HealthBar", 0, true, false); }
@Override void hud(DrawContext c) { int x = mc.getWindow().getScaledWidth() / 2 - 40, y = mc.getWindow().getScaledHeight() - 45; c.drawTextWithShadow(mc.textRenderer, "HP: " + (int) mc.player.getHealth(), x, y, themeColor()); }
}
static class LowHealthAlert extends Mod {
LowHealthAlert() { super("LowHPAlert", 0, true, false); }
@Override void hud(DrawContext c) { if (mc.player.getHealth() <= 6f) c.drawCenteredTextWithShadow(mc.textRenderer, "! LOW HP !", mc.getWindow().getScaledWidth() / 2, 35, 0xFFFF0000); }
}
static class NoFogGlow extends Mod {
NoFogGlow() { super("ClearGlowing", 0, false, false); }
@Override void tick() { if (mc.player.isGlowing()) mc.player.setGlowing(false); }
}
       }

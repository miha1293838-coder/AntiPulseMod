package com.antipulse;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.*;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class AntiPulseClient implements ClientModInitializer {
    public static final List<Mod> MODS = new ArrayList<>();
    private static final boolean[] KEYS = new boolean[512];

    @Override
    public void onInitializeClient() {
        MODS.addAll(List.of(
            new Hud(), new TargetHud(), new ArmorHud(), new Keystrokes(),
            new Fullbright(), new Zoom(), new PlayerEsp(), new Tracers(),
            new StorageEsp(), new JumpCircles(), new Trails(), new AutoSprint()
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
            int x = width / 2 - 60, y = 25;
            c.fill(x, y, x + 120, y + 18, 0xEEFF4444);
            c.drawCenteredTextWithShadow(textRenderer, "AntiPulse (RSHIFT)", x + 60, y + 5, -1);
            for (Mod m : MODS) {
                y += 18;
                c.fill(x, y, x + 120, y + 18, m.on ? 0xDD351515 : 0xDD121212);
                c.drawTextWithShadow(textRenderer, bind == m ? "Press key..." : m.name, x + 5, y + 5, m.on ? 0xFFFF5555 : -1);
            }
        }
        @Override public boolean mouseClicked(double mx, double my, int b) {
            int x = width / 2 - 60, y = 25;
            for (Mod m : MODS) {
                y += 18;
                if (mx >= x && mx <= x + 120 && my >= y && my < y + 18) {
                    if (b == 0) m.toggle(); else bind = m;
                    return true;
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

    static class Hud extends Mod {
        Hud() { super("HUD", GLFW.GLFW_KEY_H, true, false); }
        @Override void hud(DrawContext c) {
            c.drawTextWithShadow(mc.textRenderer, "AntiPulse | FPS: " + mc.getCurrentFps(), 5, 5, 0xFFFF5555);
            int y = 18;
            for (Mod m : MODS) if (m.on && m != this) { c.drawTextWithShadow(mc.textRenderer, "• " + m.name, 5, y, -1); y += 10; }
        }
    }

    static class TargetHud extends Mod {
        PlayerEntity t; long time;
        TargetHud() { super("TargetHUD", GLFW.GLFW_KEY_J, true, false); }
        @Override void tick() {
            if (mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() instanceof PlayerEntity p) { t = p; time = System.currentTimeMillis(); }
            if (System.currentTimeMillis() - time > 3000) t = null;
        }
        @Override void hud(DrawContext c) {
            if (t == null || !t.isAlive()) return;
            int x = mc.getWindow().getScaledWidth() / 2 + 10, y = mc.getWindow().getScaledHeight() / 2 + 10;
            c.fill(x, y, x + 100, y + 24, 0x90151515);
            c.drawTextWithShadow(mc.textRenderer, t.getName().getString() + " " + (int) t.getHealth() + "HP", x + 4, y + 8, -1);
        }
    }

    static class ArmorHud extends Mod {
        ArmorHud() { super("ArmorHUD", GLFW.GLFW_KEY_K, true, false); }
        @Override void hud(DrawContext c) {
            int cx = mc.getWindow().getScaledWidth() / 2, y = mc.getWindow().getScaledHeight() - 55, x = cx + 10;
            for (int i = 3; i >= 0; i--) { ItemStack s = mc.player.getInventory().getArmorStack(i); if (!s.isEmpty()) { c.drawItem(s, x, y); x += 16; } }
        }
    }

    static class Keystrokes extends Mod {
        Keystrokes() { super("Keystrokes", GLFW.GLFW_KEY_L, false, false); }
        @Override void hud(DrawContext c) {
            key(c, "W", 28, 95, mc.options.forwardKey.isPressed()); key(c, "A", 8, 115, mc.options.leftKey.isPressed());
            key(c, "S", 28, 115, mc.options.backKey.isPressed()); key(c, "D", 48, 115, mc.options.rightKey.isPressed());
        }
        void key(DrawContext c, String s, int x, int y, boolean p) { c.fill(x, y, x + 18, y + 18, p ? 0xAAFF4444 : 0x80101010); c.drawTextWithShadow(mc.textRenderer, s, x + 6, y + 5, -1); }
    }

    static class Fullbright extends Mod {
        Fullbright() { super("Fullbright", GLFW.GLFW_KEY_G, true, false); }
        @Override void tick() { mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false)); }
        @Override void disable() { mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION); }
    }

    static class Zoom extends Mod {
        int fov = 70;
        Zoom() { super("Zoom", GLFW.GLFW_KEY_C, false, true); }
        @Override void enable() { fov = mc.options.getFov().getValue(); mc.options.getFov().setValue(30); }
        @Override void disable() { mc.options.getFov().setValue(fov); }
    }

    static class PlayerEsp extends Mod {
        PlayerEsp() { super("PlayerESP", GLFW.GLFW_KEY_O, true, false); }
        @Override void world(WorldRenderContext c) {
            if (c.matrixStack() == null || c.consumers() == null) return;
            Vec3d cam = c.camera().getPos(); RenderSystem.disableDepthTest(); c.matrixStack().push(); c.matrixStack().translate(-cam.x, -cam.y, -cam.z);
            var lines = c.consumers().getBuffer(RenderLayer.getLines());
            for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player && p.isAlive()) VertexRendering.drawBox(c.matrixStack(), lines, p.getBoundingBox(), 1f, 0.2f, 0.2f, 1f);
            c.matrixStack().pop(); RenderSystem.enableDepthTest();
        }
    }

    static class Tracers extends Mod {
        Tracers() { super("Tracers", GLFW.GLFW_KEY_P, false, false); }
        @Override void world(WorldRenderContext c) {
            if (c.matrixStack() == null || c.consumers() == null) return;
            Vec3d cam = c.camera().getPos(), look = Vec3d.fromPolar(c.camera().getPitch(), c.camera().getYaw()).multiply(0.5);
            RenderSystem.disableDepthTest(); c.matrixStack().push(); Matrix4f m = c.matrixStack().peek().getPositionMatrix();
            var lines = c.consumers().getBuffer(RenderLayer.getLines());
            for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player && p.isAlive()) {
                lines.vertex(m, (float) look.x, (float) look.y, (float) look.z).color(1f, 0.3f, 0.3f, 1f).normal(0, 1, 0);
                lines.vertex(m, (float) (p.getX() - cam.x), (float) (p.getY() + 1 - cam.y), (float) (p.getZ() - cam.z)).color(1f, 0.3f, 0.3f, 1f).normal(0, 1, 0);
            }
            c.matrixStack().pop(); RenderSystem.enableDepthTest();
        }
    }

    static class StorageEsp extends Mod {
        StorageEsp() { super("StorageESP", GLFW.GLFW_KEY_B, false, false); }
        @Override void world(WorldRenderContext c) {
            if (c.matrixStack() == null || c.consumers() == null) return;
            Vec3d cam = c.camera().getPos(); int px = mc.player.getChunkPos().x, pz = mc.player.getChunkPos().z;
            RenderSystem.disableDepthTest(); c.matrixStack().push(); c.matrixStack().translate(-cam.x, -cam.y, -cam.z);
            var lines = c.consumers().getBuffer(RenderLayer.getLines());
            for (int cx = px - 3; cx <= px + 3; cx++) for (int cz = pz - 3; cz <= pz + 3; cz++) {
                WorldChunk ch = mc.world.getChunkManager().getWorldChunk(cx, cz);
              if (ch != null) for (BlockEntity be : ch.getBlockEntities().values())
if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof EnderChestBlockEntity || be instanceof ShulkerBoxBlockEntity)
VertexRendering.drawBox(c.matrixStack(), lines, new Box(be.getPos()), 1f, 0.7f, 0.1f, 1f);
}
c.matrixStack().pop(); RenderSystem.enableDepthTest();
}
}
static class JumpCircles extends Mod {
final List pos = new ArrayList<>(); final List t = new ArrayList<>(); boolean ground = true;
JumpCircles() { super("JumpCircles", GLFW.GLFW_KEY_N, true, false); }
@Override void tick() {
if (ground && !mc.player.isOnGround() && mc.player.getVelocity().y > 0.1) { pos.add(mc.player.getPos()); t.add(System.currentTimeMillis()); }
ground = mc.player.isOnGround();
}
@Override void world(WorldRenderContext c) {
if (pos.isEmpty() || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); long now = System.currentTimeMillis();
c.matrixStack().push(); Matrix4f m = c.matrixStack().peek().getPositionMatrix(); var lines = c.consumers().getBuffer(RenderLayer.getLines());
for (int i = pos.size() - 1; i >= 0; i--) {
long age = now - t.get(i); if (age > 800) { pos.remove(i); t.remove(i); continue; }
float r = 0.2f + age / 600f, a = 1f - age / 800f, y = (float) (pos.get(i).y + 0.02 - cam.y);
for (int k = 0; k < 36; k++) {
double a1 = Math.toRadians(k * 10), a2 = Math.toRadians((k + 1) * 10);
lines.vertex(m, (float) (pos.get(i).x + Math.cos(a1) * r - cam.x), y, (float) (pos.get(i).z + Math.sin(a1) * r - cam.z)).color(1f, 0.3f, 0.3f, a).normal(0, 1, 0);
lines.vertex(m, (float) (pos.get(i).x + Math.cos(a2) * r - cam.x), y, (float) (pos.get(i).z + Math.sin(a2) * r - cam.z)).color(1f, 0.3f, 0.3f, a).normal(0, 1, 0);
}
}
c.matrixStack().pop();
}
}
static class Trails extends Mod {
final List pts = new ArrayList<>(); final List t = new ArrayList<>();
Trails() { super("Trails", GLFW.GLFW_KEY_M, true, false); }
@Override void tick() {
Vec3d p = mc.player.getPos().add(0, 0.1, 0);
if (pts.isEmpty() || pts.get(pts.size() - 1).squaredDistanceTo(p) > 0.01) { pts.add(p); t.add(System.currentTimeMillis()); }
}
@Override void world(WorldRenderContext c) {
if (pts.size() < 2 || c.matrixStack() == null || c.consumers() == null) return;
Vec3d cam = c.camera().getPos(); long now = System.currentTimeMillis();
while (!t.isEmpty() && now - t.get(0) > 1000) { t.remove(0); pts.remove(0); }
c.matrixStack().push(); Matrix4f m = c.matrixStack().peek().getPositionMatrix(); var lines = c.consumers().getBuffer(RenderLayer.getLines());
for (int i = 0; i < pts.size() - 1; i++) {
lines.vertex(m, (float) (pts.get(i).x - cam.x), (float) (pts.get(i).y - cam.y), (float) (pts.get(i).z - cam.z)).color(1f, 0.3f, 0.3f, 1f).normal(0, 1, 0);
lines.vertex(m, (float) (pts.get(i + 1).x - cam.x), (float) (pts.get(i + 1).y - cam.y), (float) (pts.get(i + 1).z - cam.z)).color(1f, 0.3f, 0.3f, 1f).normal(0, 1, 0);
}
c.matrixStack().pop();
}
}
static class AutoSprint extends Mod {
AutoSprint() { super("AutoSprint", GLFW.GLFW_KEY_I, true, false); }
@Override void tick() { if (mc.player.forwardSpeed > 0 && !mc.player.isSneaking()) mc.player.setSprinting(true); }
}
              }

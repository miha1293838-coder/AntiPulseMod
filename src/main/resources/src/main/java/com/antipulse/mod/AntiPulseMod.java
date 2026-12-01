package com.antipulse.mod;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.stream.Collectors;

public class AntiPulseMod implements ClientModInitializer {
    public static MinecraftClient mc;
    public static final List<Module> MODULES = new ArrayList<>();
    private static KeyBinding openGuiKey;

    @Override
    public void onInitializeClient() {
        mc = MinecraftClient.getInstance();
        registerFirst32();
        AntiPulseExtra.registerSecond32(MODULES);

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.antipulse.clickgui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.antipulse"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                client.setScreen(new ClickGuiScreen());
            }
            for (Module m : MODULES) {
                if (m.isEnabled()) m.onTick();
            }
        });

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            for (Module m : MODULES) {
                if (m.isEnabled()) m.onRender2D(ctx);
            }
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(this::onRenderWorld);
    }

    private void onRenderWorld(WorldRenderContext context) {
        if (mc == null || mc.player == null || mc.world == null) return;

        MatrixStack matrices = context.matrixStack();
        Vec3d cam = context.camera().getPos();
        float td = context.tickCounter().getTickDelta(true);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Module m : MODULES) {
            if (m.isEnabled()) m.onRender3D(matrices, cam, td);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    // ================= БЕЗОПАСНЫЙ РЕНДЕР СКРУГЛЕНИЙ (1.21.4) =================

    public static void drawRoundedRect(DrawContext context, float x, float y, float width, float height, float radius, int color) {
        if (width <= 0 || height <= 0) return;
        float rClamped = Math.min(radius, Math.min(width, height) / 2.0f);

        float a = ((color >> 24) & 0xFF) / 255.0f;
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        buffer.vertex(matrix, x + width / 2.0f, y + height / 2.0f, 0).color(r, g, b, a);

        float[][] centers = {
            {x + width - rClamped, y + rClamped},
            {x + width - rClamped, y + height - rClamped},
            {x + rClamped, y + height - rClamped},
            {x + rClamped, y + rClamped}
        };

        for (int c = 0; c < 4; c++) {
            double startAngle = -Math.PI / 2.0 + c * (Math.PI / 2.0);
            for (int i = 0; i <= 8; i++) {
                double angle = startAngle + (Math.PI / 2.0) * i / 8.0;
                float vx = centers[c][0] + (float) Math.cos(angle) * rClamped;
                float vy = centers[c][1] + (float) Math.sin(angle) * rClamped;
                buffer.vertex(matrix, vx, vy, 0).color(r, g, b, a);
            }
        }
        buffer.vertex(matrix, x + width - rClamped, y, 0).color(r, g, b, a);

        BuiltBuffer built = buffer.endNullable();
        if (built != null) {
            BufferRenderer.drawWithGlobalProgram(built);
        }
        RenderSystem.disableBlend();
    }

    // ================= ИСПРАВЛЕННЫЙ CLICK GUI (1.21.4) =================

    public static class ClickGuiScreen extends Screen {
        private final Set<Module> expanded = new HashSet<>();

        public ClickGuiScreen() {
            super(Text.literal("Anti-Pulse"));
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            ctx.fill(0, 0, this.width, this.height, 0x7707070D);

            int startX = 16;
            int panelW = 108;

            for (Category cat : Category.values()) {
                int y = 20;

                drawRoundedRect(ctx, startX, y, panelW, 19, 5, 0xFF6A1B9A);
                ctx.drawTextWithShadow(this.textRenderer, cat.title, startX + 7, y + 6, 0xFFFFFFFF);
                y += 21;

                List<Module> list = MODULES.stream().filter(m -> m.category == cat).collect(Collectors.toList());
                for (Module m : list) {
                    boolean hovered = mouseX >= startX && mouseX <= startX + panelW && mouseY >= y && mouseY <= y + 16;
                    int bgColor = m.isEnabled()
                            ? (hovered ? 0xEE5A189A : 0xDD3C096C)
                            : (hovered ? 0xDD1E1E2E : 0xCC12121A);

                    drawRoundedRect(ctx, startX, y, panelW, 16, 3, bgColor);
                    ctx.drawTextWithShadow(this.textRenderer, m.name, startX + 6, y + 4, m.isEnabled() ? 0xFFF3D5FF : 0xFFCCCCCC);

                    if (!m.settings.isEmpty()) {
                        String mark = expanded.contains(m) ? "-" : "+";
                        ctx.drawTextWithShadow(this.textRenderer, mark, startX + panelW - 11, y + 4, 0xFF9D4EDD);
                    }
                    y += 17;

                    if (expanded.contains(m)) {
                        for (Setting s : m.settings) {
                            boolean sHover = mouseX >= startX + 2 && mouseX <= startX + panelW - 2 && mouseY >= y && mouseY <= y + 14;
                            ctx.fill(startX + 2, y, startX + panelW - 2, y + 14, sHover ? 0xFF1A1A26 : 0xEE0B0B10);
                            ctx.drawTextWithShadow(this.textRenderer, s.getLabel(), startX + 6, y + 3, 0xFFC77DFF);
                            y += 14;
                        }
                    }
                }
                startX += panelW + 8;
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int startX = 16;
            int panelW = 108;

            for (Category cat : Category.values()) {
                int y = 41;
                List<Module> list = MODULES.stream().filter(m -> m.category == cat).collect(Collectors.toList());
                for (Module m : list) {
                    if (mouseX >= startX && mouseX <= startX + panelW && mouseY >= y && mouseY <= y + 16) {
                        if (button == 0) m.toggle();
                        else if (button == 1 && !m.settings.isEmpty()) {
                            if (expanded.contains(m)) expanded.remove(m); else expanded.add(m);
                        }
                        return true;
                    }
                    y += 17;

                    if (expanded.contains(m)) {
                        for (Setting s : m.settings) {
                            if (mouseX >= startX + 2 && mouseX <= startX + panelW - 2 && mouseY >= y && mouseY <= y + 14 && button == 0) {
                                s.onClick();
                                return true;
                            }
                            y += 14;
                        }
                    }
                }
                startX += panelW + 8;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    // ================= BASE CLASSES =================

    public enum Category {
        HUD("HUD"), PARTICLES("Particles"), CAMERA("Camera"), WORLD("World"), COSMETICS("Cosmetics");
        public final String title;
        Category(String title) { this.title = title; }
    }

    public static abstract class Setting {
        public final String name;
        public Setting(String name) { this.name = name; }
        public abstract String getLabel();
        public abstract void onClick();
    }

    public static class BoolSet extends Setting {
public boolean val;
public BoolSet(String name, boolean val) { super(name); this.val = val; }
public boolean isEnabled() { return val; }
public String getLabel() { return name + ": " + (val ? "ON" : "OFF"); }
public void onClick() { val = !val; }
}
public static class NumSet extends Setting {
public double val, min, max, step;
public NumSet(String name, double val, double min, double max, double step) {
super(name); this.val = val; this.min = min; this.max = max; this.step = step;
}
public double getValue() { return val; }
public String getLabel() { return name + ": " + Math.round(val * 100.0) / 100.0; }
public void onClick() { val = (val + step > max) ? min : val + step; }
}
public static class ModeSet extends Setting {
public final List modes;
public int idx = 0;
public ModeSet(String name, String... modes) { super(name); this.modes = Arrays.asList(modes); }
public String getMode() { return modes.get(idx); }
public String getLabel() { return name + ": " + getMode(); }
public void onClick() { idx = (idx + 1) % modes.size(); }
}
public static class Module {
public final String name;
public final Category category;
public boolean enabled;
public final List settings = new ArrayList<>();
public Module(String name, Category category, Setting... s) {
this.name = name;
this.category = category;
this.settings.addAll(Arrays.asList(s));
}
public void toggle() { enabled = !enabled; }
public boolean isEnabled() { return enabled; }
public void onTick() {}
public void onRender2D(DrawContext ctx) {}
public void onRender3D(MatrixStack matrices, Vec3d cam, float tickDelta) {}
}
public record TimedPos(Vec3d pos, long time) {}
// ================= FIRST 32 MODULES =================
private void registerFirst32() {
BoolSet wmFps = new BoolSet("FPS", true);
Module wm = new Module("Watermark", Category.HUD, wmFps) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
String t = "ANTI-PULSE" + (wmFps.isEnabled() ? " | " + mc.getCurrentFps() + " FPS" : "");
drawRoundedRect(ctx, 8, 8, mc.textRenderer.getWidth(t) + 12, 18, 4, 0xCC101018);
ctx.drawTextWithShadow(mc.textRenderer, t, 14, 13, 0xFFE0AAFF);
}
};
wm.toggle();
MODULES.add(wm);
MODULES.add(new Module("TargetHUD", Category.HUD) {
float anim = 20f;
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || !(mc.targetedEntity instanceof LivingEntity target)) return;
int x = mc.getWindow().getScaledWidth() / 2 + 15, y = mc.getWindow().getScaledHeight() / 2 + 15, w = 125;
float hp = MathHelper.clamp(target.getHealth(), 0, target.getMaxHealth());
anim = MathHelper.lerp(0.15f, anim, hp);
drawRoundedRect(ctx, x, y, w, 40, 6, 0xCC10101A);
drawRoundedRect(ctx, x + 8, y + 24, w - 16, 6, 3, 0x44FFFFFF);
drawRoundedRect(ctx, x + 8, y + 24, (w - 16) * (anim / target.getMaxHealth()), 6, 3, 0xFF9D4EDD);
String name = target instanceof PlayerEntity p ? p.getGameProfile().getName() : target.getName().getString();
ctx.drawTextWithShadow(mc.textRenderer, name, x + 8, y + 7, 0xFFFFFFFF);
ctx.drawTextWithShadow(mc.textRenderer, String.format("%.1f", hp), x + w - 28, y + 7, 0xFFE0AAFF);
}
});
MODULES.add(new Module("Keystrokes", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int x = 10, y = 35, s = 22, g = 2;
drawKey(ctx, mc.options.forwardKey, "W", x + s + g, y, s, s);
drawKey(ctx, mc.options.leftKey, "A", x, y + s + g, s, s);
drawKey(ctx, mc.options.backKey, "S", x + s + g, y + s + g, s, s);
drawKey(ctx, mc.options.rightKey, "D", x + (s + g) * 2, y + s + g, s, s);
drawKey(ctx, mc.options.attackKey, "LMB", x, y + (s + g) * 2, (s * 3 + g) / 2, 18);
drawKey(ctx, mc.options.useKey, "RMB", x + (s * 3 + g) / 2 + g, y + (s + g) * 2, (s * 3 + g) / 2, 18);
}
void drawKey(DrawContext ctx, KeyBinding k, String l, int x, int y, int w, int h) {
drawRoundedRect(ctx, x, y, w, h, 4, k.isPressed() ? 0xDD7B2CBF : 0xAA101018);
ctx.drawTextWithShadow(mc.textRenderer, l, x + (w - mc.textRenderer.getWidth(l)) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
}
});
MODULES.add(new Module("ArmorHUD", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int x = mc.getWindow().getScaledWidth() / 2 + 12, y = mc.getWindow().getScaledHeight() - 56;
for (int i = 3; i >= 0; i--) {
ItemStack st = mc.player.getInventory().getArmorStack(i);
if (!st.isEmpty()) { ctx.drawItem(st, x, y); ctx.drawStackOverlay(mc.textRenderer, st, x, y); x += 18; }
}
}
});
MODULES.add(new Module("PotionsHUD", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int y = 120;
for (StatusEffectInstance e : mc.player.getStatusEffects()) {
String t = e.getEffectType().value().getName().getString() + " (" + StatusEffectUtil.getDurationText(e, 1f, 20f).getString() + ")";
drawRoundedRect(ctx, 10, y, mc.textRenderer.getWidth(t) + 10, 15, 4, 0xAA101018);
ctx.drawTextWithShadow(mc.textRenderer, t, 15, y + 4, 0xFFE0AAFF);
y += 18;
}
}
});
MODULES.add(new Module("Cooldowns", Category.HUD) {
final Item[] items = {Items.ENDER_PEARL, Items.CHORUS_FRUIT, Items.GOLDEN_APPLE, Items.SHIELD};
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int y = 210;
for (Item i : items) {
float p = mc.player.getItemCooldownManager().getCooldownProgress(i.getDefaultStack(), 0);
if (p > 0) {
String t = i.getName().getString() + ": " + (int)(p * 100) + "%";
drawRoundedRect(ctx, 10, y, mc.textRenderer.getWidth(t) + 10, 15, 4, 0xAA101018);
ctx.drawTextWithShadow(mc.textRenderer, t, 15, y + 4, 0xFF9D4EDD);
y += 18;
}
}
}
});
MODULES.add(new Module("InventoryHUD", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int sx = mc.getWindow().getScaledWidth() - 172, sy = mc.getWindow().getScaledHeight() - 66;
drawRoundedRect(ctx, sx - 4, sy - 4, 168, 60, 5, 0xAA101018);
for (int i = 9; i < 36; i++) {
ItemStack st = mc.player.getInventory().getStack(i);
if (!st.isEmpty()) {
int x = sx + ((i - 9) % 9) * 18, y = sy + ((i - 9) / 9) * 18;
ctx.drawItem(st, x, y); ctx.drawStackOverlay(mc.textRenderer, st, x, y);
}
}
}
});
MODULES.add(new Module("BPSCounter", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
double bps = Math.hypot(mc.player.getX() - mc.player.prevX, mc.player.getZ() - mc.player.prevZ) * 20.0;
String t = String.format("BPS: %.2f", bps);
int y = mc.getWindow().getScaledHeight() - 25;
drawRoundedRect(ctx, 10, y, mc.textRenderer.getWidth(t) + 10, 16, 4, 0xAA101018);
ctx.drawTextWithShadow(mc.textRenderer, t, 15, y + 4, 0xFFFFFFFF);
}
});
MODULES.add(new Module("ServerInfo", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null || mc.getNetworkHandler() == null) return;
PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
String ip = mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "Local";
String t = ip + " | " + (e != null ? e.getLatency() : 0) + " ms";
int y = mc.getWindow().getScaledHeight() - 44;
drawRoundedRect(ctx, 10, y, mc.textRenderer.getWidth(t) + 10, 16, 4, 0xAA101018);
ctx.drawTextWithShadow(mc.textRenderer, t, 15, y + 4, 0xFFFFFFFF);
}
});
NumSet chSize = new NumSet("Size", 5, 2, 12, 1), chGap = new NumSet("Gap", 3, 1, 8, 1);
MODULES.add(new Module("Crosshair+", Category.HUD, chSize, chGap) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int cx = mc.getWindow().getScaledWidth() / 2, cy = mc.getWindow().getScaledHeight() / 2;
int s = (int) chSize.getValue(), g = (int) chGap.getValue(), c = 0xFFE0AAFF;
ctx.fill(cx - g - s, cy, cx - g, cy + 1, c); ctx.fill(cx + g + 1, cy, cx + g + s + 1, cy + 1, c);
ctx.fill(cx, cy - g - s, cx + 1, cy - g, c); ctx.fill(cx, cy + g + 1, cx + 1, cy + g + s + 1, c);
}
});
MODULES.add(new Module("HotbarSmooth", Category.HUD) {
float slot = 0f;
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
slot = MathHelper.lerp(0.25f, slot, mc.player.getInventory().selectedSlot);
drawRoundedRect(ctx, mc.getWindow().getScaledWidth() / 2f - 91 + slot * 20, mc.getWindow().getScaledHeight() - 22, 22, 22, 4, 0x669D4EDD);
}
});
MODULES.add(new Module("PaperDoll", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int x = mc.getWindow().getScaledWidth() - 35, y = 140;
InventoryScreen.drawEntity(ctx, x - 20, y - 45, x + 20, y + 10, 22, 0.0625f, x, y - 20, mc.player);
}
});
MODULES.add(new Module("ArrayList", Category.HUD) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null) return;
int sw = mc.getWindow().getScaledWidth(), y = 8;
List active = MODULES.stream().filter(Module::isEnabled)
.sorted(Comparator.comparingInt((Module m) -> mc.textRenderer.getWidth(m.name)).reversed()).toList();
for (Module m : active) {
int w = mc.textRenderer.getWidth(m.name) + 10;
drawRoundedRect(ctx, sw - w - 8, y, w, 15, 3, 0xAA101018);
ctx.drawTextWithShadow(mc.textRenderer, m.name, sw - w - 3, y + 4, 0xFFE0AAFF);
y += 17;
}
}
});
MODULES.add(new Module("Scoreboard+", Category.HUD));
MODULES.add(new Module("BossBar+", Category.HUD));
MODULES.add(new Module("ChatAnimations", Category.HUD));
NumSet jcRad = new NumSet("Radius", 1.5, 0.5, 3.0, 0.1), jcTime = new NumSet("Time", 1000, 400, 2500, 200);
MODULES.add(new Module("JumpCircles", Category.PARTICLES, jcRad, jcTime) {
final List circles = new ArrayList<>();
boolean wasGround = true;
@Override public void onTick() {
if (mc == null || mc.player == null) return;
if (wasGround && !mc.player.isOnGround() && mc.player.getVelocity().y > 0) circles.add(new TimedPos(mc.player.getPos(), System.currentTimeMillis()));
wasGround = mc.player.isOnGround();
circles.removeIf(c -> System.currentTimeMillis() - c.time > jcTime.getValue());
}
@Override public void onRender3D(MatrixStack matrices, Ve

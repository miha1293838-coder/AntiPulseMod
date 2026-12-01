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
            // Затемнение без конфликта с blur в 1.21.4
            ctx.fill(0, 0, this.width, this.height, 0x7707070D);

            int startX = 16;
            int panelW = 108;

            for (Category cat : Category.values()) {
                int y = 20;

                // Шапка категории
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
@Override public void onRender3D(MatrixStack matrices, Vec3d cam, float tickDelta) {
long now = System.currentTimeMillis();
Tessellator tess = Tessellator.getInstance();
for (TimedPos c : circles) {
float progress = (float) (now - c.time) / (float) jcTime.getValue();
if (progress > 1.0f) continue;
float r = (float) (jcRad.getValue() * Math.sin(progress * Math.PI * 0.5)), alpha = 1.0f - progress;
matrices.push();
matrices.translate(c.pos.x - cam.x, c.pos.y - cam.y + 0.02, c.pos.z - cam.z);
Matrix4f mat = matrices.peek().getPositionMatrix();
BufferBuilder buf = tess.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
for (int i = 0; i <= 48; i++) {
double a = (2.0 * Math.PI * i) / 48;
float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
buf.vertex(mat, cos * r, 0, sin * r).color(0.62f, 0.30f, 0.87f, alpha);
buf.vertex(mat, cos * r * 0.85f, 0, sin * r * 0.85f).color(0.48f, 0.17f, 0.75f, 0.0f);
}
BuiltBuffer built = buf.endNullable();
if (built != null) BufferRenderer.drawWithGlobalProgram(built);
matrices.pop();
}
}
});
NumSet trTime = new NumSet("Time", 600, 200, 2000, 200);
MODULES.add(new Module("Trails", Category.PARTICLES, trTime) {
final List points = new ArrayList<>();
@Override public void onTick() {
if (mc == null || mc.player == null) return;
Vec3d p = mc.player.getPos();
if (points.isEmpty() || points.get(points.size() - 1).pos.distanceTo(p) > 0.05) points.add(new TimedPos(p, System.currentTimeMillis()));
points.removeIf(pt -> System.currentTimeMillis() - pt.time > trTime.getValue());
}
@Override public void onRender3D(MatrixStack matrices, Vec3d cam, float tickDelta) {
if (points.size() < 2 || mc == null || mc.player == null) return;
long now = System.currentTimeMillis();
float maxTime = (float) trTime.getValue(), h = mc.player.getHeight() * 0.85f;
Matrix4f mat = matrices.peek().getPositionMatrix();
BufferBuilder buf = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
for (TimedPos p : points) {
float prog = 1.0f - ((now - p.time) / maxTime);
if (prog <= 0) continue;
float x = (float) (p.pos.x - cam.x), y = (float) (p.pos.y - cam.y), z = (float) (p.pos.z - cam.z);
buf.vertex(mat, x, y + h, z).color(0.62f, 0.30f, 0.87f, prog * 0.7f);
buf.vertex(mat, x, y + 0.05f, z).color(0.48f, 0.17f, 0.75f, 0.0f);
}
BuiltBuffer built = buf.endNullable();
if (built != null) BufferRenderer.drawWithGlobalProgram(built);
}
});
MODULES.add(new Module("DamageTint", Category.PARTICLES) {
@Override public void onRender2D(DrawContext ctx) {
if (mc == null || mc.player == null || mc.player.getHealth() >= 8f) return;
int a = (int) ((8f - mc.player.getHealth()) / 8f * 90), c = (a << 24) | 0xFF0033;
int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
ctx.fillGradient(0, 0, w, 25, c, 0x00FF0033);
ctx.fillGradient(0, h - 25, w, h, 0x00FF0033, c);
}
});
MODULES.add(new Module("HitParticles", Category.PARTICLES, new ModeSet("Style", "Hearts", "Sparks", "Crit")));
MODULES.add(new Module("KillEffects", Category.PARTICLES, new ModeSet("Effect", "Lightning", "Explosion", "Soul")));
MODULES.add(new Module("TotemPopParticles", Category.PARTICLES, new ModeSet("Color", "Purple", "Cyan", "Gold")));
MODULES.add(new Module("HitColor", Category.PARTICLES, new ModeSet("Tint", "Purple", "Red", "White")));
MODULES.add(new Module("EnchantGlint", Category.PARTICLES, new ModeSet("Glint", "Neon", "Crimson", "Rainbow")));
MODULES.add(new Module("WeatherParticles", Category.PARTICLES, new ModeSet("Particles", "Sakura", "Snow", "Ash")));
MODULES.add(new Module("SoulParticles", Category.PARTICLES, new NumSet("Count", 12, 4, 30, 2)));
MODULES.add(new Module("Footsteps", Category.PARTICLES, new NumSet("Life", 1500, 500, 3000, 250)));
MODULES.add(new Module("AuraRings", Category.PARTICLES, new NumSet("Speed", 1.5, 0.5, 4.0, 0.5)));
MODULES.add(new Module("BlockBreak+", Category.PARTICLES, new BoolSet("Smooth Box", true)));
MODULES.add(new Module("FireOverlayLow", Category.PARTICLES, new NumSet("Offset", -0.35, -0.6, 0.0, 0.05)));
MODULES.add(new Module("ViewModel", Category.CAMERA, new NumSet("X", 0, -0.8, 0.8, 0.05), new NumSet("Y", 0, -0.8, 0.8, 0.05), new NumSet("Z", 0, -0.8, 0.8, 0.05)));
MODULES.add(new Module("SwingAnimations", Category.CAMERA, new ModeSet("Style", "Smooth", "1.7", "Spin", "Wave")));
}
                                                                      }

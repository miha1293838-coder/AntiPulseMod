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
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Module m : MODULES) {
            if (m.isEnabled()) m.onRender3D(matrices, cam, td);
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawRoundedRect(DrawContext context, float x, float y, float width, float height, float radius, int color) {
        float a = ((color >> 24) & 0xFF) / 255.0f;
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        buffer.vertex(matrix, x + width / 2.0f, y + height / 2.0f, 0).color(r, g, b, a);

        float[][] centers = {
            {x + width - radius, y + radius},
            {x + width - radius, y + height - radius},
            {x + radius, y + height - radius},
            {x + radius, y + radius}
        };

        for (int c = 0; c < 4; c++) {
            double startAngle = -Math.PI / 2.0 + c * (Math.PI / 2.0);
            for (int i = 0; i <= 10; i++) {
                double angle = startAngle + (Math.PI / 2.0) * i / 10.0;
                buffer.vertex(matrix, centers[c] + (float) Math.cos(angle) * radius, centers[c] + (float) Math.sin(angle) * radius, 0).color(r, g, b, a);
            }
        }
        buffer.vertex(matrix, x + width - radius, y, 0).color(r, g, b, a);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.disableBlend();
    }

    // ================= CLICK GUI =================

    public static class ClickGuiScreen extends Screen {
        private final Set<Module> expanded = new HashSet<>();

        public ClickGuiScreen() { super(Text.literal("Anti-Pulse")); }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            ctx.fill(0, 0, this.width, this.height, 0x6608080F);
            int startX = 15, panelW = 105;

            for (Category cat : Category.values()) {
                int y = 20;
                drawRoundedRect(ctx, startX, y, panelW, 18, 4, 0xEE5A189A);
                ctx.drawTextWithShadow(textRenderer, cat.title, startX + 6, y + 5, 0xFFFFFFFF);
                y += 20;

                List<Module> list = MODULES.stream().filter(m -> m.category == cat).collect(Collectors.toList());
                for (Module m : list) {
                    drawRoundedRect(ctx, startX, y, panelW, 15, 3, m.isEnabled() ? 0xDD3C096C : 0xCC12121A);
                    ctx.drawTextWithShadow(textRenderer, m.name, startX + 5, y + 4, m.isEnabled() ? 0xFFE0AAFF : 0xFFBBBBBB);
                    if (!m.settings.isEmpty()) {
                        ctx.drawTextWithShadow(textRenderer, expanded.contains(m) ? "-" : "+", startX + panelW - 10, y + 4, 0xFF888888);
                    }
                    y += 16;

                    if (expanded.contains(m)) {
                        for (Setting s : m.settings) {
                            ctx.fill(startX + 2, y, startX + panelW - 2, y + 14, 0xEE0B0B10);
                            ctx.drawTextWithShadow(textRenderer, s.getLabel(), startX + 6, y + 3, 0xFF9D4EDD);
                            y += 14;
                        }
                    }
                }
                startX += panelW + 8;
            }
            super.render(ctx, mouseX, mouseY, delta);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int startX = 15, panelW = 105;
            for (Category cat : Category.values()) {
                int y = 40;
                List<Module> list = MODULES.stream().filter(m -> m.category == cat).collect(Collectors.toList());
                for (Module m : list) {
                    if (mouseX >= startX && mouseX <= startX + panelW && mouseY >= y && mouseY <= y + 15) {
                        if (button == 0) m.toggle();
                        else if (button == 1 && !m.settings.isEmpty()) {
                            if (expanded.contains(m)) expanded.remove(m); else expanded.add(m);
                        }
                        return true;
                    }
                    y += 16;
                    if (expanded.contains(m)) {
                        for (Setting s : m.settings) {
                            if (mouseX >= startX && mouseX <= startX + panelW && mouseY >= y && mouseY <= y + 14 && button == 0) {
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
        public boolean shouldPause() { return false; }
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
        public final List<String> modes;
        public int idx = 0;
      "Spin", "Wave")));
}
}

---
  

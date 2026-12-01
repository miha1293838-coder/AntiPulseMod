package com.antipulse.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AntiPulseMod implements ClientModInitializer {
    private static KeyBinding openGuiKey;

    // Цветовая тема (Сине-фиолетовый неон)
    public static final Color PRIMARY = new Color(45, 130, 255);
    public static final Color SECONDARY = new Color(175, 65, 255);
    public static final Color BACKGROUND = new Color(16, 18, 24, 215);

    // Модули
    public static final Map<String, Boolean> MODULES = new LinkedHashMap<>();

    // Данные для TargetHUD
    private static LivingEntity currentTarget = null;
    private static long lastHitTime = 0L;
    private static float animatedHp = 0f;

    static {
        MODULES.put("AntiPulse Hub", true);
        MODULES.put("TargetHUD", true);
        MODULES.put("ArrayList", true);
        MODULES.put("Keystrokes", true);
        MODULES.put("ArmorHUD", true);
        MODULES.put("PulseHit", true);
        MODULES.put("ChinaHat", true);
        MODULES.put("Trails", true);
        MODULES.put("PotatoMode", false);
    }

    public static boolean isEnabled(String name) {
        return MODULES.getOrDefault(name, false);
    }

    public static void toggle(String name) {
        if (MODULES.containsKey(name)) {
            MODULES.put(name, !MODULES.get(name));
        }
    }

    public static int getPulseColor(int offset) {
        double wave = Math.sin((System.currentTimeMillis() + offset * 150L) / 600.0);
        float factor = (float) ((wave + 1.0) / 2.0);
        int r = (int) (PRIMARY.getRed() + (SECONDARY.getRed() - PRIMARY.getRed()) * factor);
        int g = (int) (PRIMARY.getGreen() + (SECONDARY.getGreen() - PRIMARY.getGreen()) * factor);
        int b = (int) (PRIMARY.getBlue() + (SECONDARY.getBlue() - PRIMARY.getBlue()) * factor);
        return new Color(r, g, b, 255).getRGB();
    }

    @Override
    public void onInitializeClient() {
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.antipulse.gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.antipulse"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new AntiPulseGuiScreen());
                }
            }
        });

        // Эффект импульса при ударе + активация TargetHUD
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient && entity instanceof LivingEntity target) {
                if (isEnabled("TargetHUD")) {
                    currentTarget = target;
                    lastHitTime = System.currentTimeMillis();
                }

                if (isEnabled("PulseHit")) {
                    Vec3d center = target.getPos().add(0, target.getHeight() * 0.5, 0);
                    int points = isEnabled("PotatoMode") ? 10 : 24;
                    double radius = 0.75;

                    DustParticleEffect bluePulse = new DustParticleEffect(0x2D82FF, 1.1f);
                    DustParticleEffect purplePulse = new DustParticleEffect(0xAF41FF, 1.1f);

                    for (int i = 0; i < points; i++) {
                        double angle = 2 * Math.PI * i / points;
                        double offsetX = Math.cos(angle) * radius;
                        double offsetZ = Math.sin(angle) * radius;

                        world.addParticle((i % 2 == 0) ? bluePulse : purplePulse,
                                center.x + offsetX, center.y, center.z + offsetZ,
                                offsetX * 0.15, 0.05, offsetZ * 0.15);

                        if (i % 4 == 0 && !isEnabled("PotatoMode")) {
                            world.addParticle(ParticleTypes.END_ROD,
                                    center.x + offsetX, center.y, center.z + offsetZ,
                                    offsetX * 0.2, 0.1, offsetZ * 0.2);
                        }
                    }
                }
            }
            return ActionResult.PASS;
        });

        // Отрисовка всего Хаба
        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            if (isEnabled("AntiPulse Hub")) {
                renderHud(context);
            }
        });
    }

    private static void renderHud(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        TextRenderer font = mc.textRenderer;
        int screenWidth = mc.getWindow().getScaledWidth();
        int screenHeight = mc.getWindow().getScaledHeight();

        // 1. Watermark
        String title = "AntiPulse";
        String potatoTag = isEnabled("PotatoMode") ? " [Potato]" : "";
        String coords = String.format("%s | %d FPS | XYZ: %d, %d, %d",
                potatoTag, mc.getCurrentFps(), (int) mc.player.getX(), (int) mc.player.getY(), (int) mc.player.getZ());

        int wWidth = font.getWidth(title + coords) + 16;
        context.fill(10, 10, 10 + wWidth, 30, BACKGROUND.getRGB());
        context.fillGradient(10, 10, 10 + wWidth, 12, PRIMARY.getRGB(), SECONDARY.getRGB());

        int textX = 18;
        for (int i = 0; i < title.length(); i++) {
            String ch = String.valueOf(title.charAt(i));
            context.drawTextWithShadow(font, ch, textX, 16, getPulseColor(i));
            textX += font.getWidth(ch);
        }
        context.drawTextWithShadow(font, coords, textX, 16, new Color(180, 185, 195).getRGB());

        // 2. TargetHUD
        if (isEnabled("TargetHUD") && currentTarget != null
                && System.currentTimeMillis() - lastHitTime < 3000 && currentTarget.isAlive()) {
            int tWidth = 135;
            context.fill(10, 36, 10 + tWidth, 70, BACKGROUND.getRGB());
            context.fillGradient(10, 36, 10 + tWidth, 38, SECONDARY.getRGB(), PRIMARY.getRGB());

            String name = currentTarget.getName().getString();
            float hp = currentTarget.getHealth();
            float maxHp = currentTarget.getMaxHealth();
            animatedHp += (hp - animatedHp) * 0.15f;
            float hpPercent = Math.min(1.0f, Math.max(0.0f, animatedHp / maxHp));

            context.drawTextWithShadow(font, name, 18, 42, Color.WHITE.getRGB());
            String hpText = String.format("%.1f HP", hp);
            context.drawTextWithShadow(font, hpText, 10 + tWidth - font.getWidth(hpText) - 8, 42, new Color(200, 200, 210).getRGB());

            int barWidth = tWidth - 16;
            context.fill(18, 56, 18 + barWidth, 62, new Color(35, 38, 48).getRGB());
            context.fillGradient(18, 56, 18 + (int) (barWidth * hpPercent), 62, PRIMARY.getRGB(), SECONDARY.getRGB());
        }

        // 3. ArrayList
        if (isEnabled("ArrayList")) {
            List<String> enabledMods = MODULES.entrySet().stream()
                    .filter(Map.Entry::getValue)
                    .map(Map.Entry::getKey)
                    .sorted(Comparator.comparingInt((String s) -> font.getWidth(s)).reversed())
                    .toList();

            int y = 10;
            int rightX = screenWidth - 10;
            for (int i = 0; i < enabledMods.size(); i++) {
                String mod = enabledMods.get(i);
                int boxWidth = font.getWidth(mod) + 10;
                int x = rightX - boxWidth;
                context.fill(x, y, rightX, y + 14, BACKGROUND.getRGB());
                int color = getPulseColor(i * 2);
                context.fill(rightX - 2, y, rightX, y + 14, color);
                context.drawTextWithShadow(font, mod, x + 4, y + 3, color);
                y += 14;
            }
        }

        // 4. Keystrokes
        if (isEnabled("Keystrokes")) {
            int kx = 10;
            int ky = screenHeight - 65;
            int size = 18;
            int gap = 2;
            drawKey(context, font, "W", kx + size + gap, ky, size, size, mc.options.forwardKey.isPressed());
            drawKey(context, font, "A", kx, ky + size + gap, size, size, mc.options.leftKey.isPressed());
            drawKey(context, font, "S", kx + size + gap, ky + size + gap, size, size, mc.options.backKey.isPressed());
            drawKey(context, font, "D", kx + (size + gap) * 2, ky + size + gap, size, size, mc.options.rightKey.isPressed());
            drawKey(context, font, "SPACE", kx, ky + (size + gap) * 2, size * 3 + gap * 2, 14, mc.options.jumpKey.isPressed());
        }

        // 5. ArmorHUD
        if (isEnabled("ArmorHUD")) {
            int ax = screenWidth / 2 + 12;
            int ay = screenHeight - 56;
            int offsetX = 0;
            for (int i = 3; i >= 0; i--) {
                ItemStack stack = mc.player.getInventory().getArmorStack(i);
                if (!stack.isEmpty()) {
                    context.drawItem(stack, ax + offsetX, ay);
  

package com.antipulse.mod.hud;

import com.antipulse.mod.modules.ModuleManager;
import com.antipulse.mod.render.ThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

import java.awt.Color;
import java.util.Comparator;
import java.util.List;

public class AntiPulseHud {
    private static LivingEntity currentTarget = null;
    private static long lastHitTime = 0L;
    private static float animatedHp = 0f;

    public static void onAttack(LivingEntity target) {
        currentTarget = target;
        lastHitTime = System.currentTimeMillis();
    }

    public static void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        TextRenderer font = mc.textRenderer;
        int screenWidth = mc.getWindow().getScaledWidth();
        int screenHeight = mc.getWindow().getScaledHeight();

        // 1. Watermark
        renderWatermark(context, font, mc, 10, 10);

        // 2. TargetHUD
        if (ModuleManager.isEnabled("TargetHUD") && currentTarget != null
                && System.currentTimeMillis() - lastHitTime < 3000 && currentTarget.isAlive()) {
            renderTargetHud(context, font, 10, 36, currentTarget);
        }

        // 3. ArrayList
        if (ModuleManager.isEnabled("ArrayList")) {
            renderArrayList(context, font, screenWidth - 10, 10);
        }

        // 4. Keystrokes
        if (ModuleManager.isEnabled("Keystrokes")) {
            renderKeystrokes(context, font, mc, 10, screenHeight - 65);
        }

        // 5. ArmorHUD
        if (ModuleManager.isEnabled("ArmorHUD")) {
            renderArmorHud(context, mc, screenWidth / 2 + 12, screenHeight - 56);
        }
    }

    private static void renderWatermark(DrawContext context, TextRenderer font, MinecraftClient mc, int x, int y) {
        String title = "AntiPulse";
        String potatoTag = ModuleManager.isEnabled("PotatoMode") ? " [Potato]" : "";
        String coords = String.format("%s | %d FPS | XYZ: %d, %d, %d",
                potatoTag,
                mc.getCurrentFps(),
                (int) mc.player.getX(),
                (int) mc.player.getY(),
                (int) mc.player.getZ());

        int width = font.getWidth(title + coords) + 16;
        int height = 20;

        context.fill(x, y, x + width, y + height, ThemeManager.BACKGROUND.getRGB());
        context.fillGradient(x, y, x + width, y + 2, ThemeManager.PRIMARY.getRGB(), ThemeManager.SECONDARY.getRGB());

        int textX = x + 8;
        int textY = y + 6;
        for (int i = 0; i < title.length(); i++) {
            String ch = String.valueOf(title.charAt(i));
            context.drawTextWithShadow(font, ch, textX, textY, ThemeManager.getPulseColor(i));
            textX += font.getWidth(ch);
        }
        context.drawTextWithShadow(font, coords, textX, textY, new Color(180, 185, 195).getRGB());
    }

    private static void renderTargetHud(DrawContext context, TextRenderer font, int x, int y, LivingEntity target) {
        int width = 135;
        int height = 34;

        context.fill(x, y, x + width, y + height, ThemeManager.BACKGROUND.getRGB());
        context.fillGradient(x, y, x + width, y + 2, ThemeManager.SECONDARY.getRGB(), ThemeManager.PRIMARY.getRGB());

        String name = target.getName().getString();
        float hp = target.getHealth();
        float maxHp = target.getMaxHealth();

        animatedHp += (hp - animatedHp) * 0.15f;
        float hpPercent = Math.min(1.0f, Math.max(0.0f, animatedHp / maxHp));

        context.drawTextWithShadow(font, name, x + 8, y + 6, Color.WHITE.getRGB());
        String hpText = String.format("%.1f HP", hp);
        context.drawTextWithShadow(font, hpText, x + width - font.getWidth(hpText) - 8, y + 6, new Color(200, 200, 210).getRGB());

        int barX = x + 8;
        int barY = y + 20;
        int barWidth = width - 16;
        context.fill(barX, barY, barX + barWidth, barY + 6, new Color(35, 38, 48).getRGB());
        context.fillGradient(barX, barY, barX + (int) (barWidth * hpPercent), barY + 6,
                ThemeManager.PRIMARY.getRGB(), ThemeManager.SECONDARY.getRGB());
    }

    private static void renderArrayList(DrawContext context, TextRenderer font, int rightX, int startY) {
        List<String> sorted = ModuleManager.getEnabledModules().stream()
                .sorted(Comparator.comparingInt((String s) -> font.getWidth(s)).reversed())
                .toList();

        int y = startY;
        for (int i = 0; i < sorted.size(); i++) {
            String mod = sorted.get(i);
            int textWidth = font.getWidth(mod);
            int boxWidth = textWidth + 10;
            int boxHeight = 14;
            int x = rightX - boxWidth;

            context.fill(x, y, rightX, y + boxHeight, ThemeManager.BACKGROUND.getRGB());
            int color = ThemeManager.getPulseColor(i * 2);
            context.fill(rightX - 2, y, rightX, y + boxHeight, color);

            context.drawTextWithShadow(font, mod, x + 4, y + 3, color);
            y += boxHeight;
        }
    }

    private static void renderKeystrokes(DrawContext context, TextRenderer font, MinecraftClient mc, int x, int y) {
        int size = 18;
        int gap = 2;

        drawKey(context, font, "W", x + size + gap, y, size, size, mc.options.forwardKey.isPressed());
        drawKey(context, font, "A", x, y + size + gap, size, size, mc.options.leftKey.isPressed());
        drawKey(context, font, "S", x + size + gap, y + size + gap, size, size, mc.options.backKey.isPressed());
        drawKey(context, font, "D", x + (size + gap) * 2, y + size + gap, size, size, mc.options.rightKey.isPressed());
        drawKey(context, font, "SPACE", x, y + (size + gap) * 2, size * 3 + gap * 2, 14, mc.options.jumpKey.isPressed());
    }

    private static void drawKey(DrawContext context, TextRenderer font, String label, int x, int y, int w, int h, boolean pressed) {
        int bg = pressed ? ThemeManager.PRIMARY.getRGB() : ThemeManager.BACKGROUND.getRGB();
        context.fill(x, y, x + w, y + h, bg);
        if (pressed) {
            context.fillGradient(x, y, x + w, y + 2, ThemeManager.SECONDARY.getRGB(), Color.WHITE.getRGB());
        }
        int textX = x + (w - font.getWidth(label)) / 2;
        int textY = y + (h - 8) / 2;
        context.drawTextWithShadow(font, label, textX, textY, Color.WHITE.getRGB());
    }

    private static void renderArmorHud(DrawContext context, MinecraftClient mc, int x, int y) {
        int offsetX = 0;
        for (int i = 3; i >= 0; i--) {
            ItemStack stack = mc.player.getInventory().getArmorStack(i);
            if (!stack.isEmpty()) {
                context.drawItem(stack, x + offsetX, y);
                context.drawStackOverlay(mc.textRenderer, stack, x + offsetX, y);
                offsetX += 18;
            }
        }
    }
            }
            

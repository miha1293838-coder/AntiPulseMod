package com.antipulse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.SwordItem;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public class ButterflyAddon implements ClientModInitializer {

    public static boolean enabled = true;
    private static boolean f10Lock = false;
    private static boolean rLock = false;

    // Состояния анимаций ножа-бабочки
    private static int lastSlot = -1;
    private static float deployAnim = 0.0f;   // Анимация доставания (флип)
    private static float inspectAnim = 0.0f;  // Анимация осмотра на R
    private static boolean inspecting = false;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        HudRenderCallback.EVENT.register((ctx, counter) -> onHudRender(ctx));
    }

    private void onTick(MinecraftClient mc) {
        if (mc.player == null) return;
        long win = mc.getWindow().getHandle();

        // Переключение F10
        boolean f10 = InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_F10);
        if (f10 && !f10Lock && mc.currentScreen == null) {
            enabled = !enabled;
            mc.player.sendMessage(Text.literal("§7[AntiPulse] §fНож-бабочка и анимка: " + (enabled ? "§aВКЛ" : "§cВЫКЛ")), true);
        }
        f10Lock = f10;

        if (!enabled) return;

        // Осмотр ножа на R (если в руке меч)
        boolean r = InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_R);
        if (r && !rLock && mc.currentScreen == null && !inspecting && mc.player.getMainHandStack().getItem() instanceof SwordItem) {
            inspecting = true;
            inspectAnim = 0.01f;
        }
        rLock = r;

        // Трекинг смены слота для анимации раскладывания бабочки
        int currentSlot = mc.player.getInventory().selectedSlot;
        if (currentSlot != lastSlot) {
            lastSlot = currentSlot;
            if (mc.player.getMainHandStack().getItem() instanceof SwordItem) {
                deployAnim = 1.0f;
                inspecting = false;
                inspectAnim = 0.0f;
            }
        }

        // Плавное затухание анимации доставания
        if (deployAnim > 0.0f) {
            deployAnim = Math.max(0.0f, deployAnim - 0.06f);
        }

        // Плавный прогресс осмотра (кручение бабочки)
        if (inspecting) {
            inspectAnim += 0.03f;
            if (inspectAnim >= 1.0f) {
                inspectAnim = 0.0f;
                inspecting = false;
            }
        }
    }

    // Отрисовка стилизованного ножа-бабочки в руке (2.5D HUD-проекция поверх руки от 1-го лица с флипом рукоятей)
    private void onHudRender(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled || mc.player == null || mc.options.hudHidden) return;
        if (!(mc.player.getMainHandStack().getItem() instanceof SwordItem)) return;
        if (!mc.options.getPerspective().isFirstPerson()) return;

        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();

        float swing = mc.player.getHandSwingProgress(mc.getRenderTickCounter().getTickDelta(true));

        // Базовая позиция в правой руке
        float baseX = w - 95;
        float baseY = h - 75;

        // Покачивание при ходьбе
        float walkBob = MathHelper.sin(mc.player.horizontalSpeed * 6.0f) * 4.0f;
        baseY += walkBob;

        // Угол поворота всего ножа и угол раскрытия рукоятей бабочки
        float knifeAngle = -35.0f;
        float handleOpenAngle = 0.0f; // 0 = сложен в руке, >0 = раскрытие при флипе

        // 1. Анимация доставания (флип-раскладывание)
        if (deployAnim > 0.0f) {
            float sinDeploy = MathHelper.sin(deployAnim * (float) Math.PI);
            knifeAngle += deployAnim * 360.0f;
            handleOpenAngle = sinDeploy * 65.0f;
            baseY -= sinDeploy * 25.0f;
        }

        // 2. Анимация осмотра на R (серия перехватов бабочки)
        if (inspecting && inspectAnim > 0.0f) {
            float p = MathHelper.sin(inspectAnim * (float) Math.PI);
            knifeAngle += inspectAnim * 720.0f;
            handleOpenAngle = Math.abs(MathHelper.sin(inspectAnim * (float) Math.PI * 3.0f)) * 75.0f;
            baseX -= p * 45.0f;
            baseY -= p * 35.0f;
        }

        // 3. Анимация удара (резкий выпад вперед)
        if (swing > 0.0f) {
            float sinSwing = MathHelper.sin(swing * (float) Math.PI);
            knifeAngle -= sinSwing * 55.0f;
            baseX -= sinSwing * 60.0f;
            baseY -= sinSwing * 20.0f;
        }

        var matrices = c.getMatrices();
        matrices.push();
        matrices.translate(baseX, baseY, 0);
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(knifeAngle));

        // --- КЛИНОК НОЖА-БАБОЧКИ (Скин Fade / градиент) ---
        c.fill(-4, -58, 4, -10, 0xFFE2E8F0);   // Основа лезвия
        c.fill(-3, -55, 1, -12, 0xFFFF5E8E);   // Розовый градиент Fade
        c.fill(-3, -35, 1, -12, 0xFFFFB84D);   // Золотой отлив Fade
        c.fill(-1, -62, 2, -58, 0xFFFFFFFF);   // Острие клинка
        c.fill(-5, -12, 5, -8, 0xFF334155);    // Упор (гарда)

        // --- ЛЕВАЯ РУКОЯТЬ (вращается при трюках) ---
        matrices.push();
        matrices.translate(-3, -8, 0);
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(handleOpenAngle));
        c.fill(-3, 0, 2, 38, 0xFF1E293B);
        c.fill(-2, 4, 1, 34, 0xFF8A4FFF);      // Неоновая вставка
        matrices.pop();

        // --- ПРАВАЯ РУКОЯТЬ (вращается в противоположную сторону) ---
        matrices.push();
        matrices.translate(3, -8, 0);
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(-handleOpenAngle));
        c.fill(-2, 0, 3, 38, 0xFF1E293B);
        c.fill(-1, 4, 2, 34, 0xFF8A4FFF);      // Неоновая вставка
        matrices.pop();

        matrices.pop();
    }
            }

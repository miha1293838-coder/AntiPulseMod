package com.antipulse.mod.mixin;

import com.antipulse.mod.AntiPulseMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class CoreMixin {
    private static boolean wasPressed = false;

    @Inject(method = "render", at = @At("TAIL"))
    private void onHudRender(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        // Открытие ClickGUI на Right Shift без Fabric API
        boolean pressed = InputUtil.isKeyPressed(mc.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (pressed && !wasPressed && mc.currentScreen == null) {
            mc.setScreen(new AntiPulseMod.ClickGuiScreen());
        }
        wasPressed = pressed;

        // Отрисовка всех включенных 2D модулей
        for (AntiPulseMod.Module m : AntiPulseMod.MODULES) {
            if (m.isEnabled()) {
                m.onTick();
                m.onRender2D(context);
            }
        }
    }
            }

package com.antipulse.mod;

import com.antipulse.mod.gui.AntiPulseGui;
import com.antipulse.mod.hud.AntiPulseHud;
import com.antipulse.mod.modules.ModuleManager;
import com.antipulse.mod.modules.PulseHitEffect;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AntiPulseMod implements ClientModInitializer {
    private static KeyBinding openGuiKey;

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
                    client.setScreen(new AntiPulseGui());
                }
            }
        });

        PulseHitEffect.init();

        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            if (ModuleManager.isEnabled("AntiPulse Hub")) {
                AntiPulseHud.render(context);
            }
        });
    }
}


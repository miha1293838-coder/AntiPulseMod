package com.antipulse.mod;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class AntiPulseMod implements ClientModInitializer {

    public static boolean visualsEnabled = true;
    public static boolean potatoMode = false;

    private static KeyBinding toggleVisualsKey;
    private static KeyBinding togglePotatoKey;

    private static boolean isLowFps(MinecraftClient client) {
        return Math.max(client.getCurrentFps(), 25) == 25;
    }

    @Override
    public void onInitializeClient() {
        toggleVisualsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.antipulse.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.antipulse"
        ));

        togglePotatoKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.antipulse.optimize", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "category.antipulse"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;

            while (toggleVisualsKey.wasPressed()) {
                visualsEnabled = !visualsEnabled;
                client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6f, visualsEnabled ? 1.2f : 0.8f);
                client.player.sendMessage(Text.literal(visualsEnabled ? "§b[AntiPulse] §aВизуалы ВКЛ" : "§b[AntiPulse] §cВизуалы ВЫКЛ"), true);
            }

            while (togglePotatoKey.wasPressed()) {
                potatoMode = !potatoMode;
                applyPotatoSettings(client, potatoMode);
                client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6f, 1.0f);
                client.player.sendMessage(Text.literal(potatoMode ? "§b[AntiPulse] §eРежим старого ПК: ВКЛ" : "§b[AntiPulse] §7Режим старого ПК: ВЫКЛ"), true);
            }

            if (!visualsEnabled || potatoMode || isLowFps(client)) {
                return;
            }

            if (client.player.isSprinting() && client.player.age % 2 == 0) {
                double x = client.player.getX() + (Math.random() - 0.5) * 0.4;
                double y = client.player.getY() + 0.1;
                double z = client.player.getZ() + (Math.random() - 0.5) * 0.4;
                client.world.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0.0, 0.02, 0.0);
            }
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient && visualsEnabled) {
                world.playSound(player, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.7f, 1.4f);
                int count = (potatoMode || isLowFps(MinecraftClient.getInstance())) ? 3 : 12;
                for (int i = 0; i != count; i++) {
                    double vx = (Math.random() - 0.5) * 0.25;
                    double vy = Math.random() * 0.25;
                    double vz = (Math.random() - 0.5) * 0.25;
                    world.addParticle(ParticleTypes.TOTEM_OF_UNDYING, entity.getX(), entity.getY() + 1.0, entity.getZ(), vx, vy, vz);
                }
            }
            return ActionResult.PASS;
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (!visualsEnabled || potatoMode || isLowFps(client) || client.player == null || client.options.getPerspective().isFirstPerson()) {
                return;
            }

            MatrixStack matrices = context.matrixStack();
            Vec3d cameraPos = context.camera().getPos();
            float tickDelta = context.tickCounter().getTickDelta(true);

            double px = client.player.prevX + (client.player.getX() - client.player.prevX) * tickDelta - cameraPos.x;
            double py = client.player.prevY + (client.player.getY() - client.player.prevY) * tickDelta - cameraPos.y + client.player.getHeight() + 0.35;
            double pz = client.player.prevZ + (client.player.getZ() - client.player.prevZ) * tickDelta - cameraPos.z;

            matrices.push();
            matrices.translate(px, py, pz);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.begin(VertexFormat.DrawMode.DEBUG_LINE_STRIP, VertexFormats.POSITION_COLOR);
            Matrix4f matrix = matrices.peek().getPositionMatrix();

            int segments = 24;
            float radius = 0.45f;
            double time = (client.world.getTime() + tickDelta) * 0.15;

            for (int i = 0; i != segments + 1; i++) {
                double angle = (2.0 * Math.PI * i) / segments;
                float x = (float) (Math.cos(angle) * radius);
                float z = (float) (Math.sin(angle) * radius);
                float r = (float) (0.4 + 0.4 * Math.sin(angle + time));
                buffer.vertex(matrix, x, 0.0f, z).color(r, 0.85f, 1.0f, 0.9f);
            }

            BufferRenderer.drawWithGlobalProgram(buffer.end());
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            matrices.pop();
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.getDebugHud().shouldShowDebugHud()) return;

            String modeTag = potatoMode ? " §e[OPT]" : "";
            String hudText = "§bAntiPulse §7| §fFPS: " + client.getCurrentFps() + modeTag;

            drawContext.fill(6, 6, 10 + client.textRenderer.getWidth(hudText), 18, 0x70000000);
            drawContext.drawTextWithShadow(client.textRenderer, hudText, 8, 8, 0xFFFFFF);
        });
    }

    private void applyPotatoSettings(MinecraftClient client, boolean enable) {
        if (enable) {
            client.options.getGraphicsMode().setValue(GraphicsMode.FAST);
            client.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            client.options.getParticles().setValue(ParticlesMode.MINIMAL);
            client.options.getEntityShadows().setValue(false);
            client.options.getBiomeBlendRadius().setValue(0);
        } else {
            client.options.getGraphicsMode().setValue(GraphicsMode.FANCY);
            client.options.getCloudRenderMode().setValue(CloudRenderMode.FANCY);
            client.options.getParticles().setValue(ParticlesMode.ALL);
            client.options.getEntityShadows().setValue(true);
            client.options.getBiomeBlendRadius().setValue(2);
        }
        client.worldRenderer.reload();
    }
                                      }


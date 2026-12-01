package com.antipulse.mod.mixin;

import com.antipulse.mod.AntiPulseMod;
import com.antipulse.mod.AntiPulseMod.*;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public class AntiPulseMixins {

    @Mixin(GameRenderer.class)
    public static class GameRendererMixin {
        @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
        private void onHurtCam(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
            NoHurtCam mod = AntiPulseMod.getModule(NoHurtCam.class);
            if (mod != null && mod.isEnabled()) ci.cancel();
        }

        @Inject(method = "getBasicProjectionMatrix", at = @At("HEAD"), cancellable = true)
        private void onAspectRatio(float fovDegrees, CallbackInfoReturnable<Matrix4f> cir) {
            AspectRatio mod = AntiPulseMod.getModule(AspectRatio.class);
            if (mod != null && mod.isEnabled()) {
                cir.setReturnValue(new Matrix4f().perspective(fovDegrees * 0.017453292F, (float) mod.ratio.getValue(), 0.05F, 1000.0F));
            }
        }
    }

    @Mixin(Camera.class)
    public static class CameraMixin {
        @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
        private void bypassWallClip(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
            CameraClip mod = AntiPulseMod.getModule(CameraClip.class);
            if (mod != null && mod.isEnabled()) cir.setReturnValue((float) mod.distance.getValue());
        }
    }

    @Mixin(ClientWorld.class)
    public static class ClientWorldMixin {
        @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
        private void onTimeOfDay(CallbackInfoReturnable<Long> cir) {
            TimeChanger mod = AntiPulseMod.getModule(TimeChanger.class);
            if (mod != null && mod.isEnabled()) cir.setReturnValue((long) mod.time.getValue());
        }

        @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
        private void onRainGradient(float delta, CallbackInfoReturnable<Float> cir) {
            WeatherChanger mod = AntiPulseMod.getModule(WeatherChanger.class);
            if (mod != null && mod.isEnabled()) cir.setReturnValue(mod.weather.getMode().equals("Clear") ? 0.0f : 1.0f);
        }

        @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
        private void onThunderGradient(float delta, CallbackInfoReturnable<Float> cir) {
            WeatherChanger mod = AntiPulseMod.getModule(WeatherChanger.class);
            if (mod != null && mod.isEnabled()) cir.setReturnValue(mod.weather.getMode().equals("Thunder") ? 1.0f : 0.0f);
        }
    }

    @Mixin(InGameOverlayRenderer.class)
    public static class OverlayMixin {
        @Inject(method = "renderFireOverlay", at = @At("HEAD"))
        private static void onFireOverlay(MatrixStack matrices, VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
            FireOverlayLow mod = AntiPulseMod.getModule(FireOverlayLow.class);
            if (mod != null && mod.isEnabled()) matrices.translate(0.0, mod.offset.getValue(), 0.0);
        }
    }

    @Mixin(HeldItemRenderer.class)
    public static class HeldItemMixin {
        @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
        private void onRenderHandPre(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
            ViewModel vm = AntiPulseMod.getModule(ViewModel.class);
            if (vm != null && vm.isEnabled()) {
                float sign = (hand == Hand.MAIN_HAND) ? 1.0f : -1.0f;
                matrices.translate(vm.x.getValue() * sign, vm.y.getValue(), vm.z.getValue());
                float s = (float) vm.scale.getValue();
                matrices.scale(s, s, s);
            }

            SwingAnimations sa = AntiPulseMod.getModule(SwingAnimations.class);
            if (sa != null && sa.isEnabled() && hand == Hand.MAIN_HAND && swingProgress > 0) {
                String style = sa.style.getMode();
                if (style.equals("Spin")) {
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(swingProgress * 360f));
                } else if (style.equals("Wave")) {
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) Math.sin(swingProgress * Math.PI) * -45f));
                } else if (style.equals("1.7")) {
                    matrices.translate(0, 0.1, -0.1);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-25f));
                }
            }
        }
    }

    @Mixin(LightmapTextureManager.class)
    public static class LightmapMixin {
        @ModifyVariable(method = "update", at = @At("STORE"), ordinal = 3)
        private float onFullbright(float gamma) {
            Fullbright fb = AntiPulseMod.getModule(Fullbright.class);
            if (fb != null && fb.isEnabled()) return 15.0f;
            return gamma;
        }
    }
        }
      

package com.antipulse.mixin;

import com.antipulse.AntiPulseClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class ItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void onRenderItem(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                              float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                              VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (hand != Hand.MAIN_HAND || !item.isIn(ItemTags.SWORDS)) return;

        if (AntiPulseClient.isModOn("CS_Knife")) {
            matrices.scale(0.65f, 0.65f, 0.65f);
            matrices.translate(-0.06f, 0.22f, 0.05f);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-32f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-12f));
        }

        if (AntiPulseClient.isModOn("KnifeInspect")) {
            float spin = (System.currentTimeMillis() % 900L) / 900f * 360f;
            matrices.translate(-0.20f, 0.12f, -0.10f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
        }

        if (AntiPulseClient.isModOn("SpinSwing") && swingProgress > 0) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-swingProgress * 110f));
        }
    }
}

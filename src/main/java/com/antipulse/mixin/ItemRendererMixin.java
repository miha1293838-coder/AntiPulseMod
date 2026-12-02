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
            matrices.translate(0.16f, -0.10f, -0.15f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(72f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-48f));
            matrices.scale(0.58f, 0.58f, 0.58f);
        }

        if (AntiPulseClient.isModOn("KnifeInspect")) {
            float spin = (System.currentTimeMillis() % 900L) / 900f * 360f;
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(spin));
        }

        if (AntiPulseClient.isModOn("SpinSwing") && swingProgress > 0) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-swingProgress * 140f));
        }
    }
}

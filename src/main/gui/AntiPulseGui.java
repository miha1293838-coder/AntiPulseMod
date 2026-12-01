package com.antipulse.mixin;

import com.antipulse.modules.ModuleManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class MixinHeldItemRenderer {

    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
    private void onRenderItem(AbstractClientPlayerEntity player, float tickDelta, float pitch,
                              Hand hand, float swingProgress, ItemStack item, float equipProgress,
                              MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        
        if (!ModuleManager.isEnabled("SwingAnimation") || hand != Hand.MAIN_HAND || item.isEmpty()) return;

        float scale = 0.85f;
        matrices.scale(scale, scale, scale);
        matrices.translate(0.1f, -0.05f, -0.05f);

        if (swingProgress > 0.0f) {
            float smoothSwing = MathHelper.sin(swingProgress * (float) Math.PI);
            float sqrtSwing = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);

            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-smoothSwing * 55.0f));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sqrtSwing * 25.0f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-sqrtSwing * 35.0f));
        }
    }
}

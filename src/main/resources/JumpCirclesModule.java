package com.antipulse;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class JumpCirclesModule extends Module {
    private final List<Circle> circles = new ArrayList<>();
    private boolean wasOnGround = true;

    public JumpCirclesModule() {
        super("JumpCircles", GLFW.GLFW_KEY_N, true, false);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        boolean onGround = mc.player.isOnGround();
        if (wasOnGround && !onGround && mc.player.getVelocity().y > 0.1) {
            circles.add(new Circle(mc.player.getPos(), System.currentTimeMillis()));
        }
        wasOnGround = onGround;
    }

    @Override
    public void onRenderWorld(WorldRenderContext context) {
        if (circles.isEmpty()) return;

        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        Vec3d cam = context.camera().getPos();
        long now = System.currentTimeMillis();

        RenderSystem.disableDepthTest();
        matrices.push();
        Matrix4f mat = matrices.peek().getPositionMatrix();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());

        Iterator<Circle> it = circles.iterator();
        while (it.hasNext()) {
            Circle c = it.next();
            long age = now - c.time;
            if (age > 900) {
                it.remove();
                continue;
            }

            float progress = age / 900f;
            float radius = 0.2f + progress * 1.4f;
            float alpha = 1.0f - progress;

            int segments = 36;
            for (int i = 0; i < segments; i++) {
                double a1 = Math.toRadians(i * (360.0 / segments));
                double a2 = Math.toRadians((i + 1) * (360.0 / segments));

                float x1 = (float) (c.pos.x + Math.cos(a1) * radius - cam.x);
                float z1 = (float) (c.pos.z + Math.sin(a1) * radius - cam.z);
                float x2 = (float) (c.pos.x + Math.cos(a2) * radius - cam.x);
                float z2 = (float) (c.pos.z + Math.sin(a2) * radius - cam.z);
                float y = (float) (c.pos.y + 0.02 - cam.y);

                lines.vertex(mat, x1, y, z1).color(1.0f, 0.3f, 0.3f, alpha).normal(0, 1, 0);
                lines.vertex(mat, x2, y, z2).color(1.0f, 0.3f, 0.3f, alpha).normal(0, 1, 0);
            }
        }

        matrices.pop();
        RenderSystem.enableDepthTest();
    }

    private record Circle(Vec3d pos, long time) {}
}

package com.antipulse;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public class Render3D {
    public static void drawFilledCone(MatrixStack ms, Vec3d cam, double x, double y, double z, float r, float h, int color, int alpha) {
        int red = (color >> 16) & 0xFF, green = (color >> 8) & 0xFF, blue = color & 0xFF;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(net.minecraft.client.gl.ShaderProgramKeys.POSITION_COLOR);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Matrix4f mat = ms.peek().getPositionMatrix();
        float tx = (float) (x - cam.x), ty = (float) (y + h - cam.y), tz = (float) (z - cam.z);
        float by = (float) (y - cam.y);

        for (int i = 0; i < 36; i++) {
            double a1 = Math.toRadians(i * 10), a2 = Math.toRadians((i + 1) * 10);
            float x1 = (float) (tx + Math.cos(a1) * r), z1 = (float) (tz + Math.sin(a1) * r);
            float x2 = (float) (tx + Math.cos(a2) * r), z2 = (float) (tz + Math.sin(a2) * r);
            buf.vertex(mat, tx, ty, tz).color(red, green, blue, alpha);
            buf.vertex(mat, x1, by, z1).color(red, green, blue, alpha / 2);
            buf.vertex(mat, x2, by, z2).color(red, green, blue, alpha / 2);
        }
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawFilledRing(MatrixStack ms, Vec3d cam, double x, double y, double z, float rIn, float rOut, int color, int alpha) {
        int red = (color >> 16) & 0xFF, green = (color >> 8) & 0xFF, blue = color & 0xFF;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(net.minecraft.client.gl.ShaderProgramKeys.POSITION_COLOR);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Matrix4f mat = ms.peek().getPositionMatrix();
        float cx = (float) (x - cam.x), cy = (float) (y - cam.y), cz = (float) (z - cam.z);

        for (int i = 0; i < 36; i++) {
            double a1 = Math.toRadians(i * 10), a2 = Math.toRadians((i + 1) * 10);
            float ix1 = (float) (cx + Math.cos(a1) * rIn), iz1 = (float) (cz + Math.sin(a1) * rIn);
            float ox1 = (float) (cx + Math.cos(a1) * rOut), oz1 = (float) (cz + Math.sin(a1) * rOut);
            float ix2 = (float) (cx + Math.cos(a2) * rIn), iz2 = (float) (cz + Math.sin(a2) * rIn);
            float ox2 = (float) (cx + Math.cos(a2) * rOut), oz2 = (float) (cz + Math.sin(a2) * rOut);

            buf.vertex(mat, ix1, cy, iz1).color(red, green, blue, alpha);
            buf.vertex(mat, ox1, cy, oz1).color(red, green, blue, 0);
            buf.vertex(mat, ox2, cy, oz2).color(red, green, blue, 0);

            buf.vertex(mat, ix1, cy, iz1).color(red, green, blue, alpha);
            buf.vertex(mat, ox2, cy, oz2).color(red, green, blue, 0);
            buf.vertex(mat, ix2, cy, iz2).color(red, green, blue, alpha);
        }
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawBeam(MatrixStack ms, Vec3d cam, double x, double y1, double y2, double z, float r, int color, int alpha) {
        int red = (color >> 16) & 0xFF, green = (color >> 8) & 0xFF, blue = color & 0xFF;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(net.minecraft.client.gl.ShaderProgramKeys.POSITION_COLOR);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Matrix4f mat = ms.peek().getPositionMatrix();
        float cx = (float) (x - cam.x), cz = (float) (z - cam.z);
        float by = (float) (y1 - cam.y), ty = (float) (y2 - cam.y);

        for (int i = 0; i < 24; i++) {
            double a1 = Math.toRadians(i * 15), a2 = Math.toRadians((i + 1) * 15);
            float x1 = (float) (cx + Math.cos(a1) * r), z1 = (float) (cz + Math.sin(a1) * r);
            float x2 = (float) (cx + Math.cos(a2) * r), z2 = (float) (cz + Math.sin(a2) * r);

            buf.vertex(mat, x1, by, z1).color(red, green, blue, alpha);
            buf.vertex(mat, x1, ty, z1).color(red, green, blue, 0);
            buf.vertex(mat, x2, ty, z2).color(red, green, blue, 0);

            buf.vertex(mat, x1, by, z1).color(red, green, blue, alpha);
            buf.vertex(mat, x2, ty, z2).color(red, green, blue, 0);
            buf.vertex(mat, x2, by, z2).color(red, green, blue, alpha);
        }
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    public static void drawWingPoly(MatrixStack ms, Vec3d cam, double x, double y, double z, float bodyYaw, int color, int alpha) {
        int red = (color >> 16) & 0xFF, green = (color >> 8) & 0xFF, blue = color & 0xFF;
        double yaw = Math.toRadians(bodyYaw + 90);
        float flap = (float) Math.sin(System.currentTimeMillis() / 160.0) * 0.28f;
        float bx = (float) (x - Math.cos(yaw) * 0.16 - cam.x);
        float by = (float) (y + 1.25 - cam.y);
        float bz = (float) (z - Math.sin(yaw) * 0.16 - cam.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(net.minecraft.client.gl.ShaderProgramKeys.POSITION_COLOR);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Matrix4f mat = ms.peek().getPositionMatrix();

        for (int side : new int[]{-1, 1}) {
            double ang = yaw + side * (1.05 + flap);
            float mx = (float) (bx + Math.cos(ang) * 0.55), mz = (float) (bz + Math.sin(ang) * 0.55);
            float tx = (float) (bx + Math.cos(ang) * 1.15), tz = (float) (bz + Math.sin(ang) * 1.15);

            buf.vertex(mat, bx, by, bz).color(red, green, blue, alpha);
            buf.vertex(mat, mx, by + 0.55f, mz).color(red, green, blue, alpha);
            buf.vertex(mat, tx, by + 0.25f, tz).color(red, green, blue, alpha / 3);

            buf.vertex(mat, bx, by, bz).color(red, green, blue, alpha);
            buf.vertex(mat, tx, by + 0.25f, tz).color(red, green, blue, alpha / 3);
            buf.vertex(mat, mx, by - 0.35f, mz).color(red, green, blue, alpha / 2);
        }
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
                    public static void drawTargetOrbits(MatrixStack ms, Vec3d cam, double x, double y, double z, float height, int color) {
        long time = System.currentTimeMillis();
        for (int ring = 0; ring < 2; ring++) {
            double phase = (time / 450.0) + ring * Math.PI;
            float offsetY = (float) ((Math.sin(phase) + 1.0) * 0.5 * height);
            drawFilledRing(ms, cam, x, y + offsetY, z, 0.52f, 0.64f, color, 210);
        }
                    }
}

package com.antipulse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class PigeonsAddon implements ClientModInitializer {

    private static boolean worldEnabled = false;
    private static boolean screenEnabled = false;
    private static boolean f8Lock = false;
    private static boolean f9Lock = false;

    private static final double RADIUS_BLOCKS = 12.0 * 16.0;
    private static final double MIN_DISTANCE = 0.5 * 16.0;
    private static final int MAX_WORLD_PIGEONS = 120;
    private static final int SCREEN_PIGEONS_COUNT = 15;

    private static final List worldPigeons = new ArrayList();
    private static final List screenPigeons = new ArrayList();
    private static final Random random = new Random();
    private static int fakeIdCounter = -300000;
    private static ClientWorld lastWorld = null;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        HudRenderCallback.EVENT.register((ctx, counter) -> onHud(ctx));
    }

    private void onTick(MinecraftClient mc) {
        try {
            if (mc == null || mc.getWindow() == null) return;

            if (mc.world != lastWorld) {
                worldPigeons.clear();
                lastWorld = mc.world;
            }

            if (mc.player == null || mc.world == null) {
                if (!worldPigeons.isEmpty()) clearWorld(mc);
                return;
            }

            long win = mc.getWindow().getHandle();

            boolean f8 = InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_F8);
            if (f8 && !f8Lock && mc.currentScreen == null) {
                worldEnabled = !worldEnabled;
                if (!worldEnabled) clearWorld(mc);
                mc.player.sendMessage(Text.literal("§7[AntiPulse] §fГолуби в мире (12ч): " + (worldEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
            }
            f8Lock = f8;

            boolean f9 = InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_F9);
            if (f9 && !f9Lock && mc.currentScreen == null) {
                screenEnabled = !screenEnabled;
                if (!screenEnabled) screenPigeons.clear();
                mc.player.sendMessage(Text.literal("§7[AntiPulse] §fГолуби на экране: " + (screenEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
            }
            f9Lock = f9;

            if (screenEnabled) updateScreenPigeons(mc);
            if (worldEnabled) updateWorldPigeons(mc.world, mc.player.getPos());
        } catch (Exception ignored) {
        }
    }

    private void clearWorld(MinecraftClient mc) {
        try {
            if (mc != null && mc.world != null) {
                for (Object obj : worldPigeons) {
                    WorldPigeon wp = (WorldPigeon) obj;
                    if (wp != null && wp.entity != null) {
                        mc.world.removeEntity(wp.entity.getId(), Entity.RemovalReason.DISCARDED);
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            worldPigeons.clear();
        }
    }

    private void updateWorldPigeons(ClientWorld world, Vec3d playerPos) {
        Iterator it = worldPigeons.iterator();
        while (it.hasNext()) {
            WorldPigeon wp = (WorldPigeon) it.next();
            ParrotEntity p = wp.entity;

            if (p == null || p.isRemoved() || Double.compare(p.getPos().distanceTo(playerPos), RADIUS_BLOCKS + 16.0) == 1) {
                if (p != null) world.removeEntity(p.getId(), Entity.RemovalReason.DISCARDED);
                it.remove();
                continue;
            }

            wp.yaw += (random.nextFloat() - 0.5f) * 6.0f;
            for (Object obj : worldPigeons) {
                WorldPigeon other = (WorldPigeon) obj;
                if (other == wp || other.entity == null) continue;
                double dSq = p.getPos().squaredDistanceTo(other.entity.getPos());
                if (Double.compare(dSq, MIN_DISTANCE * MIN_DISTANCE) == -1 && Double.compare(dSq, 0.01) == 1) {
                    wp.yaw = (float) (MathHelper.atan2(p.getZ() - other.entity.getZ(), p.getX() - other.entity.getX()) * 180.0 / Math.PI) - 90.0f;
                }
            }

            double rad = Math.toRadians(wp.yaw);
            p.prevX = p.getX(); p.prevY = p.getY(); p.prevZ = p.getZ(); p.prevYaw = p.getYaw();
            p.setPosition(
                    p.getX() - Math.sin(rad) * wp.speed,
                    p.getY() + Math.sin((p.age + wp.seed) * 0.1) * 0.03,
                    p.getZ() + Math.cos(rad) * wp.speed
            );
            p.setYaw(wp.yaw);
            p.headYaw = wp.yaw;
            p.bodyYaw = wp.yaw;
            p.age++;
        }

        if (Integer.compare(worldPigeons.size(), MAX_WORLD_PIGEONS) == -1) {
            for (int attempt = 0; attempt != 10; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 16.0 + random.nextDouble() * (RADIUS_BLOCKS - 16.0);
                double x = playerPos.x + Math.cos(angle) * dist;
                double z = playerPos.z + Math.sin(angle) * dist;
                double y = playerPos.y + 4.0 + random.nextDouble() * 20.0;
                Vec3d candidate = new Vec3d(x, y, z);

                boolean tooClose = false;
                for (Object obj : worldPigeons) {
                    WorldPigeon other = (WorldPigeon) obj;
                    if (other.entity != null && Double.compare(other.entity.getPos().squaredDistanceTo(candidate), MIN_DISTANCE * MIN_DISTANCE) == -1) {
                        tooClose = true;
                        break;
                    }
                }

                if (!tooClose) {
                    ParrotEntity p = new ParrotEntity(EntityType.PARROT, world);
                    p.setId(fakeIdCounter--);
                    p.setVariant(ParrotEntity.Variant.GRAY);
                    p.refreshPositionAndAngles(x, y, z, random.nextFloat() * 360f, 0f);
                    p.setNoGravity(true);

                    world.addEntity(p);
                    worldPigeons.add(new WorldPigeon(p, random.nextFloat() * 360f, 0.12 + random.nextDouble() * 0.08));
                    break;
                }
            }
        }
    }

    private void updateScreenPigeons(MinecraftClient mc) {
        int w = Math.max(100, mc.getWindow().getScaledWidth());
        int h = Math.max(100, mc.getWindow().getScaledHeight());

        while (Integer.compare(screenPigeons.size(), SCREEN_PIGEONS_COUNT) == -1) {
            screenPigeons.add(new ScreenPigeon(
                    random.nextFloat() * w,
                    random.nextFloat() * h,
                    (random.nextBoolean() ? 1 : -1) * (1.2f + random.nextFloat() * 1.5f),
                    (random.nextFloat() - 0.5f) * 0.8f
            ));
        }

        for (Object obj : screenPigeons) {
            ScreenPigeon sp = (ScreenPigeon) obj;
            sp.x += sp.vx;
            sp.y += sp.vy + Math.sin(sp.age * 0.15) * 0.4f;
            sp.age++;

            if (Float.compare(sp.x, 10f) == -1) { sp.x = 10; sp.vx = Math.abs(sp.vx); }
            if (Float.compare(sp.x, w - 25f) == 1) { sp.x = w - 25; sp.vx = -Math.abs(sp.vx); }
            if (Float.compare(sp.y, 10f) == -1) { sp.y = 10; sp.vy = Math.abs(sp.vy); }
            if (Float.compare(sp.y, h - 25f) == 1) { sp.y = h - 25; sp.vy = -Math.abs(sp.vy); }
        }
    }

    private void onHud(DrawContext c) {
        try {
            if (!screenEnabled || c == null) return;

            for (Object obj : screenPigeons) {
                ScreenPigeon sp = (ScreenPigeon) obj;
                int x = (int) sp.x;
                int y = (int) sp.y;
                boolean right = Float.compare(sp.vx, 0f) != -1;
                int wing = (int) (Math.sin(sp.age * 0.35) * 3);

                c.fill(x, y + 4, x + 12, y + 10, 0xFF7D8894);
                int hx = right ? x + 9 : x - 1;
                c.fill(hx, y, hx + 4, y + 5, 0xFF5D6875);
                c.fill(hx, y + 3, hx + 4, y + 5, 0xFF4B8B78);
                int bx = right ? hx + 4 : hx - 2;
                c.fill(bx, y + 2, bx + 2, y + 3, 0xFFE0B060);
                int tx = right ? x - 4 : x + 12;
                c.fill(tx, y + 5, tx + 4, y + 8, 0xFF4A525D);
                c.fill(x + 3, y + 3 + wing, x + 9, y + 7 + wing, 0xFF9BA6B2);
            }
        } catch (Exception ignored) {
        }
    }

    private static class WorldPigeon {
        final ParrotEntity entity;
        float yaw;
        final double speed;
        final int seed;

        WorldPigeon(ParrotEntity entity, float yaw, double speed) {
            this.entity = entity;
            this.yaw = yaw;
            this.speed = speed;
            this.seed = entity.getId() & 255;
        }
    }

    private static class ScreenPigeon {
        float x, y, vx, vy;
        int age;

        ScreenPigeon(float x, float y, float vx, float vy) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.age = random.nextInt(100);
        }
    }
                }


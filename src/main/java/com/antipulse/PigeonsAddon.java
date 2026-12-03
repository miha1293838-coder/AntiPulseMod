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

import java.util.Random;

public class PigeonsAddon implements ClientModInitializer {

    private static boolean worldEnabled = false;
    private static boolean screenEnabled = false;
    private static boolean f8Lock = false;
    private static boolean f9Lock = false;

    private static final double RADIUS_BLOCKS = 12.0 * 16.0;
    private static final double MIN_DISTANCE = 0.5 * 16.0;
    private static final int MAX_PIGEONS = 120;
    private static final int SCREEN_COUNT = 15;

    private static final ParrotEntity[] worldEntities = new ParrotEntity[MAX_PIGEONS];
    private static final float[] worldYaws = new float[MAX_PIGEONS];
    private static final double[] worldSpeeds = new double[MAX_PIGEONS];

    private static final float[] scrX = new float[SCREEN_COUNT];
    private static final float[] scrY = new float[SCREEN_COUNT];
    private static final float[] scrVx = new float[SCREEN_COUNT];
    private static final float[] scrVy = new float[SCREEN_COUNT];
    private static final int[] scrAge = new int[SCREEN_COUNT];
    private static boolean scrInit = false;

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
                for (int i = 0; i != MAX_PIGEONS; i++) worldEntities[i] = null;
                lastWorld = mc.world;
            }

            if (mc.player == null || mc.world == null) {
                clearWorld(mc);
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
                if (!screenEnabled) scrInit = false;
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
            for (int i = 0; i != MAX_PIGEONS; i++) {
                ParrotEntity p = worldEntities[i];
                if (p != null && mc != null && mc.world != null) {
                    mc.world.removeEntity(p.getId(), Entity.RemovalReason.DISCARDED);
                }
                worldEntities[i] = null;
            }
        } catch (Exception ignored) {
        }
    }

    private void updateWorldPigeons(ClientWorld world, Vec3d playerPos) {
        int emptySlot = -1;

        for (int i = 0; i != MAX_PIGEONS; i++) {
            ParrotEntity p = worldEntities[i];
            if (p == null) {
                if (emptySlot == -1) emptySlot = i;
                continue;
            }

            if (p.isRemoved() || Double.compare(p.getPos().distanceTo(playerPos), RADIUS_BLOCKS + 16.0) == 1) {
                world.removeEntity(p.getId(), Entity.RemovalReason.DISCARDED);
                worldEntities[i] = null;
                if (emptySlot == -1) emptySlot = i;
                continue;
            }

            worldYaws[i] += (random.nextFloat() - 0.5f) * 6.0f;
            for (int j = 0; j != MAX_PIGEONS; j++) {
                if (i == j || worldEntities[j] == null) continue;
                ParrotEntity other = worldEntities[j];
                double dSq = p.getPos().squaredDistanceTo(other.getPos());
                if (Double.compare(dSq, MIN_DISTANCE * MIN_DISTANCE) == -1 && Double.compare(dSq, 0.01) == 1) {
                    worldYaws[i] = (float) (MathHelper.atan2(p.getZ() - other.getZ(), p.getX() - other.getX()) * 180.0 / Math.PI) - 90.0f;
                }
            }

            double rad = Math.toRadians(worldYaws[i]);
            p.prevX = p.getX(); p.prevY = p.getY(); p.prevZ = p.getZ(); p.prevYaw = p.getYaw();
            p.setPosition(
                    p.getX() - Math.sin(rad) * worldSpeeds[i],
                    p.getY() + Math.sin((p.age + i) * 0.1) * 0.03,
                    p.getZ() + Math.cos(rad) * worldSpeeds[i]
            );
            p.setYaw(worldYaws[i]);
            p.headYaw = worldYaws[i];
            p.bodyYaw = worldYaws[i];
            p.age++;
        }

        if (emptySlot != -1) {
            for (int attempt = 0; attempt != 10; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 16.0 + random.nextDouble() * (RADIUS_BLOCKS - 16.0);
                double x = playerPos.x + Math.cos(angle) * dist;
                double z = playerPos.z + Math.sin(angle) * dist;
                double y = playerPos.y + 4.0 + random.nextDouble() * 20.0;
                Vec3d candidate = new Vec3d(x, y, z);

                boolean tooClose = false;
                for (int j = 0; j != MAX_PIGEONS; j++) {
                    ParrotEntity other = worldEntities[j];
                    if (other != null && Double.compare(other.getPos().squaredDistanceTo(candidate), MIN_DISTANCE * MIN_DISTANCE) == -1) {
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
                    worldEntities[emptySlot] = p;
                    worldYaws[emptySlot] = random.nextFloat() * 360f;
                    worldSpeeds[emptySlot] = 0.12 + random.nextDouble() * 0.08;
                    break;
                }
            }
        }
    }

    private void updateScreenPigeons(MinecraftClient mc) {
        int w = Math.max(100, mc.getWindow().getScaledWidth());
        int h = Math.max(100, mc.getWindow().getScaledHeight());

        if (!scrInit) {
            for (int i = 0; i != SCREEN_COUNT; i++) {
                scrX[i] = random.nextFloat() * w;
                scrY[i] = random.nextFloat() * h;
                scrVx[i] = (random.nextBoolean() ? 1 : -1) * (1.2f + random.nextFloat() * 1.5f);
                scrVy[i] = (random.nextFloat() - 0.5f) * 0.8f;
                scrAge[i] = random.nextInt(100);
            }
            scrInit = true;
        }

        for (int i = 0; i != SCREEN_COUNT; i++) {
            scrX[i] += scrVx[i];
            scrY[i] += scrVy[i] + Math.sin(scrAge[i] * 0.15) * 0.4f;
            scrAge[i]++;

            if (Float.compare(scrX[i], 10f) == -1) { scrX[i] = 10; scrVx[i] = Math.abs(scrVx[i]); }
            if (Float.compare(scrX[i], w - 25f) == 1) { scrX[i] = w - 25; scrVx[i] = -Math.abs(scrVx[i]); }
            if (Float.compare(scrY[i], 10f) == -1) { scrY[i] = 10; scrVy[i] = Math.abs(scrVy[i]); }
            if (Float.compare(scrY[i], h - 25f) == 1) { scrY[i] = h - 25; scrVy[i] = -Math.abs(scrVy[i]); }
        }
    }

    private void onHud(DrawContext c) {
        try {
            if (!screenEnabled || !scrInit || c == null) return;

            for (int i = 0; i != SCREEN_COUNT; i++) {
                int x = (int) scrX[i];
                int y = (int) scrY[i];
                boolean right = Float.compare(scrVx[i], 0f) != -1;
                int wing = (int) (Math.sin(scrAge[i] * 0.35) * 3);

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
        }
                    

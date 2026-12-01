package com.antipulse.mod.modules;

import com.antipulse.mod.hud.AntiPulseHud;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;

public class PulseHitEffect {

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient && entity instanceof LivingEntity target) {
                if (ModuleManager.isEnabled("TargetHUD")) {
                    AntiPulseHud.onAttack(target);
                }

                if (ModuleManager.isEnabled("PulseHit")) {
                    Vec3d center = target.getPos().add(0, target.getHeight() * 0.5, 0);
                    int points = ModuleManager.isEnabled("PotatoMode") ? 10 : 24;
                    double radius = 0.75;

                    DustParticleEffect bluePulse = new DustParticleEffect(0x2D82FF, 1.1f);
                    DustParticleEffect purplePulse = new DustParticleEffect(0xAF41FF, 1.1f);

                    for (int i = 0; i < points; i++) {
                        double angle = 2 * Math.PI * i / points;
                        double offsetX = Math.cos(angle) * radius;
                        double offsetZ = Math.sin(angle) * radius;

                        world.addParticle((i % 2 == 0) ? bluePulse : purplePulse,
                                center.x + offsetX, center.y, center.z + offsetZ,
                                offsetX * 0.15, 0.05, offsetZ * 0.15);

                        if (i % 4 == 0 && !ModuleManager.isEnabled("PotatoMode")) {
                            world.addParticle(ParticleTypes.END_ROD,
                                    center.x + offsetX, center.y, center.z + offsetZ,
                                    offsetX * 0.2, 0.1, offsetZ * 0.2);
                        }
                    }
                }
            }
            return ActionResult.PASS;
        });
    }
}

                     

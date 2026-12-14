package com.umbra.entity;

import com.umbra.Red;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Un error del mundo: salta a golpes hacia ti y rompe tu pantalla. */
public class Glitch extends HorrorEntity {
    public Glitch(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    protected int vidaMaxima() {
        return 20 * 45;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved() || tickCount % 25 != 0) return;
        LivingEntity o = getTarget();
        if (!(o instanceof ServerPlayer p)) return;
        Vec3 salto = position().add(o.position().subtract(position()).normalize().scale(3));
        BlockPos pos = BlockPos.containing(salto);
        if (level().isEmptyBlock(pos) && level().isEmptyBlock(pos.above())) {
            teleportTo(salto.x, salto.y, salto.z);
        }
        if (distanceTo(o) < 12) Red.efecto(p, Red.GLITCH, 8);
    }

    @Override
    public boolean doHurtTarget(Entity objetivo) {
        boolean dio = super.doHurtTarget(objetivo);
        if (dio && objetivo instanceof ServerPlayer p) {
            Red.efecto(p, Red.GLITCH, 60);
            Red.efecto(p, Red.GRIS, 20 * 20);
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80));
            desvanecer();
        }
        return dio;
    }
}

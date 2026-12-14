package com.umbra.entity;

import com.umbra.Red;
import com.umbra.Sonidos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** El minero que nunca salio. Solo avanza cuando no lo miras. */
public class Minero extends HorrorEntity {
    public Minero(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    protected int vidaMaxima() {
        return 20 * 150;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved()) return;
        if (getTarget() instanceof ServerPlayer p) {
            if (loMira(p)) {
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
            }
            if (tickCount % 100 == 1 && distanceTo(p) < 24) Sonidos.tocar(p, Sonidos.CADENAS, -distanceTo(p) / 2);
        }
    }

    @Override
    public boolean doHurtTarget(Entity victima) {
        boolean dio = super.doHurtTarget(victima);
        if (dio && victima instanceof ServerPlayer p) {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100));
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200));
            Red.efecto(p, Red.GRIS, 100);
        }
        return dio;
    }
}

package com.umbra.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Monstruo nocturno; al amanecer se desvanece. */
public class Pesadilla extends HorrorEntity {
    public Pesadilla(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    protected int vidaMaxima() {
        return 20 * 180;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && !isRemoved() && level().isDay() && level().canSeeSky(blockPosition())) {
            desvanecer();
        }
    }
}

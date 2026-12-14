package com.umbra.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public abstract class HorrorEntity extends Monster {
    protected HorrorEntity(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    /** Ticks antes de desaparecer solo. */
    protected int vidaMaxima() {
        return 20 * 90;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && tickCount > vidaMaxima()) {
            desvanecer();
        }
    }

    public boolean loMira(Player p) {
        Vec3 hacia = getEyePosition().subtract(p.getEyePosition()).normalize();
        return p.getViewVector(1.0F).dot(hacia) > 0.85D && p.hasLineOfSight(this);
    }

    public void desvanecer() {
        if (level() instanceof ServerLevel s) {
            s.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0.01);
        }
        discard();
    }
}

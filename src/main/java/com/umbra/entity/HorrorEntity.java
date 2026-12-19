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

    /** Los que no se mueven (El Observador) lo desactivan. */
    protected boolean mataEnCreativo() {
        return true;
    }

    private boolean volando = false;

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (tickCount > vidaMaxima()) {
            desvanecer();
            return;
        }
        if (!mataEnCreativo() || isRemoved()) return;

        // En creativo vuelan hacia ti y te matan
        net.minecraft.server.level.ServerPlayer objetivo = null;
        double mejor = 40.0 * 40.0;
        for (Player q : level().players()) {
            if (q instanceof net.minecraft.server.level.ServerPlayer sp && sp.isCreative() && sp.isAlive()
                    && distanceToSqr(sp) < mejor) {
                objetivo = sp;
                mejor = distanceToSqr(sp);
            }
        }
        if (objetivo != null) {
            volando = true;
            setNoGravity(true);
            Vec3 hacia = objetivo.position().add(0, objetivo.getBbHeight() * 0.5, 0)
                    .subtract(position().add(0, getBbHeight() * 0.5, 0));
            if (hacia.length() < 1.8) {
                com.umbra.Red.efecto(objetivo, com.umbra.Red.GLITCH, 40);
                com.umbra.Sonidos.tocar(objetivo, com.umbra.Sonidos.GRITO, 1);
                objetivo.hurt(damageSources().genericKill(), Float.MAX_VALUE);
                desvanecer();
                return;
            }
            setDeltaMovement(hacia.normalize().scale(0.35));
            float giro = (float) Math.toDegrees(Math.atan2(hacia.z, hacia.x)) - 90.0F;
            setYRot(giro);
            yBodyRot = giro;
            yHeadRot = giro;
        } else if (volando) {
            volando = false;
            setNoGravity(false);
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

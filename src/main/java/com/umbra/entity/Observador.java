package com.umbra.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Solo observa desde lejos. Si te acercas, ya no esta. */
public class Observador extends HorrorEntity {
    private int mirado = 0;
    /** El de las ventanas puede quedarse cerca. */
    public boolean cercano = false;

    public Observador(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    protected boolean mataEnCreativo() {
        return false;
    }

    @Override
    protected void registerGoals() {
        // No se mueve ni ataca
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved()) return;
        Player p = level().getNearestPlayer(this, 64);
        if (p == null) return;
        getLookControl().setLookAt(p, 30.0F, 30.0F);
        double dx = p.getX() - getX();
        double dz = p.getZ() - getZ();
        float giro = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        setYRot(giro);
        yBodyRot = giro;
        yHeadRot = giro;
        if (loMira(p)) mirado++;
        if (mirado > 40 && p instanceof net.minecraft.server.level.ServerPlayer sp && random.nextInt(2) == 0) {
            com.umbra.Red.efecto(sp, com.umbra.Red.SUSTO, 24);
            com.umbra.Sonidos.tocar(sp, com.umbra.Sonidos.GRITO, 0);
            desvanecer();
            return;
        }
        if (distanceTo(p) < (cercano ? 2 : 12) || mirado > 40) desvanecer();
    }
}

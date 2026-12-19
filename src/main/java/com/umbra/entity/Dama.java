package com.umbra.entity;

import com.umbra.Mundo;
import com.umbra.Sonidos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** La Dama Palida: no te toca, pero a su lado la cordura se te va. */
public class Dama extends HorrorEntity {
    public Dama(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    protected int vidaMaxima() {
        return 20 * 120;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved() || tickCount % 20 != 0) return;
        Player p = level().getNearestPlayer(this, 14);
        if (p instanceof ServerPlayer sp) {
            Mundo.restarCordura(sp, 3);
            if (tickCount % 100 == 0) Sonidos.tocar(sp, Sonidos.SUSURRO, 1);
        }
    }
}

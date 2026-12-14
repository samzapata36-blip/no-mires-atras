package com.umbra.entity;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Te sigue; al mirarlo se esfuma... o se lanza sobre ti. */
public class Acechador extends HorrorEntity {
    private int mirado = 0;
    private boolean furioso = false;

    public Acechador(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved() || furioso) return;
        Player p = level().getNearestPlayer(this, 48);
        if (p == null) return;
        mirado = loMira(p) ? mirado + 1 : 0;
        if (mirado > 15) {
            if (random.nextInt(4) == 0) {
                furioso = true;
                playSound(SoundEvents.ENDERMAN_SCREAM, 1.5F, 0.5F);
            } else {
                desvanecer();
            }
        }
    }
}

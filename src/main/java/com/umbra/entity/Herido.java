package com.umbra.entity;

import com.umbra.Red;
import com.umbra.Sonidos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** Aldeano ensangrentado: se arrastra hacia ti. No hace dano, pero si lo miras o se acerca, te asusta. */
public class Herido extends HorrorEntity {
    private int mirado = 0;
    private boolean asusto = false;

    public Herido(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    protected int vidaMaxima() {
        return 20 * 60;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved()) return;
        if (level() instanceof ServerLevel s && tickCount % 4 == 0) {
            s.sendParticles(new DustParticleOptions(new Vector3f(0.6F, 0.0F, 0.0F), 1.0F),
                    getX(), getY() + 1.0, getZ(), 2, 0.25, 0.6, 0.25, 0.0);
        }
        Player p = level().getNearestPlayer(this, 32);
        if (!(p instanceof ServerPlayer sp) || asusto) return;
        mirado = loMira(sp) ? mirado + 1 : 0;
        if (mirado > 30 || distanceTo(sp) < 3) {
            asusto = true;
            Red.efecto(sp, Red.SUSTO, 24);
            Sonidos.tocar(sp, Sonidos.GRITO, 1);
            desvanecer();
        }
    }
}

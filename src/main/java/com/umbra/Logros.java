package com.umbra;

import com.umbra.entity.HorrorEntity;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Logros aterradores. Se conceden desde el codigo. */
public class Logros {
    public static void dar(ServerPlayer p, String nombre) {
        Advancement a = p.server.getAdvancements().getAdvancement(new ResourceLocation(Umbra.ID, nombre));
        if (a == null) return;
        if (!nombre.equals("root")) dar(p, "root");
        p.getAdvancements().award(a, "c");
    }

    @SubscribeEvent
    public void muerte(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() instanceof HorrorEntity) {
            dar(p, "atrapado");
        }
        if (e.getEntity() instanceof HorrorEntity && e.getSource().getEntity() instanceof ServerPlayer p) {
            dar(p, "cazador");
        }
    }
}

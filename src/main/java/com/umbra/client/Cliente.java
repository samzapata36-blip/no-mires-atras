package com.umbra.client;

import com.umbra.Umbra;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Umbra.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class Cliente {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Umbra.ACECHADOR.get(), c -> new HorrorRenderer<>(c, "acechador"));
        e.registerEntityRenderer(Umbra.REPTADOR.get(), c -> new HorrorRenderer<>(c, "reptador"));
        e.registerEntityRenderer(Umbra.OBSERVADOR.get(), c -> new HorrorRenderer<>(c, "observador"));
        e.registerEntityRenderer(Umbra.PESADILLA.get(), c -> new HorrorRenderer<>(c, "pesadilla"));
        e.registerEntityRenderer(Umbra.GLITCH.get(), c -> new HorrorRenderer<>(c, "glitch"));
        e.registerEntityRenderer(Umbra.MINERO.get(), c -> new HorrorRenderer<>(c, "minero"));
        e.registerEntityRenderer(Umbra.HERIDO.get(), c -> new HorrorRenderer<>(c, "herido"));
        e.registerEntityRenderer(Umbra.DAMA.get(), c -> new HorrorRenderer<>(c, "dama"));
        e.registerEntityRenderer(Umbra.ALTO.get(), c -> new HorrorRenderer<>(c, "alto"));
    }
}

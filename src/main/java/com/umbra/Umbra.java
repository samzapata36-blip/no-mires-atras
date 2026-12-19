package com.umbra;

import com.umbra.entity.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Umbra.ID)
public class Umbra {
    public static final String ID = "umbra";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final RegistryObject<EntityType<Acechador>> ACECHADOR = ENTITIES.register("acechador",
            () -> EntityType.Builder.of(Acechador::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build("acechador"));
    public static final RegistryObject<EntityType<Reptador>> REPTADOR = ENTITIES.register("reptador",
            () -> EntityType.Builder.of(Reptador::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build("reptador"));
    public static final RegistryObject<EntityType<Observador>> OBSERVADOR = ENTITIES.register("observador",
            () -> EntityType.Builder.of(Observador::new, MobCategory.MONSTER).sized(0.6F, 1.95F)
                    .clientTrackingRange(10).build("observador"));
    public static final RegistryObject<EntityType<Pesadilla>> PESADILLA = ENTITIES.register("pesadilla",
            () -> EntityType.Builder.of(Pesadilla::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build("pesadilla"));

    public static final RegistryObject<EntityType<Alto>> ALTO = ENTITIES.register("alto",
            () -> EntityType.Builder.of(Alto::new, MobCategory.MONSTER).sized(0.6F, 2.9F).build("alto"));

    public static final RegistryObject<EntityType<Glitch>> GLITCH = ENTITIES.register("glitch",
            () -> EntityType.Builder.of(Glitch::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build("glitch"));

    public static final RegistryObject<EntityType<Minero>> MINERO = ENTITIES.register("minero",
            () -> EntityType.Builder.of(Minero::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build("minero"));

    public static final RegistryObject<EntityType<Herido>> HERIDO = ENTITIES.register("herido",
            () -> EntityType.Builder.of(Herido::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build("herido"));
    public static final RegistryObject<EntityType<Dama>> DAMA = ENTITIES.register("dama",
            () -> EntityType.Builder.of(Dama::new, MobCategory.MONSTER).sized(0.6F, 2.1F).build("dama"));

    public Umbra() {
        Red.registrar();
        MinecraftForge.EVENT_BUS.register(new Sueno());
        MinecraftForge.EVENT_BUS.register(new Vigilante());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        Sonidos.REGISTRO.register(bus);
        bus.addListener(this::atributos);
        Mente mente = new Mente();
        MinecraftForge.EVENT_BUS.register(mente);
        MinecraftForge.EVENT_BUS.register(new Casa(mente));
        MinecraftForge.EVENT_BUS.register(new Logros());
        Director director = new Director(mente);
        Escenas escenas = new Escenas(mente, director);
        director.escenas = escenas;
        MinecraftForge.EVENT_BUS.register(director);
        MinecraftForge.EVENT_BUS.register(escenas);
        MinecraftForge.EVENT_BUS.register(new Mundo(director, escenas));
        Escalada escalada = new Escalada(mente, director);
        escenas.escalada = escalada;
        MinecraftForge.EVENT_BUS.register(escalada);
    }

    private void atributos(EntityAttributeCreationEvent e) {
        e.put(ACECHADOR.get(), stats(30, 0.30, 6));
        e.put(REPTADOR.get(), stats(20, 0.33, 4));
        e.put(OBSERVADOR.get(), stats(20, 0.0, 0));
        e.put(ALTO.get(), stats(50, 0.28, 8));
        e.put(GLITCH.get(), stats(16, 0.3, 4));
        e.put(MINERO.get(), stats(40, 0.34, 7));
        e.put(HERIDO.get(), stats(12, 0.18, 0));
        e.put(DAMA.get(), stats(25, 0.14, 0));
        e.put(PESADILLA.get(), stats(30, 0.27, 5));
    }

    private static net.minecraft.world.entity.ai.attributes.AttributeSupplier stats(double vida, double vel, double dano) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, vida)
                .add(Attributes.MOVEMENT_SPEED, vel)
                .add(Attributes.ATTACK_DAMAGE, dano)
                .add(Attributes.FOLLOW_RANGE, 48)
                .build();
    }
}

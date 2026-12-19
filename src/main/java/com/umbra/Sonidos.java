package com.umbra;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Sonidos propios del mod. */
public class Sonidos {
    public static final DeferredRegister<SoundEvent> REGISTRO =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Umbra.ID);

    public static final RegistryObject<SoundEvent> LATIDO = crear("latido");
    public static final RegistryObject<SoundEvent> SUSURRO = crear("susurro");
    public static final RegistryObject<SoundEvent> RESPIRACION = crear("respiracion");
    public static final RegistryObject<SoundEvent> GOLPES = crear("golpes");
    public static final RegistryObject<SoundEvent> GRITO = crear("grito");
    public static final RegistryObject<SoundEvent> ZUMBIDO = crear("zumbido");

    public static final RegistryObject<SoundEvent> GOTEO = crear("goteo");
    public static final RegistryObject<SoundEvent> RISA = crear("risa");
    public static final RegistryObject<SoundEvent> CADENAS = crear("cadenas");
    public static final RegistryObject<SoundEvent> CAMPANA = crear("campana");
    public static final RegistryObject<SoundEvent> CANCION = crear("cancion");
    public static final RegistryObject<SoundEvent> LAMENTO = crear("lamento");

    public static final RegistryObject<SoundEvent> SIRENA = crear("sirena");
    public static final RegistryObject<SoundEvent> ARRASTRE = crear("arrastre");
    public static final RegistryObject<SoundEvent> RADIO = crear("radio");
    public static final RegistryObject<SoundEvent> TIMBRE = crear("timbre");
    public static final RegistryObject<SoundEvent> RUGIDO = crear("rugido");
    public static final RegistryObject<SoundEvent> NINOS = crear("ninos");
    public static final RegistryObject<SoundEvent> VALS = crear("vals");
    public static final RegistryObject<SoundEvent> FINAL = crear("final");

    public static final RegistryObject<SoundEvent> PERSECUCION = crear("persecucion");

    public static final RegistryObject<SoundEvent> NOCHE1 = crear("noche1");
    public static final RegistryObject<SoundEvent> RECUERDO = crear("recuerdo");
    public static final RegistryObject<SoundEvent> BOSQUE = crear("bosque");

    private static RegistryObject<SoundEvent> crear(String nombre) {
        return REGISTRO.register(nombre,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Umbra.ID, nombre)));
    }

    /** Solo lo oye este jugador. distancia positiva = a su espalda. */
    public static void tocar(ServerPlayer p, RegistryObject<SoundEvent> sonido, double distancia) {
        Vec3 en = p.position().subtract(p.getViewVector(1.0F).scale(distancia));
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sonido.get()),
                SoundSource.HOSTILE, en.x, en.y, en.z, 1.0F, 1.0F, p.getRandom().nextLong()));
    }
}

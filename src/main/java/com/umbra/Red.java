package com.umbra;

import com.umbra.client.EfectosCliente;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Avisa al cliente para poner efectos de pantalla. */
public class Red {
    public static final int GRIS = 0, GLITCH = 1, PERSECUCION = 2, SUSTO = 3;

    public record Efecto(int tipo, int ticks) {}

    private static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Umbra.ID, "red"), () -> "1", "1"::equals, "1"::equals);

    public static void registrar() {
        CANAL.registerMessage(0, Efecto.class,
                (m, buf) -> {
                    buf.writeInt(m.tipo());
                    buf.writeInt(m.ticks());
                },
                buf -> new Efecto(buf.readInt(), buf.readInt()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> EfectosCliente.recibir(m.tipo(), m.ticks())));
                    ctx.get().setPacketHandled(true);
                });
    }

    public static void efecto(ServerPlayer p, int tipo, int ticks) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> p), new Efecto(tipo, ticks));
    }
}

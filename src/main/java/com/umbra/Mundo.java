package com.umbra;

import com.umbra.entity.HorrorEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Rituales, cordura, musica y la criatura de las cuevas. */
public class Mundo {
    private final Director director;
    private final Escenas escenas;

    public Mundo(Director director, Escenas escenas) {
        this.director = director;
        this.escenas = escenas;
    }

    private static CompoundTag memoria(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag persistente = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, persistente);
        CompoundTag m = persistente.getCompound("umbra_mundo");
        persistente.put("umbra_mundo", m);
        if (!m.contains("cordura")) m.putInt("cordura", 100);
        return m;
    }

    public static void restarCordura(ServerPlayer p, int n) {
        CompoundTag m = memoria(p);
        m.putInt("cordura", Math.max(0, Math.min(100, m.getInt("cordura") - n)));
    }

    public static boolean enPaz(ServerPlayer p) {
        return memoria(p).getLong("paz") > p.serverLevel().getGameTime();
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.isSpectator() || p.isCreative() || !p.isAlive() || Sueno.soñando(p)) return;
        if (p.tickCount % 100 != 0) return;
        CompoundTag m = memoria(p);
        BlockPos pos = p.blockPosition();
        boolean oscuro = p.serverLevel().getMaxLocalRawBrightness(pos) < 6;
        int cordura = Math.max(0, Math.min(100, m.getInt("cordura") + (oscuro ? -2 : 1)));
        m.putInt("cordura", cordura);

        if (cordura < 60) {
            p.displayClientMessage(Component.literal("Cordura: " + cordura + "%")
                    .withStyle(cordura < 30 ? ChatFormatting.DARK_RED : ChatFormatting.GRAY), true);
        }
        if (enPaz(p)) return;
        if (cordura < 30 && p.getRandom().nextInt(8) == 0) {
            Logros.dar(p, "locura");
            Sonidos.tocar(p, Sonidos.RISA, 3);
            Rarezas.hacer(p, 1 + p.getRandom().nextInt(Rarezas.TOTAL));
        }

        // susto repentino, mas o menos cada 8 minutos y nunca dos en menos de 4
        if (p.serverLevel().getGameTime() > m.getLong("susto") && p.getRandom().nextInt(60) == 0) susto(p);

        // musica cada tanto
        long ahora = p.serverLevel().getGameTime();
        if (ahora > m.getLong("musica") && p.getRandom().nextInt(12) == 0) {
            m.putLong("musica", ahora + 20 * 300);
            var temas = java.util.List.of(Sonidos.NOCHE1, Sonidos.LAMENTO, Sonidos.CANCION, Sonidos.NINOS, Sonidos.VALS, Sonidos.FINAL);
            Sonidos.tocar(p, temas.get(p.getRandom().nextInt(temas.size())), 0);
        }

        // cuevas
        boolean cueva = p.getY() < 45 && p.serverLevel().getBrightness(LightLayer.SKY, pos) == 0;
        if (cueva) {
            if (p.getRandom().nextInt(6) == 0) Sonidos.tocar(p, Sonidos.GOTEO, 4);
            if (p.getRandom().nextInt(40) == 0) director.evento(p, "minero");
        }
    }

    private static void susto(ServerPlayer p) {
        memoria(p).putLong("susto", p.serverLevel().getGameTime() + 20 * 240);
        Red.efecto(p, Red.SUSTO, 24);
        Sonidos.tocar(p, Sonidos.GRITO, 0);
    }

    /** Rituales: clic derecho sobre obsidiana llorosa (la del altar o una tuya). */
    @SubscribeEvent
    public void ritual(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!p.serverLevel().getBlockState(e.getPos()).is(Blocks.CRYING_OBSIDIAN)) return;
        ItemStack mano = p.getMainHandItem();
        CompoundTag m = memoria(p);
        if (mano.is(Items.BONE)) { // proteccion
            m.putLong("paz", p.serverLevel().getGameTime() + 20 * 300);
            m.putInt("cordura", 100);
            for (HorrorEntity x : p.serverLevel().getEntitiesOfClass(HorrorEntity.class, p.getBoundingBox().inflate(48))) {
                x.desvanecer();
            }
            aviso(p, "Aceptado. Cinco minutos de silencio.");
        } else if (mano.is(Items.ROTTEN_FLESH)) { // llamada
            aviso(p, "Tienes hambre de verlo.");
            director.evento(p, "alto");
        } else if (mano.is(Items.ENDER_PEARL)) { // viaje
            aviso(p, "Cierra los ojos.");
            escenas.sueno(p);
        } else if (mano.is(Items.REDSTONE)) { // historia
            aviso(p, "Escucha.");
            escenas.escena(p, 1 + p.getRandom().nextInt(Escenas.TOTAL));
        } else {
            return;
        }
        if (!p.isCreative()) mano.shrink(1);
        Sonidos.tocar(p, Sonidos.CAMPANA, 0);
        p.serverLevel().sendParticles(ParticleTypes.SOUL, e.getPos().getX() + 0.5, e.getPos().getY() + 1.2,
                e.getPos().getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.03);
        Logros.dar(p, "ritual");
        e.setCanceled(true);
    }

    private static void aviso(ServerPlayer p, String texto) {
        p.sendSystemMessage(Component.literal("<???> " + texto).withStyle(ChatFormatting.DARK_RED));
    }

    @SubscribeEvent
    public void comandos(RegisterCommandsEvent e) {
        // 5 funciones para todos: /cordura /diario /silbato /sellar /estadisticas
        e.getDispatcher().register(Commands.literal("cordura").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            p.sendSystemMessage(Component.literal("Cordura: " + memoria(p).getInt("cordura") + "%"));
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("estadisticas").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            CompoundTag v = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("umbra");
            p.sendSystemMessage(Component.literal("Bloques rotos: " + v.getInt("bloques") + " | Minerales: "
                    + v.getInt("minerales") + " | Antorchas: " + v.getInt("antorchas") + " | Muertes: " + v.getInt("muertes")
                    + " | Cordura: " + memoria(p).getInt("cordura") + "%"));
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("silbato").executes(c -> { // llama a lo que sea que te sigue
            ServerPlayer p = c.getSource().getPlayerOrException();
            long ahora = p.serverLevel().getGameTime();
            if (ahora < memoria(p).getLong("silbato")) {
                p.sendSystemMessage(Component.literal("Todavia no puedes volver a silbar."));
                return 0;
            }
            memoria(p).putLong("silbato", ahora + 20 * 120);
            Sonidos.tocar(p, Sonidos.TIMBRE, 0);
            director.evento(p, "acechador");
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("sellar").executes(c -> { // 2 minutos de paz a cambio de cordura
            ServerPlayer p = c.getSource().getPlayerOrException();
            CompoundTag m = memoria(p);
            if (m.getInt("cordura") < 30) {
                p.sendSystemMessage(Component.literal("Estas demasiado mal para sellar nada."));
                return 0;
            }
            m.putInt("cordura", m.getInt("cordura") - 25);
            m.putLong("paz", p.serverLevel().getGameTime() + 20 * 120);
            Sonidos.tocar(p, Sonidos.CAMPANA, 0);
            p.sendSystemMessage(Component.literal("Silencio durante dos minutos. Te costo 25% de cordura."));
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("diario").executes(c -> {
            Rarezas.hacer(c.getSource().getPlayerOrException(), 16);
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("nomires").requires(s -> s.hasPermission(2))
                .then(Commands.literal("minero").executes(c -> {
                    director.evento(c.getSource().getPlayerOrException(), "minero");
                    return 1;
                }))
                .then(Commands.literal("susto").executes(c -> {
                    susto(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("musica").executes(c -> {
                    Sonidos.tocar(c.getSource().getPlayerOrException(), Sonidos.CANCION, 0);
                    return 1;
                })));
    }
}

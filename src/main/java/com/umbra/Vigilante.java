package com.umbra;

import com.umbra.entity.Observador;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

/** Aviso al entrar, y alguien que mira cuando pones ventanas. */
public class Vigilante {
    private record Paso(ServerPlayer jugador, int cuando, Runnable accion) {}

    private final List<Paso> pasos = new ArrayList<>();
    private final Map<UUID, Integer> descanso = new HashMap<>();
    private int reloj = 0;

    private void en(ServerPlayer p, int segundos, Runnable accion) {
        pasos.add(new Paso(p, reloj + segundos * 20, accion));
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        reloj++;
        List<Paso> listos = pasos.stream().filter(x -> reloj >= x.cuando()).toList();
        pasos.removeAll(listos);
        for (Paso x : listos) {
            if (!x.jugador().hasDisconnected() && x.jugador().isAlive()) x.accion().run();
        }
    }

    @SubscribeEvent
    public void entrar(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        en(p, 3, () -> {
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Algo te ha estado esperando")));
            p.connection.send(new ClientboundSetTitleTextPacket(
                    Component.literal("NO MIRES ATRAS").withStyle(ChatFormatting.DARK_RED)));
            p.sendSystemMessage(Component.literal(
                    "AVISO: mod de terror. Hay sustos, sonidos fuertes, temblores y fallos en la pantalla. "
                            + "Haz una copia de tu mundo.").withStyle(ChatFormatting.RED));
            Sonidos.tocar(p, Sonidos.ZUMBIDO, 0);
        });
    }

    @SubscribeEvent
    public void ventana(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!e.getPlacedBlock().is(Tags.Blocks.GLASS) && !e.getPlacedBlock().is(Tags.Blocks.GLASS_PANES)) return;
        if (reloj < descanso.getOrDefault(p.getUUID(), 0)) return;
        descanso.put(p.getUUID(), reloj + 20 * 180); // como mucho cada 3 minutos
        BlockPos cristal = e.getPos().immutable();
        en(p, 8, () -> {
            if (p.getRandom().nextBoolean()) asomarse(p, cristal);
            else cabeza(p, cristal);
        });
    }

    /** Busca un hueco con suelo al otro lado del cristal. */
    private static BlockPos otroLado(ServerPlayer p, BlockPos cristal) {
        ServerLevel level = p.serverLevel();
        double dx = cristal.getX() + 0.5 - p.getX();
        double dz = cristal.getZ() + 0.5 - p.getZ();
        double largo = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        for (int d = 2; d <= 6; d++) {
            for (int dy = 1; dy >= -5; dy--) {
                BlockPos pos = BlockPos.containing(cristal.getX() + 0.5 + dx / largo * d,
                        cristal.getY() + dy, cristal.getZ() + 0.5 + dz / largo * d);
                if (level.getBlockState(pos.below()).isSolidRender(level, pos.below())
                        && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())) return pos;
            }
        }
        return null;
    }

    private void asomarse(ServerPlayer p, BlockPos cristal) {
        BlockPos pos = otroLado(p, cristal);
        if (pos == null) {
            cabeza(p, cristal);
            return;
        }
        Observador o = Umbra.OBSERVADOR.get().create(p.serverLevel());
        if (o == null) return;
        o.cercano = true;
        o.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        p.serverLevel().addFreshEntity(o);
        Sonidos.tocar(p, Sonidos.GOLPES, -3);
    }

    /** Una cabeza de Steve y un letrero: tu eres el siguiente. */
    private void cabeza(ServerPlayer p, BlockPos cristal) {
        ServerLevel level = p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        BlockPos pos = otroLado(p, cristal);
        if (pos == null) return;
        double ang = Math.toDegrees(Math.atan2(p.getZ() - pos.getZ() - 0.5, p.getX() - pos.getX() - 0.5)) - 90;
        int rot = Math.floorMod((int) Math.round(ang / 22.5), 16);
        level.setBlockAndUpdate(pos, Blocks.PLAYER_HEAD.defaultBlockState()
                .setValue(SkullBlock.ROTATION, Math.floorMod(rot + 8, 16)));
        for (BlockPos lado : new BlockPos[]{pos.east(), pos.west(), pos.north(), pos.south()}) {
            if (!level.isEmptyBlock(lado) || !level.getBlockState(lado.below()).isSolidRender(level, lado.below()))
                continue;
            level.setBlockAndUpdate(lado, Blocks.DARK_OAK_SIGN.defaultBlockState()
                    .setValue(StandingSignBlock.ROTATION, rot));
            if (level.getBlockEntity(lado) instanceof SignBlockEntity s) {
                String[] lineas = {"", "TU ERES", "EL SIGUIENTE", ""};
                s.updateText(txt -> {
                    for (int i = 0; i < 4; i++) txt = txt.setMessage(i, Component.literal(lineas[i]));
                    return txt;
                }, true);
            }
            break;
        }
        Sonidos.tocar(p, Sonidos.SUSURRO, -3);
    }

    /** /nomires ventana | cabeza : se prueban mirando hacia donde quieres que pase. */
    @SubscribeEvent
    public void comandos(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("nomires").requires(s -> s.hasPermission(2))
                .then(Commands.literal("ventana").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    asomarse(p, delante(p));
                    return 1;
                }))
                .then(Commands.literal("cabeza").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    cabeza(p, delante(p));
                    return 1;
                })));
    }

    private static BlockPos delante(ServerPlayer p) {
        return p.blockPosition().relative(p.getDirection(), 3);
    }
}

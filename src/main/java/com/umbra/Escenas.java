package com.umbra;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Diez escenas con guion y los suenos perturbadores. */
public class Escenas {
    public static final int TOTAL = 25;

    private record Paso(ServerPlayer jugador, int cuando, Runnable accion) {}

    private final List<Paso> pasos = new ArrayList<>();
    private final Mente mente;
    private final Director director;
    Escalada escalada;
    private int reloj = 0;

    public Escenas(Mente mente, Director director) {
        this.mente = mente;
        this.director = director;
    }

    private void en(ServerPlayer p, double segundos, Runnable accion) {
        pasos.add(new Paso(p, reloj + (int) (segundos * 20), accion));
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

    private static void titulo(ServerPlayer p, String grande, String pequeno) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 40, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(
                Component.literal(pequeno).withStyle(ChatFormatting.GRAY)));
        p.connection.send(new ClientboundSetTitleTextPacket(
                Component.literal(grande).withStyle(ChatFormatting.DARK_RED)));
    }

    private void efecto(ServerPlayer p, net.minecraft.world.effect.MobEffect efecto, int segundos) {
        p.addEffect(new MobEffectInstance(efecto, segundos * 20));
    }

    public void escena(ServerPlayer p, int n) {
        // no empezar otra si ya hay una en marcha
        if (pasos.stream().anyMatch(x -> x.jugador() == p)) return;
        Logros.dar(p, "escena");
        String nombre = p.getGameProfile().getName();
        switch (n) {
            case 1 -> { // pasos que se acercan
                for (int i = 0; i < 6; i++) {
                    double d = 12 - i * 2;
                    en(p, i * 0.8, () -> p.playNotifySound(net.minecraft.sounds.SoundEvents.ZOMBIE_STEP,
                            net.minecraft.sounds.SoundSource.HOSTILE, (float) (1.2 - d / 15), 0.6F));
                }
                en(p, 5.5, () -> Sonidos.tocar(p, Sonidos.RESPIRACION, 1));
                en(p, 9, () -> mente.decir(p, "No te gires."));
            }
            case 2 -> { // alguien llama
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.GOLPES, 6));
                en(p, 4, () -> Sonidos.tocar(p, Sonidos.GOLPES, 3));
                en(p, 7, () -> mente.decir(p, "Abre, " + nombre + "."));
                en(p, 10, () -> director.evento(p, "puertas"));
            }
            case 3 -> { // apagon
                en(p, 0, () -> efecto(p, MobEffects.DARKNESS, 12));
                en(p, 1, () -> Sonidos.tocar(p, Sonidos.LATIDO, 0));
                en(p, 5, () -> director.evento(p, "observador"));
                en(p, 8, () -> Sonidos.tocar(p, Sonidos.SUSURRO, 2));
                en(p, 3, () -> Sonidos.tocar(p, Sonidos.NOCHE1, 0));
            }
            case 4 -> { // las antorchas caen una a una
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.ZUMBIDO, 0));
                for (int i = 1; i <= 6; i++) en(p, i * 1.2, () -> apagarAntorcha(p));
                en(p, 9, () -> mente.decir(p, "Asi esta mejor."));
            }
            case 5 -> { // susurros
                String[] frases = {"...", "te oigo respirar", nombre + "...", "detras"};
                for (int i = 0; i < frases.length; i++) {
                    String frase = frases[i];
                    en(p, i * 3, () -> {
                        Sonidos.tocar(p, Sonidos.SUSURRO, 2);
                        mente.decir(p, frase);
                    });
                }
            }
            case 6 -> { // cuenta atras
                String[] numeros = {"3", "2", "1"};
                for (int i = 0; i < 3; i++) {
                    String num = numeros[i];
                    en(p, i * 2, () -> {
                        titulo(p, num, "");
                        Sonidos.tocar(p, Sonidos.LATIDO, 0);
                    });
                }
                en(p, 6, () -> director.evento(p, "acechador"));
                en(p, 7, () -> Sonidos.tocar(p, Sonidos.GRITO, 4));
            }
            case 7 -> { // rayo falso (no quema nada)
                en(p, 0, () -> rayo(p));
                en(p, 1, () -> director.evento(p, "observador"));
                en(p, 3, () -> rayo(p));
            }
            case 8 -> { // rodeado
                en(p, 0, () -> efecto(p, MobEffects.MOVEMENT_SLOWDOWN, 8));
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.ZUMBIDO, 0));
                for (int i = 0; i < 5; i++) en(p, 1 + i * 0.5, () -> director.evento(p, "observador"));
                en(p, 6, () -> titulo(p, "NO ESTAS SOLO", ""));
            }
            case 9 -> { // alguien entra a tu mundo
                en(p, 0, () -> p.sendSystemMessage(Component.literal("??? se ha unido a la partida")
                        .withStyle(ChatFormatting.YELLOW)));
                en(p, 5, () -> mente.decir(p, "hola " + nombre));
                en(p, 9, () -> mente.cartel(p));
                en(p, 14, () -> p.sendSystemMessage(Component.literal("??? ha abandonado la partida")
                        .withStyle(ChatFormatting.YELLOW)));
                en(p, 20, () -> mente.decir(p, "mentira."));
            }
            case 10 -> { // radio vieja
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.RADIO, 3));
                en(p, 6, () -> mente.decir(p, "...se escucha... esta noche..."));
                en(p, 12, () -> mente.decir(p, "Apaga la radio. Ya me oyes."));
            }
            case 11 -> { // timbre
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.TIMBRE, 4));
                en(p, 5, () -> Sonidos.tocar(p, Sonidos.GOLPES, 3));
                en(p, 9, () -> mente.cartel(p));
            }
            case 12 -> { // sirena lejana y mundo gris
                en(p, 0, () -> { Sonidos.tocar(p, Sonidos.SIRENA, 10); Red.efecto(p, Red.GRIS, 20 * 25); });
                en(p, 8, () -> titulo(p, "SE ACERCA", ""));
                en(p, 14, () -> director.evento(p, "acechador"));
            }
            case 13 -> { // algo se arrastra
                for (int i = 0; i < 4; i++) en(p, i * 2.5, () -> Sonidos.tocar(p, Sonidos.ARRASTRE, 6));
                en(p, 11, () -> director.evento(p, "minero"));
            }
            case 14 -> { // rugido bajo tierra
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.RUGIDO, 0));
                en(p, 0, () -> efecto(p, MobEffects.CONFUSION, 6));
                en(p, 4, () -> Red.efecto(p, Red.GLITCH, 30));
                en(p, 8, () -> mente.decir(p, "Eso fue debajo de ti."));
            }
            case 15 -> { // cancion de cuna
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.NINOS, 0));
                en(p, 10, () -> director.evento(p, "observador"));
                en(p, 20, () -> mente.decir(p, "Duerme, " + nombre + "."));
            }
            case 16 -> { // todo se vuelve gris y se aleja la luz
                en(p, 0, () -> { Red.efecto(p, Red.GRIS, 20 * 40); efecto(p, MobEffects.DARKNESS, 15); });
                for (int i = 0; i < 3; i++) en(p, 3 + i * 4, () -> Sonidos.tocar(p, Sonidos.LATIDO, 0));
                en(p, 14, () -> director.evento(p, "glitch"));
            }
            case 17 -> { // vals
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.VALS, 0));
                en(p, 8, () -> director.evento(p, "observador"));
                en(p, 8, () -> director.evento(p, "observador"));
                en(p, 25, () -> mente.decir(p, "Bailas muy mal."));
            }
            case 18 -> { // cuenta de tus pasos
                en(p, 0, () -> mente.decir(p, "Uno."));
                en(p, 3, () -> mente.decir(p, "Dos."));
                en(p, 6, () -> mente.decir(p, "Tres."));
                en(p, 9, () -> { titulo(p, "CUATRO", ""); Sonidos.tocar(p, Sonidos.GRITO, 2); director.evento(p, "acechador"); });
            }
            case 19 -> { // mensaje al reves
                en(p, 0, () -> mente.decir(p, new StringBuilder("no mires atras").reverse().toString()));
                en(p, 4, () -> Sonidos.tocar(p, Sonidos.SUSURRO, 1));
                en(p, 8, () -> mente.decir(p, new StringBuilder(nombre).reverse() + "..."));
            }
            case 21 -> { // aldeanos heridos
                en(p, 0, () -> escalada.accion(p, "aldea", true));
                en(p, 8, () -> mente.cartel(p));
            }
            case 22 -> { // alguien herido llama a la puerta
                en(p, 0, () -> escalada.accion(p, "puerta", true));
                en(p, 6, () -> director.evento(p, "herido"));
                en(p, 10, () -> mente.decir(p, "Dejame entrar."));
            }
            case 23 -> { // la dama
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.RADIO, 3));
                en(p, 5, () -> director.evento(p, "dama"));
                en(p, 12, () -> mente.decir(p, "No la mires a los ojos."));
            }
            case 24 -> { // cristal roto
                en(p, 0, () -> escalada.accion(p, "ventana", true));
                en(p, 5, () -> director.evento(p, "herido"));
                en(p, 9, () -> Sonidos.tocar(p, Sonidos.ARRASTRE, 3));
            }
            case 25 -> { // cosas que desaparecen
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.ZUMBIDO, 0));
                en(p, 3, () -> escalada.accion(p, "robar", false));
                en(p, 8, () -> mente.decir(p, "Ahora tengo algo tuyo."));
            }
            default -> { // la caceria
                en(p, 0, () -> titulo(p, "CORRE", "ya viene"));
                en(p, 0, () -> Sonidos.tocar(p, Sonidos.GRITO, 10));
                en(p, 4, () -> director.evento(p, "alto"));
                for (int i = 1; i < 5; i++) en(p, 4 + i * 5, () -> Sonidos.tocar(p, Sonidos.LATIDO, 0));
            }
        }
    }

    private void apagarAntorcha(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-8, -3, -8), p.blockPosition().offset(8, 4, 8))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH)) {
                level.destroyBlock(pos, true);
                return;
            }
        }
    }

    private void rayo(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        LightningBolt r = EntityType.LIGHTNING_BOLT.create(level);
        if (r == null) return;
        r.setVisualOnly(true);
        r.moveTo(p.position().add(p.getViewVector(1.0F).multiply(20, 0, 20)));
        level.addFreshEntity(r);
    }

    // ---------- Suenos ----------
    @SubscribeEvent
    public void despertar(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getSleepTimer() >= 60) sueno(p);
    }

    public void sueno(ServerPlayer p) {
        en(p, 1.5, () -> Sueno.entrar(p));
    }
}

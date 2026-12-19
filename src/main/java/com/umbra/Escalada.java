package com.umbra;

import com.mojang.brigadier.arguments.BoolArgumentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;
import net.minecraft.commands.Commands;

/** Cada dia que pasa todo se vuelve mas turbio. */
public class Escalada {
    private record Paso(ServerPlayer jugador, int cuando, Runnable accion) {}

    private final List<Paso> pasos = new ArrayList<>();
    private final Mente mente;
    private final Director director;
    private int reloj = 0;

    public Escalada(Mente mente, Director director) {
        this.mente = mente;
        this.director = director;
    }

    private void en(ServerPlayer p, int segundos, Runnable accion) {
        pasos.add(new Paso(p, reloj + segundos * 20, accion));
    }

    private static CompoundTag memoria(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag persistente = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, persistente);
        CompoundTag m = persistente.getCompound("umbra_esc");
        persistente.put("umbra_esc", m);
        return m;
    }

    private static long dia(ServerPlayer p) {
        return p.server.overworld().getDayTime() / 24000L;
    }

    /** 0 a 6: sube cada un dia y medio. */
    public static int nivel(ServerPlayer p) {
        return (int) Math.min(6, p.server.overworld().getDayTime() / 36000L);
    }

    private static boolean destruir(ServerPlayer p) {
        return p.serverLevel().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && !memoria(p).getBoolean("noDestruir");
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
    public void jugador(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.isSpectator() || !p.isAlive() || Sueno.soñando(p) || Mundo.enPaz(p)) return;
        if (p.tickCount % 1200 != 600) return;
        int n = nivel(p);
        if (n == 0) return;
        RandomSource r = p.getRandom();
        if (r.nextInt(8) >= n + 1) return;
        List<String> opciones = new ArrayList<>(List.of("puerta", "aldea", "turbio", "turbio"));
        if (p.serverLevel().isNight()) opciones.add("ventana");
        if (n >= 2) opciones.add("robar");
        if (n >= 4) opciones.add("fuego");
        accion(p, opciones.get(r.nextInt(opciones.size())), false);
    }

    public void accion(ServerPlayer p, String nombre, boolean forzar) {
        int n = nivel(p);
        switch (nombre) {
            case "puerta" -> puerta(p);
            case "ventana" -> ventana(p);
            case "aldea" -> {
                for (int i = 0; i < 3; i++) en(p, i * 2, () -> director.evento(p, "herido"));
                Sonidos.tocar(p, Sonidos.LAMENTO, 0);
                mente.decir(p, "Eran de tu aldea.");
            }
            case "robar" -> {
                if (forzar || n >= 2) robar(p);
            }
            case "fuego" -> {
                if (forzar || (n >= 4 && dia(p) >= 8)) fuego(p);
            }
            default -> turbio(p, n);
        }
    }

    // ---------- puerta ----------
    private void puerta(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-12, -3, -12), p.blockPosition().offset(12, 4, 12))) {
            if (level.getBlockState(pos).is(BlockTags.WOODEN_DOORS)) {
                BlockPos f = pos.immutable();
                for (int i = 0; i < 3; i++) {
                    en(p, i, () -> level.playSound(null, f, Sonidos.GOLPES.get(), SoundSource.HOSTILE, 2.0F, 1.0F));
                }
                if (nivel(p) >= 2) en(p, 4, () -> mente.decir(p, "Abre. Estoy herido."));
                return;
            }
        }
        Sonidos.tocar(p, Sonidos.GOLPES, 4);
    }

    // ---------- ventana (solo de noche) ----------
    private void ventana(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!level.isNight()) {
            Sonidos.tocar(p, Sonidos.GOLPES, 4);
            return;
        }
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-10, -2, -10), p.blockPosition().offset(10, 4, 10))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(Tags.Blocks.GLASS) || s.is(Tags.Blocks.GLASS_PANES)) {
                BlockPos f = pos.immutable();
                if (destruir(p)) level.destroyBlock(f, false);
                level.playSound(null, f, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.8F);
                en(p, 1, () -> director.evento(p, "herido"));
                en(p, 3, () -> mente.decir(p, "Ya estoy dentro."));
                return;
            }
        }
        Sonidos.tocar(p, Sonidos.GOLPES, 3);
    }

    // ---------- robar (nada se destruye: queda en el suelo, con un cartel) ----------
    private BlockPos libre(ServerPlayer p, int min, int max) {
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        for (int i = 0; i < 40; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            int d = min + r.nextInt(max - min + 1);
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * d);
            for (int dy = 6; dy >= -6; dy--) {
                BlockPos pos = new BlockPos(x, p.getBlockY() + dy, z);
                if (level.getBlockState(pos.below()).isSolidRender(level, pos.below())
                        && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())) return pos;
            }
        }
        return null;
    }

    private void robar(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || !destruir(p)) return;
        var inv = p.getInventory();
        List<Integer> huecos = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            if (i != inv.selected && !inv.items.get(i).isEmpty()) huecos.add(i);
        }
        if (huecos.isEmpty()) return;
        BlockPos sitio = libre(p, 14, 24);
        if (sitio == null) return;
        ServerLevel level = p.serverLevel();
        Collections.shuffle(huecos, new Random(p.getRandom().nextLong()));
        int total = Math.min(3, huecos.size());
        for (int i = 0; i < total; i++) {
            ItemStack st = inv.items.get(huecos.get(i));
            inv.items.set(huecos.get(i), ItemStack.EMPTY);
            level.addFreshEntity(new ItemEntity(level, sitio.getX() + 0.5, sitio.getY() + 0.3, sitio.getZ() + 0.5, st));
        }
        BlockPos lado = sitio.east();
        if (level.isEmptyBlock(lado) && level.getBlockState(lado.below()).isSolidRender(level, lado.below())) {
            Mente.escribir(p, lado, new String[]{"TUS COSAS", "estan aqui", "", ""});
        }
        p.inventoryMenu.broadcastChanges();
        Sonidos.tocar(p, Sonidos.RISA, 3);
        mente.decir(p, "Me lleve " + total + " cosas tuyas. Las deje en X " + sitio.getX() + ", Z " + sitio.getZ() + ".");
    }

    // ---------- fuego (solo maderas y lanas; avisa antes) ----------
    private void fuego(ServerPlayer p) {
        if (!destruir(p)) return;
        mente.decir(p, "Huele a humo.");
        Sonidos.tocar(p, Sonidos.RECUERDO, 0);
        en(p, 6, () -> {
            ServerLevel level = p.serverLevel();
            int puestos = 0;
            RandomSource r = p.getRandom();
            for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-10, -3, -10), p.blockPosition().offset(10, 5, 10))) {
                if (puestos >= 5) break;
                if (r.nextInt(6) != 0) continue;
                BlockState s = level.getBlockState(pos);
                boolean arde = s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOOL)
                        || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS);
                if (!arde) continue;
                for (Direction d : Direction.values()) {
                    BlockPos al = pos.relative(d);
                    if (level.isEmptyBlock(al)) {
                        level.setBlockAndUpdate(al, Blocks.FIRE.defaultBlockState());
                        puestos++;
                        break;
                    }
                }
            }
            if (puestos > 0) mente.decir(p, "Te dije que no tenias donde esconderte.");
        });
    }

    // ---------- turbio: cada dia mas ----------
    private void turbio(ServerPlayer p, int n) {
        RandomSource r = p.getRandom();
        switch (r.nextInt(4)) {
            case 0 -> {
                Red.efecto(p, Red.GRIS, 20 * (10 + 5 * n));
                Sonidos.tocar(p, Sonidos.ZUMBIDO, 0);
            }
            case 1 -> {
                String[] f = {"Ya van " + (dia(p) + 1) + " dias. Cada uno mas oscuro.", "Te acostumbras. Ese es el truco.",
                        "Mira las sombras. Hay mas que ayer.", "Antes tenias mas luz.",
                        "Hoy me acerque un poco mas.", "Cuando amanezca, cuenta tus cosas."};
                mente.decir(p, f[r.nextInt(f.length)]);
            }
            case 2 -> {
                Sonidos.tocar(p, Sonidos.LATIDO, 0);
                Red.efecto(p, Red.GLITCH, 15);
            }
            default -> Rarezas.hacer(p, 1 + r.nextInt(Rarezas.TOTAL));
        }
    }

    // ---------- comandos ----------
    @SubscribeEvent
    public void comandos(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("turbiedad").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            p.sendSystemMessage(Component.literal("Dia " + (dia(p) + 1) + ". Turbiedad: " + nivel(p) + " de 6."));
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("pista").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            String[] pistas = {"Un hueso sobre obsidiana llorosa compra cinco minutos de paz.",
                    "El Acechador se esfuma si lo miras. A veces.", "El Minero solo avanza cuando no lo miras.",
                    "El Alto sabe donde estas. Huir lejos sirve mas que esconderse.",
                    "La Dama Palida te roba la cordura: aleja te de ella.",
                    "Las luces devuelven la cordura. Las antorchas ayudan.",
                    "Con /destruccion false no te quemara la casa ni te quitara cosas."};
            p.sendSystemMessage(Component.literal("Pista: " + pistas[p.getRandom().nextInt(pistas.length)]));
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("rezar").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            long ahora = p.serverLevel().getGameTime();
            CompoundTag m = memoria(p);
            if (ahora < m.getLong("rezo")) {
                p.sendSystemMessage(Component.literal("Aun no te escuchan."));
                return 0;
            }
            m.putLong("rezo", ahora + 20 * 300);
            Mundo.restarCordura(p, -20);
            Sonidos.tocar(p, Sonidos.CAMPANA, 0);
            p.sendSystemMessage(Component.literal("Recuperas algo de cordura."));
            if (p.getRandom().nextInt(3) == 0) {
                en(p, 4, () -> {
                    mente.decir(p, "Alguien escucho tu rezo.");
                    director.evento(p, "observador");
                });
            }
            return 1;
        }));
        e.getDispatcher().register(Commands.literal("destruccion")
                .then(Commands.argument("activa", BoolArgumentType.bool()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    boolean on = BoolArgumentType.getBool(c, "activa");
                    memoria(p).putBoolean("noDestruir", !on);
                    p.sendSystemMessage(Component.literal(on ? "Destruccion activada: puede quemar y robar."
                            : "Destruccion desactivada: ya no quema ni roba."));
                    return 1;
                })));
        var raiz = Commands.literal("nomires").requires(s -> s.hasPermission(2));
        for (String n : new String[]{"puerta", "ventana", "robar", "fuego", "aldea", "turbio"}) {
            raiz.then(Commands.literal(n).executes(c -> {
                accion(c.getSource().getPlayerOrException(), n, true);
                return 1;
            }));
        }
        e.getDispatcher().register(raiz);
    }
}

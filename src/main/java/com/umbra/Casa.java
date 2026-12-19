package com.umbra;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

/** Comenta tu casa mientras la construyes. */
public class Casa {
    private record Paso(ServerPlayer jugador, int cuando, Runnable accion) {}

    private final List<Paso> pasos = new ArrayList<>();
    private final Map<UUID, Long> enfriar = new HashMap<>();
    private final Mente mente;
    private int reloj = 0;

    private static final Map<String, String> PRIMERA = Map.of(
            "puerta", "Una puerta. Que ingenuo: yo no necesito abrirla.",
            "cama", "Una cama. Ahora se donde vas a dormir.",
            "cofre", "Guardas tus cosas aqui. Que ordenado.",
            "cristal", "Ventanas. Asi puedo verte desde fuera.",
            "antorcha", "Luces. Para que, si ya estoy dentro?",
            "obsidiana", "Obsidiana. Buen intento.",
            "horno", "Un horno. Huele a hogar. Me gusta.",
            "madera", "Madera. Arde muy bien.",
            "piedra", "Piedra. Mas lenta de romper. Para mi, igual.");

    private static final int[] HITOS = {50, 150, 300, 600, 1000};
    private static final String[] FRASES_HITO = {
            "Ya van 50 bloques. Esto empieza a parecer una casa.",
            "150 bloques. Los he contado todos.",
            "300 bloques. Es tu casa o tu tumba?",
            "600 bloques. Vas a necesitar mas puertas para encerrarte.",
            "Mil bloques. Una casa enorme para alguien tan solo."};

    public Casa(Mente mente) {
        this.mente = mente;
    }

    private static CompoundTag memoria(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag persistente = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, persistente);
        CompoundTag m = persistente.getCompound("umbra_casa");
        persistente.put("umbra_casa", m);
        return m;
    }

    private static String clase(BlockState s) {
        if (s.is(BlockTags.DOORS)) return "puerta";
        if (s.is(BlockTags.BEDS)) return "cama";
        if (s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST) || s.is(Blocks.BARREL) || s.is(Blocks.ENDER_CHEST)) return "cofre";
        if (s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.LANTERN)) return "antorcha";
        if (s.is(Tags.Blocks.GLASS) || s.is(Tags.Blocks.GLASS_PANES)) return "cristal";
        if (s.is(Blocks.OBSIDIAN) || s.is(Blocks.CRYING_OBSIDIAN)) return "obsidiana";
        if (s.is(Blocks.FURNACE) || s.is(Blocks.BLAST_FURNACE) || s.is(Blocks.SMOKER) || s.is(Blocks.CRAFTING_TABLE)) return "horno";
        if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS)) return "madera";
        if (s.is(Tags.Blocks.STONE) || s.is(Tags.Blocks.COBBLESTONE) || s.is(BlockTags.STONE_BRICKS)) return "piedra";
        return "otro";
    }

    /** Lo que cuenta cuando le preguntas por tu casa. */
    public static String resumen(ServerPlayer p) {
        CompoundTag m = memoria(p);
        int total = m.getInt("total");
        if (total == 0) return "No has construido nada. Todavia.";
        StringBuilder s = new StringBuilder("Has puesto " + total + " bloques");
        if (m.getInt("madera") > 0) s.append(", ").append(m.getInt("madera")).append(" de madera");
        if (m.getInt("piedra") > 0) s.append(", ").append(m.getInt("piedra")).append(" de piedra");
        if (m.getInt("cristal") > 0) s.append(", ").append(m.getInt("cristal")).append(" ventanas");
        s.append(". ");
        s.append(m.getInt("puerta") > 0 ? "Tienes " + m.getInt("puerta") + " puertas. No me detienen. " : "No tienes ni una puerta. ");
        s.append(m.getInt("cama") > 0 ? "Y una cama: ahi te veo." : "Todavia no hay cama. Aqui no duermes.");
        return s.toString();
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
    public void poner(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag m = memoria(p);
        m.putInt("total", m.getInt("total") + 1);
        String clase = clase(e.getPlacedBlock());
        if (!clase.equals("otro")) m.putInt(clase, m.getInt(clase) + 1);

        long ahora = p.serverLevel().getGameTime();
        if (ahora < enfriar.getOrDefault(p.getUUID(), 0L)) return;
        String frase = null;
        long espera = 20 * 75;

        String vista = "visto_" + clase;
        if (PRIMERA.containsKey(clase) && !m.getBoolean(vista)) {
            m.putBoolean(vista, true);
            frase = PRIMERA.get(clase);
            espera = 20 * 20;
        } else if (m.getInt("hito") < HITOS.length && m.getInt("total") >= HITOS[m.getInt("hito")]) {
            frase = FRASES_HITO[m.getInt("hito")];
            m.putInt("hito", m.getInt("hito") + 1);
        } else if (m.getInt("total") % 20 == 0 && p.getRandom().nextInt(3) == 0) {
            if (p.serverLevel().isNight()) frase = "Construyes de noche? Valiente.";
            else if (m.getInt("cristal") >= 6 && clase.equals("cristal")) frase = "Tantas ventanas. Me gusta mirarte.";
            else if (m.getInt("antorcha") >= 8 && clase.equals("antorcha")) frase = m.getInt("antorcha") + " luces. Les tienes mucho miedo.";
            else if (clase.equals("piedra")) frase = "Paredes gruesas. Y aun asi entro.";
            else if (clase.equals("madera")) frase = "Esa pared la voy a recordar.";
            else frase = "Va quedando bien, " + p.getGameProfile().getName() + ". Sera mia.";
        }
        if (frase == null) return;
        enfriar.put(p.getUUID(), ahora + espera);
        String f = frase;
        pasos.add(new Paso(p, reloj + 40 + p.getRandom().nextInt(60), () -> mente.decir(p, f)));
    }
}

package com.umbra;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** La dimension de los suenos: un pasillo que cuenta la historia y te devuelve. */
public class Sueno {
    public static final ResourceKey<Level> DIMENSION =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(Umbra.ID, "sueno"));
    private static final int LARGO = 62;

    /** Cada capitulo tiene seis carteles. Cada vez que sueñas avanzas uno. */
    private static final String[][] HISTORIA = {
            {"Me llamo Elias", "Construi aqui|mi primera casa", "La tercera noche|llamaron", "Eran tres golpes",
                    "No abri", "Abrio la puerta|de todos modos"},
            {"Baje a la mina|a esconderme", "Puse antorchas|por todas partes", "Se fueron|apagando", "Una|por una",
                    "Oi mi voz|llamandome", "Y conteste"},
            {"Era muy alto", "Se agachaba|para entrar", "Rompio|las ventanas", "Subi|a la torre",
                    "El tambien|sabe trepar", "Nunca mires|atras"},
            {"Deje de dormir", "Si duermo|vengo aqui", "Aqui el|no necesita|puertas", "Encontre|mi tumba",
                    "La fecha|era manana", "Alguien escribe|por mi"},
            {"No soy Elias", "Elias se quedo|en la mina", "Yo use|su voz", "Ahora te|estudio a ti",
                    "Me gusta|tu casa", "Despierta.|Ya estoy|dentro."}};

    private static CompoundTag memoria(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag persistente = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, persistente);
        CompoundTag m = persistente.getCompound("umbra_sueno");
        persistente.put("umbra_sueno", m);
        return m;
    }

    public static boolean soñando(Player p) {
        return p.level().dimension().equals(DIMENSION);
    }

    public static void entrar(ServerPlayer p) {
        ServerLevel destino = p.server.getLevel(DIMENSION);
        if (destino == null || soñando(p)) return;
        CompoundTag m = memoria(p);
        m.putString("dim", p.level().dimension().location().toString());
        m.putDouble("x", p.getX());
        m.putDouble("y", p.getY());
        m.putDouble("z", p.getZ());
        m.putInt("t", 20 * 120);
        m.putInt("vueltas", 0);
        int capitulo = m.getInt("capitulo") % HISTORIA.length;
        m.putInt("capitulo", capitulo + 1);

        int x = Math.floorMod(p.getUUID().hashCode(), 1000) * 32; // un pasillo por jugador
        construir(destino, x, HISTORIA[capitulo]);
        p.stopRiding();
        p.teleportTo(destino, x + 0.5, 2, 1.5, 0, 0);
        Red.efecto(p, Red.GRIS, 20 * 130);
        Red.efecto(p, Red.GLITCH, 30);
        m.putInt("mus", 0);
        Sonidos.tocar(p, Sonidos.ZUMBIDO, 0);
        p.sendSystemMessage(Component.literal("Capitulo " + (capitulo + 1) + ". El pasillo no termina. Lee los carteles y busca la salida. "
                + "Si no puedes mas, escribe /despertar (despues de 30 segundos)."));
    }

    private static void construir(ServerLevel level, int x, String[] carteles) {
        for (int z = 0; z <= LARGO; z++) {
            for (int dx = -3; dx <= 3; dx++) {
                pon(level, x + dx, 1, z, z % 9 == 4 && dx == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.DEEPSLATE_TILES);
                for (int y = 2; y <= 6; y++) {
                    boolean muro = Math.abs(dx) == 3 || z == 0 || z == LARGO;
                    pon(level, x + dx, y, z, muro ? Blocks.BLACK_CONCRETE : Blocks.AIR);
                }
            }
            if (z % 8 == 3) {
                pon(level, x - 2, 2, z, Blocks.SOUL_LANTERN);
                pon(level, x + 2, 4, z + 2, Blocks.COBWEB);
            }
        }
        for (int i = 0; i < carteles.length; i++) {
            BlockPos pos = new BlockPos(x + (i % 2 == 0 ? 2 : -2), 2, 8 + i * 9);
            level.setBlockAndUpdate(pos, Blocks.DARK_OAK_SIGN.defaultBlockState()
                    .setValue(StandingSignBlock.ROTATION, 8));
            if (level.getBlockEntity(pos) instanceof SignBlockEntity s) {
                String[] lineas = carteles[i].split("\\|");
                s.updateText(txt -> {
                    for (int n = 0; n < lineas.length && n < 4; n++) txt = txt.setMessage(n, Component.literal(lineas[n]));
                    return txt.setHasGlowingText(true).setColor(net.minecraft.world.item.DyeColor.WHITE);
                }, true);
            }
        }
        pon(level, x, 2, LARGO - 1, Blocks.SKELETON_SKULL);
    }

    private static void pon(ServerLevel level, int x, int y, int z, Block b) {
        level.setBlock(new BlockPos(x, y, z), b.defaultBlockState(), 2);
    }

    private static void salir(ServerPlayer p) {
        CompoundTag m = memoria(p);
        ResourceLocation id = ResourceLocation.tryParse(m.getString("dim"));
        ServerLevel destino = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (destino == null || destino.dimension().equals(DIMENSION)) destino = p.server.overworld();
        double x = m.getDouble("x"), y = m.getDouble("y"), z = m.getDouble("z");
        if (!m.contains("y")) {
            BlockPos s = destino.getSharedSpawnPos();
            x = s.getX() + 0.5;
            y = s.getY();
            z = s.getZ() + 0.5;
        }
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                new ResourceLocation(Umbra.ID, "bosque"), net.minecraft.sounds.SoundSource.HOSTILE));
        p.teleportTo(destino, x, y, z, p.getYRot() + 180, 0);
        Red.efecto(p, Red.GLITCH, 30);
        Red.efecto(p, Red.GRIS, 1);
        Sonidos.tocar(p, Sonidos.GRITO, 3);
        Logros.dar(p, "sueno");
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !soñando(p)) return;
        CompoundTag m = memoria(p);
        int t = Math.max(0, m.getInt("t") - 1);
        m.putInt("t", t);
        if (p.tickCount % 100 == 0) Sonidos.tocar(p, Sonidos.SUSURRO, 3);
        int mus = m.getInt("mus");
        m.putInt("mus", mus + 1);
        if (mus % (20 * 78) == 20) Sonidos.tocar(p, Sonidos.BOSQUE, 0);
        int x0 = origen(p);
        int vueltas = m.getInt("vueltas");
        // La salida oculta: aparece tras 3 vueltas, en la pared derecha, hacia la mitad del pasillo
        if (vueltas >= 3 && p.getX() > x0 + 3.5 && p.getZ() > 27 && p.getZ() < 33) {
            salir(p);
            return;
        }
        if (p.getY() < 0) {
            salir(p);
            return;
        }
        // Bucle infinito: al llegar al final vuelves al principio
        if (p.getZ() > LARGO - 4) {
            vueltas++;
            m.putInt("vueltas", vueltas);
            p.teleportTo(p.serverLevel(), x0 + 0.5, 2, 1.5, p.getYRot(), p.getXRot());
            Red.efecto(p, Red.GLITCH, 20);
            Sonidos.tocar(p, Sonidos.LATIDO, 0);
            if (vueltas == 3) {
                abrirSalida(p.serverLevel(), x0);
                p.sendSystemMessage(Component.literal("Algo cambio en el pasillo. Hay una luz en la pared derecha."));
            } else if (vueltas < 3) {
                p.sendSystemMessage(Component.literal("Otra vez el mismo pasillo."));
            }
        }
    }

    private static int origen(ServerPlayer p) {
        return Math.floorMod(p.getUUID().hashCode(), 1000) * 32;
    }

    private static void abrirSalida(ServerLevel level, int x0) {
        for (int y = 2; y <= 3; y++) {
            pon(level, x0 + 3, y, 30, Blocks.AIR);
            pon(level, x0 + 4, y, 30, Blocks.AIR);
            pon(level, x0 + 5, y, 30, Blocks.SEA_LANTERN);
        }
        pon(level, x0 + 4, 1, 30, Blocks.DEEPSLATE_TILES);
        pon(level, x0 + 4, 4, 30, Blocks.SEA_LANTERN);
    }

    /** Salida de emergencia: siempre funciona despues de 30 segundos. */
    @SubscribeEvent
    public void comandos(net.minecraftforge.event.RegisterCommandsEvent e) {
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("despertar").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            if (!soñando(p)) {
                p.sendSystemMessage(Component.literal("No estas sonando."));
                return 0;
            }
            if (memoria(p).getInt("t") > 20 * 90) {
                p.sendSystemMessage(Component.literal("Aun no puedes despertar. Espera unos segundos."));
                return 0;
            }
            salir(p);
            return 1;
        }));
    }

    @SubscribeEvent
    public void sinDano(LivingHurtEvent e) {
        if (e.getEntity() instanceof Player p && soñando(p)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void sinRomper(BlockEvent.BreakEvent e) {
        if (soñando(e.getPlayer()) && !e.getPlayer().isCreative()) e.setCanceled(true);
    }
}

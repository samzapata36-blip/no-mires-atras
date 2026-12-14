package com.umbra;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/** Estudia al jugador, le habla, le contesta y deja rastros en el mundo. */
public class Mente {
    private record Respuesta(ServerPlayer jugador, String texto, int cuando) {}

    private final List<Respuesta> pendientes = new ArrayList<>();
    private int reloj = 0;

    // ---------- Memoria (se guarda con el mundo y sobrevive a la muerte) ----------
    private static CompoundTag memoria(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag persistente = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, persistente);
        CompoundTag m = persistente.getCompound("umbra");
        persistente.put("umbra", m);
        return m;
    }

    private static void sumar(Player p, String clave) {
        CompoundTag m = memoria(p);
        m.putInt(clave, m.getInt(clave) + 1);
    }

    @SubscribeEvent
    public void romper(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        sumar(p, "bloques");
        if (e.getState().is(Tags.Blocks.ORES)) sumar(p, "minerales");
    }

    @SubscribeEvent
    public void poner(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getPlacedBlock().is(Blocks.TORCH)) sumar(p, "antorchas");
    }

    @SubscribeEvent
    public void morir(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            sumar(p, "muertes");
            memoria(p).putLong("tumba", p.blockPosition().asLong());
        }
    }

    @SubscribeEvent
    public void dormir(PlayerSleepInBedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            memoria(p).putLong("cama", e.getPos().asLong());
        }
    }

    // ---------- Hablar ----------
    public void decir(ServerPlayer p, String texto) {
        p.sendSystemMessage(Component.literal("<???> " + texto).withStyle(ChatFormatting.DARK_RED));
    }

    /** Comentario basado en lo que ha visto de ti. */
    public void observar(ServerPlayer p) {
        CompoundTag m = memoria(p);
        List<String> f = new ArrayList<>();
        f.add("Te estoy estudiando, " + p.getGameProfile().getName() + ".");
        if (m.getInt("bloques") > 30) f.add("Has roto " + m.getInt("bloques") + " bloques. Los conte.");
        if (m.getInt("minerales") > 5) f.add("Te gusta lo que brilla. Ya van " + m.getInt("minerales") + " minerales.");
        if (m.getInt("antorchas") > 5) f.add(m.getInt("antorchas") + " antorchas... le temes a la oscuridad.");
        if (m.getInt("muertes") > 0) f.add("Has muerto " + m.getInt("muertes") + " veces. La proxima sera mia.");
        if (m.contains("cama")) f.add("Se donde duermes.");
        if (p.getHealth() < 8) f.add("Estas herido. Puedo olerlo.");
        if (p.getFoodData().getFoodLevel() < 8) f.add("Tienes hambre. Yo tambien.");
        if (!p.getMainHandItem().isEmpty())
            f.add(p.getMainHandItem().getHoverName().getString() + " no te va a salvar.");
        decir(p, f.get(p.getRandom().nextInt(f.size())));
    }

    @SubscribeEvent
    public void chat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        String t = Normalizer.normalize(e.getRawText().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String r;
        if (t.matches(".*\\b(hola|hey|alguien)\\b.*")) r = "Hola, " + p.getGameProfile().getName() + ". Te esperaba.";
        else if (t.contains("quien eres") || t.contains("que eres")) r = "Soy lo que ves cuando apagas la luz.";
        else if (t.contains("donde estas")) r = "Mas cerca de lo que crees.";
        else if (t.contains("que quieres")) r = "Tu casa. Tu sombra. A ti.";
        else if (t.matches(".*\\b(vete|dejame|largo|para)\\b.*")) r = "No.";
        else if (t.contains("ayuda")) r = "Nadie va a venir.";
        else if (t.contains("miedo")) r = "Lo se. Lo he visto.";
        else if (t.contains("me ves")) r = "Estas en X " + p.getBlockX() + ", Z " + p.getBlockZ() + ".";
        else if (p.getRandom().nextInt(3) == 0) r = "\"" + e.getRawText() + "\"... eso dijiste.";
        else return;
        pendientes.add(new Respuesta(p, r, reloj + 30 + p.getRandom().nextInt(50)));
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        reloj++;
        pendientes.removeIf(r -> {
            if (reloj < r.cuando()) return false;
            if (!r.jugador().hasDisconnected()) decir(r.jugador(), r.texto());
            return true;
        });
    }

    // ---------- Carteles y estructuras (solo ocupan aire, no rompen nada) ----------
    private static BlockPos hueco(ServerPlayer p, int alto) {
        ServerLevel level = p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return null;
        for (int i = 0; i < 40; i++) {
            int x = p.getBlockX() + p.getRandom().nextInt(17) - 8;
            int z = p.getBlockZ() + p.getRandom().nextInt(17) - 8;
            for (int dy = 4; dy >= -4; dy--) {
                BlockPos pos = new BlockPos(x, p.getBlockY() + dy, z);
                if (pos.distSqr(p.blockPosition()) < 16) continue;
                if (!level.getBlockState(pos.below()).isSolidRender(level, pos.below())) continue;
                boolean libre = true;
                for (int h = 0; h < alto; h++) libre &= level.isEmptyBlock(pos.above(h));
                if (libre) return pos;
            }
        }
        return null;
    }

    public void cartel(ServerPlayer p) {
        BlockPos pos = hueco(p, 1);
        if (pos == null) return;
        String[][] textos = {{"", "NO MIRES", "ATRAS", ""}, {"", "TE VI", "DORMIR", ""},
                {"Aqui yace", p.getGameProfile().getName(), "", ""}, {"VETE", "DE MI", "CASA", ""},
                {"", "llevas " + memoria(p).getInt("bloques"), "bloques rotos", ""}};
        escribir(p, pos, textos[p.getRandom().nextInt(textos.length)]);
    }

    private static void escribir(ServerPlayer p, BlockPos pos, String[] lineas) {
        ServerLevel level = p.serverLevel();
        // gira el cartel hacia el jugador
        double ang = Math.toDegrees(Math.atan2(p.getZ() - pos.getZ() - 0.5, p.getX() - pos.getX() - 0.5)) - 90;
        int rot = Math.floorMod((int) Math.round(ang / 22.5), 16);
        level.setBlockAndUpdate(pos, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rot));
        if (level.getBlockEntity(pos) instanceof SignBlockEntity s) {
            s.updateText(txt -> {
                for (int i = 0; i < 4; i++) txt = txt.setMessage(i, Component.literal(lineas[i]));
                return txt;
            }, true);
        }
    }

    public void estructura(ServerPlayer p) {
        BlockPos pos = hueco(p, 4);
        if (pos == null) return;
        ServerLevel level = p.serverLevel();
        switch (p.getRandom().nextInt(3)) {
            case 0 -> { // cruz
                for (int h = 0; h < 4; h++) colocar(level, pos.above(h), Blocks.DARK_OAK_FENCE);
                colocar(level, pos.above(2).east(), Blocks.DARK_OAK_FENCE);
                colocar(level, pos.above(2).west(), Blocks.DARK_OAK_FENCE);
            }
            case 1 -> { // tumba con tu nombre
                colocar(level, pos, Blocks.MOSSY_COBBLESTONE);
                colocar(level, pos.above(), Blocks.COBBLESTONE_WALL);
                BlockPos delante = pos.relative(Direction.getNearest(p.getX() - pos.getX(), 0, p.getZ() - pos.getZ()));
                if (level.isEmptyBlock(delante) && level.getBlockState(delante.below()).isSolidRender(level, delante.below())) {
                    escribir(p, delante, new String[]{"R.I.P.", p.getGameProfile().getName(), "pronto", ""});
                }
            }
            default -> { // altar de velas
                colocar(level, pos, Blocks.CRYING_OBSIDIAN);
                colocar(level, pos.above(), Blocks.SKELETON_SKULL);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos lado = pos.relative(d);
                    if (level.getBlockState(lado.below()).isSolidRender(level, lado.below()))
                        colocar(level, lado, Blocks.RED_CANDLE);
                }
            }
        }
    }

    private static void colocar(ServerLevel level, BlockPos pos, Block b) {
        if (!level.isEmptyBlock(pos)) return;
        BlockState s = Block.updateFromNeighbourShapes(b.defaultBlockState(), level, pos);
        level.setBlockAndUpdate(pos, s);
    }
}

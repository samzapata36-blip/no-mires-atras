package com.umbra;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Estructuras grandes. Solo se levantan donde hay sitio libre: nunca rompen bloques solidos. */
public class Construcciones {
    private static final int RADIO = 3;

    public static void crear(ServerPlayer p, int tipo) {
        ServerLevel level = p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        BlockPos c = buscarSitio(p);
        if (c == null) return;
        switch (tipo) {
            case 0 -> cabana(level, c);
            case 1 -> pozo(level, c);
            case 2 -> torre(level, c);
            case 3 -> cementerio(level, c);
            case 4 -> circulo(level, c);
            case 5 -> jaula(level, c);
            case 6 -> entradaMina(level, c);
            case 7 -> monolito(level, c);
            case 8 -> campamento(level, c);
            case 9 -> cruzGigante(level, c);
            case 10 -> santuario(level, c);
            default -> laberinto(level, c);
        }
    }

    private static BlockPos buscarSitio(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < 30; i++) {
            double ang = p.getRandom().nextDouble() * Math.PI * 2;
            int d = 10 + p.getRandom().nextInt(10);
            int x = p.getBlockX() + (int) (Math.cos(ang) * d);
            int z = p.getBlockZ() + (int) (Math.sin(ang) * d);
            for (int dy = 5; dy >= -5; dy--) {
                BlockPos c = new BlockPos(x, p.getBlockY() + dy, z);
                if (sirve(level, c)) return c;
            }
        }
        return null;
    }

    private static boolean sirve(ServerLevel level, BlockPos c) {
        for (int x = -RADIO; x <= RADIO; x++) {
            for (int z = -RADIO; z <= RADIO; z++) {
                BlockPos suelo = c.offset(x, -1, z);
                if (!level.getBlockState(suelo).isSolidRender(level, suelo)) return false;
                for (int y = 0; y < 6; y++) {
                    BlockState s = level.getBlockState(c.offset(x, y, z));
                    if (!s.canBeReplaced() || !s.getFluidState().isEmpty()) return false;
                }
            }
        }
        return true;
    }

    private static void pon(ServerLevel level, BlockPos pos, Block b) {
        level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(b.defaultBlockState(), level, pos));
    }

    private static void entradaMina(ServerLevel level, BlockPos c) {
        for (int z = -2; z <= 2; z += 2) {
            for (int y = 0; y < 3; y++) {
                pon(level, c.offset(-2, y, z), Blocks.OAK_FENCE);
                pon(level, c.offset(2, y, z), Blocks.OAK_FENCE);
            }
            for (int x = -2; x <= 2; x++) pon(level, c.offset(x, 3, z), Blocks.OAK_PLANKS);
            pon(level, c.offset(1, 2, z), Blocks.COBWEB);
        }
        for (int z = -3; z <= 3; z++) pon(level, c.offset(0, 0, z), Blocks.RAIL);
        pon(level, c.offset(-1, 0, 1), Blocks.SKELETON_SKULL);
    }

    private static void monolito(ServerLevel level, BlockPos c) {
        for (int y = 0; y < 6; y++) pon(level, c.above(y), y == 4 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
        for (int x = -2; x <= 2; x += 4) pon(level, c.offset(x, 0, 0), Blocks.SOUL_LANTERN);
    }

    private static void campamento(ServerLevel level, BlockPos c) {
        level.setBlockAndUpdate(c, Blocks.SOUL_CAMPFIRE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
        for (int[] q : new int[][]{{2, 0}, {-2, 0}, {0, 2}}) pon(level, c.offset(q[0], 0, q[1]), Blocks.SPRUCE_LOG);
        pon(level, c.offset(1, 0, -2), Blocks.BARREL);
        pon(level, c.offset(-2, 0, -2), Blocks.SKELETON_SKULL);
    }

    private static void cruzGigante(ServerLevel level, BlockPos c) {
        for (int y = 0; y < 6; y++) pon(level, c.above(y), Blocks.STRIPPED_DARK_OAK_LOG);
        for (int x = -2; x <= 2; x++) pon(level, c.offset(x, 4, 0), Blocks.STRIPPED_DARK_OAK_LOG);
    }

    /** Santuario de ritual: la obsidiana llorosa del centro sirve para los rituales. */
    private static void santuario(ServerLevel level, BlockPos c) {
        for (int x = -3; x <= 3; x += 6) {
            for (int z = -3; z <= 3; z += 6) {
                for (int y = 0; y < 3; y++) pon(level, c.offset(x, y, z), Blocks.POLISHED_BLACKSTONE_BRICKS);
                pon(level, c.offset(x, 3, z), Blocks.SOUL_LANTERN);
            }
        }
        pon(level, c, Blocks.CRYING_OBSIDIAN);
        for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) pon(level, c.offset(q[0], 0, q[1]), Blocks.RED_CANDLE);
    }

    private static void laberinto(ServerLevel level, BlockPos c) {
        String[] plano = {"#######", "#.....#", "#.###.#", "..#.#.#", "#.#...#", "#.....#", "#######"};
        for (int z = 0; z < 7; z++) {
            for (int x = 0; x < 7; x++) {
                if (plano[z].charAt(x) != '#') continue;
                for (int y = 0; y < 3; y++) pon(level, c.offset(x - 3, y, z - 3), Blocks.DEEPSLATE_BRICKS);
            }
        }
        pon(level, c, Blocks.SKELETON_SKULL);
    }

    private static void cabana(ServerLevel level, BlockPos c) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                pon(level, c.offset(x, 3, z), Blocks.SPRUCE_PLANKS);
                if (Math.abs(x) != 2 && Math.abs(z) != 2) continue;
                for (int y = 0; y < 3; y++) {
                    if (x == 0 && z == 2 && y < 2) continue; // entrada
                    boolean esquina = Math.abs(x) == 2 && Math.abs(z) == 2;
                    pon(level, c.offset(x, y, z), esquina ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_PLANKS);
                }
            }
        }
        pon(level, c.offset(-1, 2, -1), Blocks.COBWEB);
        pon(level, c.offset(1, 2, 1), Blocks.COBWEB);
        pon(level, c.offset(1, 0, -1), Blocks.CHEST);
        if (level.getBlockEntity(c.offset(1, 0, -1)) instanceof ChestBlockEntity cofre) {
            ItemStack nota = new ItemStack(Items.PAPER);
            nota.setHoverName(Component.literal("Dia 7: ya no parpadea"));
            cofre.setItem(13, nota);
            cofre.setItem(4, new ItemStack(Items.BONE, 3));
        }
    }

    private static void pozo(ServerLevel level, BlockPos c) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                pon(level, c.offset(x, 0, z), x == 0 && z == 0 ? Blocks.BLACK_CONCRETE : Blocks.MOSSY_STONE_BRICKS);
                pon(level, c.offset(x, 3, z), Blocks.DARK_OAK_PLANKS);
            }
        }
        for (int y = 1; y < 3; y++) {
            pon(level, c.offset(-1, y, 0), Blocks.DARK_OAK_FENCE);
            pon(level, c.offset(1, y, 0), Blocks.DARK_OAK_FENCE);
        }
    }

    private static void torre(ServerLevel level, BlockPos c) {
        for (int y = 0; y < 6; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;
                    if (y == 5 && (x + z) % 2 != 0) continue; // almenas
                    boolean musgo = level.random.nextInt(3) == 0;
                    pon(level, c.offset(x, y, z), musgo ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
                }
            }
        }
        pon(level, c, Blocks.SOUL_SAND);
        pon(level, c.above(), Blocks.SOUL_FIRE);
    }

    private static void cementerio(ServerLevel level, BlockPos c) {
        for (int x = -2; x <= 2; x += 2) {
            for (int z = -2; z <= 2; z += 4) {
                pon(level, c.offset(x, 0, z), Blocks.COBBLESTONE_WALL);
                pon(level, c.offset(x, 0, z + (z < 0 ? 1 : -1)), Blocks.MOSS_CARPET);
            }
        }
        pon(level, c, Blocks.SOUL_LANTERN);
    }

    private static void circulo(ServerLevel level, BlockPos c) {
        int[][] puntos = {{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}};
        for (int[] q : puntos) {
            pon(level, c.offset(q[0], 0, q[1]), Blocks.COBBLED_DEEPSLATE);
            pon(level, c.offset(q[0], 1, q[1]), Blocks.RED_CANDLE);
        }
        pon(level, c, Blocks.CRYING_OBSIDIAN);
        pon(level, c.above(), Blocks.SKELETON_SKULL);
    }

    private static void jaula(ServerLevel level, BlockPos c) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                pon(level, c.offset(x, 3, z), Blocks.DEEPSLATE_TILES);
                if (x == 0 && z == 0 || x == 0 && z == 1) continue; // la puerta esta abierta...
                for (int y = 0; y < 3; y++) pon(level, c.offset(x, y, z), Blocks.IRON_BARS);
            }
        }
        pon(level, c, Blocks.SKELETON_SKULL);
    }
}

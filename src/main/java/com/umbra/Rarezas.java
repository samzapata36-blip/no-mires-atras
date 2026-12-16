package com.umbra;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Quince cosas raras que pasan de repente. */
public class Rarezas {
    public static final int TOTAL = 25;

    public static void hacer(ServerPlayer p, int n) {
        ServerLevel level = p.serverLevel();
        String nombre = p.getGameProfile().getName();
        switch (n) {
            case 1 -> { // se te cierra el inventario o el cofre
                p.closeContainer();
                susurro(p, "Deja eso.");
            }
            case 2 -> { // te desordena la barra rapida (no se pierde nada)
                var cosas = p.getInventory().items;
                for (int i = 8; i > 0; i--) {
                    int j = p.getRandom().nextInt(i + 1);
                    ItemStack t = cosas.get(i);
                    cosas.set(i, cosas.get(j));
                    cosas.set(j, t);
                }
                susurro(p, "Ordene tus cosas.");
            }
            case 3 -> // te gira de golpe
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot() + 180, p.getXRot());
            case 4 -> { // los animales te miran
                for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(16))) {
                    a.getNavigation().stop();
                    a.lookAt(EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
                }
                susurro(p, "Ellos tambien te miran.");
            }
            case 5 -> sonido(p, SoundEvents.CREEPER_PRIMED, 1.0F); // creeper que no existe
            case 6 -> p.sendSystemMessage(Component.literal(nombre + " fue asesinado por ???"));
            case 7 -> { // anochece de golpe
                long dia = level.getDayTime() / 24000L;
                if (level.isDay() && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
                    level.setDayTime(dia * 24000L + 14000L);
                    susurro(p, "Ya es hora.");
                }
            }
            case 8 -> level.setWeatherParameters(0, 2400, true, true); // tormenta
            case 9 -> p.displayClientMessage(Component.literal("hay algo detras de ti")
                    .withStyle(ChatFormatting.DARK_RED), true);
            case 10 -> { // un empujon
                var v = p.getViewVector(1.0F);
                p.push(v.x * 0.6, 0.25, v.z * 0.6);
                p.hurtMarked = true;
            }
            case 11 -> { // telaranas
                for (int i = 0; i < 6; i++) poner(p, Blocks.COBWEB);
            }
            case 12 -> { // velas a tu alrededor
                for (int i = 0; i < 8; i++) poner(p, Blocks.RED_CANDLE);
            }
            case 13 -> { // una nota en tu inventario
                ItemStack nota = new ItemStack(Items.PAPER);
                nota.setHoverName(Component.literal("Te vi el dia " + (level.getDayTime() / 24000L + 1)));
                p.getInventory().add(nota);
            }
            case 14 -> { // explosion lejana
                sonido(p, SoundEvents.GENERIC_EXPLODE, 0.5F);
                p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100));
            }
            case 16 -> diario(p);
            case 17 -> sonido(p, SoundEvents.WOODEN_DOOR_OPEN, 0.6F); // una puerta que no es
            case 18 -> sonido(p, SoundEvents.GLASS_BREAK, 0.7F);
            case 19 -> sonido(p, SoundEvents.CHEST_OPEN, 0.5F);
            case 20 -> p.sendSystemMessage(Component.literal("??? se ha unido a la partida")
                    .withStyle(ChatFormatting.YELLOW));
            case 21 -> { // hambre repentina
                p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100));
                susurro(p, "Comparte.");
            }
            case 22 -> { // pies pesados
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                susurro(p, "Quedate un poco mas.");
            }
            case 23 -> { // flores marchitas
                for (int i = 0; i < 5; i++) poner(p, Blocks.DEAD_BUSH);
            }
            case 24 -> Sonidos.tocar(p, Sonidos.CAMPANA, 8);
            case 25 -> {
                Sonidos.tocar(p, Sonidos.RISA, 2);
                p.displayClientMessage(Component.literal("no mires atras").withStyle(ChatFormatting.DARK_RED), true);
            }
            default -> { // flotas un instante
                p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 15));
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80));
                susurro(p, "Ven arriba.");
            }
        }
    }

    private static final String[] PAGINAS = {
            "Dia 1\n\nAlguien movio mis antorchas. Vivo solo.",
            "Dia 3\n\nTres golpes en la puerta. No habia huellas.",
            "Dia 5\n\nLo vi. Es muy alto y se agacha para entrar.",
            "Dia 6\n\nLa obsidiana que llora lo calma. Le di un hueso.",
            "Dia 8\n\nYa habla como yo. Si lees esto, no le contestes."};

    /** El diario de Elias aparece en tu inventario. */
    private static void diario(ServerPlayer p) {
        ItemStack libro = new ItemStack(Items.WRITTEN_BOOK);
        var tag = libro.getOrCreateTag();
        tag.putString("title", "Diario de Elias");
        tag.putString("author", "Elias");
        var paginas = new net.minecraft.nbt.ListTag();
        for (String texto : PAGINAS) {
            paginas.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(texto))));
        }
        tag.put("pages", paginas);
        p.getInventory().add(libro);
        susurro(p, "Se le cayo esto.");
    }

    private static void susurro(ServerPlayer p, String texto) {
        p.sendSystemMessage(Component.literal("<???> " + texto).withStyle(ChatFormatting.DARK_RED));
    }

    private static void sonido(ServerPlayer p, SoundEvent s, float tono) {
        p.playNotifySound(s, SoundSource.HOSTILE, 1.0F, tono);
    }

    /** Solo en aire, sobre suelo firme y si mobGriefing lo permite. */
    private static void poner(ServerPlayer p, Block bloque) {
        ServerLevel level = p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        BlockPos pos = p.blockPosition().offset(p.getRandom().nextInt(7) - 3, 0, p.getRandom().nextInt(7) - 3);
        if (!pos.equals(p.blockPosition()) && level.isEmptyBlock(pos)
                && level.getBlockState(pos.below()).isSolidRender(level, pos.below())) {
            level.setBlockAndUpdate(pos, bloque.defaultBlockState());
        }
    }
}

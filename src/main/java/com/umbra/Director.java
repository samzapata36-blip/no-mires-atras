package com.umbra;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.umbra.entity.HorrorEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Decide cuando y como asustar a cada jugador. */
public class Director {
    private final Mente mente;
    Escenas escenas;

    public Director(Mente mente) {
        this.mente = mente;
    }

    private final Map<UUID, Integer> espera = new HashMap<>();

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.isSpectator() || !p.isAlive() || Sueno.soñando(p)) return;

        int quedan = espera.getOrDefault(p.getUUID(), 20 * 40) - 1;
        if (quedan > 0) {
            espera.put(p.getUUID(), quedan);
            return;
        }
        if (Mundo.enPaz(p)) {
            espera.put(p.getUUID(), 200);
            return;
        }
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        int noche = (int) (level.getDayTime() / 24000L);
        if (noche >= 4) Logros.dar(p, "superviviente");
        // Cuantos mas dias pasan, mas frecuentes los sustos (minimo 20 s)
        int base = Math.max(20 * 20, 20 * 60 - noche * 20 * 5);
        espera.put(p.getUUID(), base + r.nextInt(20 * 30));

        if (r.nextInt(3) == 0) Rarezas.hacer(p, 1 + r.nextInt(Rarezas.TOTAL));

        // Una de cada cuatro veces, una escena completa
        if (r.nextInt(4) == 0) {
            escenas.escena(p, 1 + r.nextInt(Escenas.TOTAL));
            return;
        }

        // Ademas del susto, a veces te habla o deja un rastro
        int extra = r.nextInt(10);
        if (extra < 4) mente.observar(p);
        else if (extra < 6) mente.cartel(p);
        else if (extra < 8) mente.estructura(p);

        boolean cueva = !level.canSeeSky(p.blockPosition()) && p.getY() < 50
                && level.getBrightness(LightLayer.SKY, p.blockPosition()) == 0;

        if (cueva) {
            evento(p, r.nextBoolean() ? "cueva" : "susurro");
        } else if (level.isNight()) {
            String[] lista = {"acechador", "observador", "pesadilla", "puertas", "susurro", "alto", "glitch", "gris", "pantalla", "herido", "dama"};
            evento(p, lista[r.nextInt(lista.length)]);
        } else if (noche >= 1 && r.nextInt(3) == 0) {
            evento(p, r.nextBoolean() ? "observador" : "mensaje");
        }
    }

    void evento(ServerPlayer p, String nombre) {
        if (Sueno.soñando(p)) return;
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        switch (nombre) {
            case "acechador" -> {
                if (aparecer(p, Umbra.ACECHADOR.get(), 14, 22, true)) sonar(p, SoundEvents.AMBIENT_CAVE.value(), 0.6F);
            }
            case "observador" -> {
                if (aparecer(p, Umbra.OBSERVADOR.get(), 24, 40, false) && r.nextBoolean()) mensaje(p);
            }
            case "cueva" -> {
                if (aparecer(p, Umbra.REPTADOR.get(), 8, 16, true)) {
                    sonar(p, SoundEvents.WARDEN_NEARBY_CLOSER, 0.8F);
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120));
                }
            }
            case "pesadilla" -> {
                int cuantos = Math.min(4, 1 + (int) (level.getDayTime() / 24000L) / 3);
                for (int i = 0; i < cuantos; i++) aparecer(p, Umbra.PESADILLA.get(), 16, 28, false);
                sonar(p, SoundEvents.WITHER_AMBIENT, 0.5F);
            }
            case "puertas" -> {
                for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-8, -2, -8), p.blockPosition().offset(8, 3, 8))) {
                    BlockState s = level.getBlockState(pos);
                    if (s.is(BlockTags.WOODEN_DOORS) && s.getBlock() instanceof DoorBlock puerta) {
                        puerta.setOpen(null, level, s, pos, !s.getValue(DoorBlock.OPEN));
                        return;
                    }
                }
                sonar(p, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.7F);
            }
            case "alto" -> {
                if (aparecer(p, Umbra.ALTO.get(), 18, 28, true)) {
                    sonar(p, SoundEvents.WARDEN_NEARBY_CLOSEST, 0.6F);
                    Logros.dar(p, "alto");
                }
            }
            case "glitch" -> {
                if (aparecer(p, Umbra.GLITCH.get(), 10, 18, false)) Red.efecto(p, Red.GLITCH, 25);
            }
            case "gris" -> {
                Red.efecto(p, Red.GRIS, 20 * 30);
                sonar(p, SoundEvents.AMBIENT_CAVE.value(), 0.5F);
            }
            case "pantalla" -> Red.efecto(p, Red.GLITCH, 40);
            case "minero" -> {
                if (aparecer(p, Umbra.MINERO.get(), 10, 20, true)) Sonidos.tocar(p, Sonidos.CADENAS, 6);
            }
            case "herido" -> {
                if (aparecer(p, Umbra.HERIDO.get(), 8, 16, false)) sonar(p, SoundEvents.VILLAGER_NO, 0.5F);
            }
            case "dama" -> {
                if (aparecer(p, Umbra.DAMA.get(), 12, 20, false)) Sonidos.tocar(p, Sonidos.RECUERDO, 0);
            }
            case "mensaje" -> mensaje(p);
            case "hablar" -> mente.observar(p);
            case "cartel" -> mente.cartel(p);
            case "estructura" -> mente.estructura(p);
            default -> sonar(p, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5F);
        }
    }

    private void mensaje(ServerPlayer p) {
        String[] frases = {"Te veo.", "No estas solo.", "Mira detras de ti.", "Por que apagaste la luz?",
                "Esta casa no es tuya.", p.getGameProfile().getName() + "...",
                "Ya casi.", "Hoy me acerco mas.", "Cuenta hasta tres.", "Tu sombra llega tarde.",
                "Dejaste una luz encendida.", "Los aldeanos tampoco abrieron."};
        p.sendSystemMessage(Component.literal(frases[p.getRandom().nextInt(frases.length)])
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
    }

    /** Sonido que solo oye este jugador, a su espalda. */
    private void sonar(ServerPlayer p, SoundEvent sonido, float tono) {
        Vec3 atras = p.position().subtract(p.getViewVector(1.0F).scale(4));
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sonido),
                SoundSource.HOSTILE, atras.x, atras.y, atras.z, 1.0F, tono, p.getRandom().nextLong()));
    }

    boolean aparecer(ServerPlayer p, EntityType<? extends HorrorEntity> tipo, int min, int max, boolean aEspaldas) {
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        double frente = Math.atan2(p.getViewVector(1.0F).z, p.getViewVector(1.0F).x);
        for (int intento = 0; intento < 40; intento++) {
            double ang = aEspaldas
                    ? frente + Math.PI + (r.nextDouble() - 0.5) * 2.0
                    : frente + (r.nextDouble() - 0.5) * 1.5;
            double dist = min + r.nextInt(max - min + 1);
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * dist);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * dist);
            for (int dy = 6; dy >= -6; dy--) {
                BlockPos pos = new BlockPos(x, p.getBlockY() + dy, z);
                if (!level.getBlockState(pos.below()).isSolidRender(level, pos.below())) continue;
                HorrorEntity m = tipo.create(level);
                if (m == null) return false;
                m.moveTo(x + 0.5, pos.getY(), z + 0.5, r.nextFloat() * 360, 0);
                if (level.noCollision(m) && !level.containsAnyLiquid(m.getBoundingBox())) {
                    level.addFreshEntity(m);
                    return true;
                }
            }
        }
        return false;
    }

    /** Decir ciertas cosas en el chat hace que aparezca. */
    @SubscribeEvent
    public void invocar(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        String t = java.text.Normalizer.normalize(e.getRawText().toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String que;
        if (t.matches(".*\\b(ven|aparece)\\b.*")) que = "alto";
        else if (t.contains("sigueme")) que = "acechador";
        else if (t.contains("mirame")) que = "observador";
        else if (t.contains("pesadilla")) que = "pesadilla";
        else if (t.contains("construye")) que = "estructura";
        else if (t.contains("escribe")) que = "cartel";
        else if (t.contains("escena")) que = "escena";
        else return;
        p.server.execute(() -> {
            if (que.equals("escena")) escenas.escena(p, 1 + p.getRandom().nextInt(Escenas.TOTAL));
            else evento(p, que);
        });
    }

    /** /nomires <evento>  (requiere trucos activados) */
    @SubscribeEvent
    public void comandos(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> raiz = Commands.literal("nomires")
                .requires(s -> s.hasPermission(2));
        for (String n : new String[]{"acechador", "observador", "cueva", "pesadilla", "puertas", "mensaje", "susurro", "hablar", "cartel", "estructura", "alto", "glitch", "gris", "pantalla", "herido", "dama"}) {
            raiz.then(Commands.literal(n).executes(c -> {
                evento(c.getSource().getPlayerOrException(), n);
                return 1;
            }));
        }
        raiz.then(Commands.literal("sueno").executes(c -> {
            escenas.sueno(c.getSource().getPlayerOrException());
            return 1;
        }));
        for (int i = 1; i <= Escenas.TOTAL; i++) {
            final int n = i;
            raiz.then(Commands.literal("escena" + n).executes(c -> {
                escenas.escena(c.getSource().getPlayerOrException(), n);
                return 1;
            }));
        }
        for (int i = 1; i <= Rarezas.TOTAL; i++) {
            final int n = i;
            raiz.then(Commands.literal("rara" + n).executes(c -> {
                Rarezas.hacer(c.getSource().getPlayerOrException(), n);
                return 1;
            }));
        }
        e.getDispatcher().register(raiz);
    }
}

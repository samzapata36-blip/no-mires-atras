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

    /** Sin tildes ni mayusculas. Gana la primera fila que coincida. */
    private static final String[][] PALABRAS = {
            {"idiota|estupido|estupida|imbecil|tonto|tonta|inutil", "Insultame otra vez. Te reto."},
            {"mierda|joder|carajo", "Cuida esa boca. Aqui abajo todo se oye."},
            {"puta|puto|hijueputa|gonorrea|malparido", "Voy a recordar eso cuando cierres los ojos."},
            {"cabron|pendejo|gilipollas|cono|verga", "Sigue hablando asi. Me acerco con cada palabra."},
            {"feo|fea", "Espera a verme de cerca."},
            {"callate|calla|silencio", "El silencio es mio."},
            {"vete|dejame|largo|basta|detente", "No."},
            {"hola|hey|alguien", "Hola, %n. Te esperaba."},
            {"adios|chao|bye", "No puedes irte."},
            {"quien eres|que eres", "Soy lo que ves cuando apagas la luz."},
            {"como te llamas|tu nombre", "Ya lo sabes. No mires atras."},
            {"donde estas", "Mas cerca de lo que crees."},
            {"que quieres", "Tu casa. Tu sombra. A ti."},
            {"por que", "Porque encendiste la primera antorcha."},
            {"ayuda|auxilio|socorro", "Nadie va a venir."},
            {"miedo|susto|asustado", "Lo se. Lo he visto."},
            {"me ves", "Estas en X %x, Z %z."},
            {"amigo|amiga|amigos", "Los tuyos ya no responden."},
            {"amor|te quiero|te amo", "Entonces quedate para siempre."},
            {"odio", "Bien. Eso me alimenta."},
            {"perdon|lo siento", "Demasiado tarde."},
            {"por favor|porfa", "Suplicar no sirve."},
            {"casa|hogar", "Tu casa tiene una puerta mas de la que crees."},
            {"dormir|sueno|cama", "Duerme. Yo vigilo."},
            {"noche|oscuro|oscuridad", "La noche es mia."},
            {"dia|sol", "El sol no dura."},
            {"luz|antorcha", "Las antorchas se caen solas."},
            {"cueva|mina", "Alla abajo no estas solo."},
            {"diamante|oro|hierro", "Lo que brilla llama la atencion."},
            {"morir|muerte|muerto", "Ya te tengo una tumba."},
            {"matar|matarte|te mato", "No se puede matar lo que no esta vivo."},
            {"espada|arco|armadura", "Eso no te va a salvar."},
            {"corre|huir|escapar", "Corre. Me gusta."},
            {"juego|minecraft|mod", "Crees que esto es un juego?"},
            {"real|verdad|mentira", "Mira detras de tu silla."},
            {"dios", "Aqui no te escucha."},
            {"jaja|jajaja|xd", "Riete ahora."},
            {"sangre", "No es tuya. Todavia."},
            {"ojos", "Los tengo abiertos."},
            {"espejo", "No te acerques al espejo."},
            {"puerta", "Ya la abri."},
            {"ventana", "Me asomo cuando quiero."},
            {"sombra", "La tuya se mueve sola."},
            {"fantasma", "Peor que eso."},
            {"demonio", "Me han llamado cosas mas amables."},
            {"herobrine", "No pronuncies ese nombre."},
            {"elias", "Elias no puede contestar."},
            {"sotano", "No bajes."},
            {"pozo", "Alguien sigue ahi."},
            {"bosque", "Los arboles tambien escuchan."},
            {"agua|lago|mar", "Se nadar."},
            {"fuego", "El fuego no me conoce."},
            {"perro|gato|lobo", "Ellos si me ven."},
            {"aldeano|aldea", "Ya no queda nadie despierto."},
            {"comida|hambre", "Guarda algo para mi."},
            {"familia|mama|papa", "Ellos no estan aqui."},
            {"solo|sola", "Nunca lo estas."},
            {"seguro|segura|a salvo", "No."},
            {"secreto", "Se todos los tuyos."},
            {"historia|cuentame", "Duerme y te la enseno."},
            {"ritual", "Obsidiana llorosa. Trae un hueso."},
            {"hueso", "Eso me sirve."},
            {"cuerda|cadenas", "El minero las arrastra."},
            {"minero", "Lleva mucho tiempo esperando compania."},
            {"alto|gigante", "No le gustan los techos bajos."},
            {"tumba|cementerio", "Hay una libre."},
            {"cancion|musica", "La cantaba antes de perder la voz."},
            {"frio", "Es porque estoy cerca."},
            {"reloj|hora|tiempo", "Se te esta acabando."},
            {"ayer", "Ayer entre a tu casa."},
            {"manana", "Puede que no llegue."},
            {"gracias", "No me des las gracias."},
            {"si", "Sabia que dirias eso."},
            {"no", "Si."},
            {"hamburguesa|pizza|tacos|pollo", "Ni la comida te salvara."},
            {"escuela|colegio|clase", "Ahi tambien te vigilaba."},
            {"telefono|celular|movil", "Aqui no tienes senal."},
            {"internet|wifi", "No hay conexion. Solo yo."},
            {"youtube|video|stream|directo", "Salgo en tu grabacion? Mira bien el fondo."},
            {"grabando|grabar", "Mira detras de tu camara."},
            {"cumpleanos|fiesta", "Ire a tu fiesta. Sin invitacion."},
            {"navidad|regalo", "Mi regalo esta debajo de tu cama."},
            {"viento|tormenta|trueno|rayo", "La tormenta tapa mis pasos."},
            {"estrella|luna", "La luna lo ve todo."},
            {"creeper|zombi|zombie|esqueleto|arana|enderman", "Son aficionados."},
            {"wither|dragon|ender", "Yo no tengo barra de vida."},
            {"steve", "Steve ya no esta."},
            {"alex", "Alex tampoco."},
            {"notch|mojang", "No los conozco... todavia."},
            {"lag|laggeo", "No es lag. Soy yo."},
            {"bug|error|crash", "No es un error. Soy yo."},
            {"admin|truco|comando|comandos", "Los comandos no me detienen."},
            {"cheat|trampa", "Hacer trampa no cambia el final."},
            {"guardar|cerrar|apagar|salir", "Cerrar el juego no me cierra a mi."},
            {"canta|cantar", "Ya cantas conmigo."},
            {"baila|bailar", "Bailas mejor de noche."},
            {"corazon|corazones", "Cuento tus latidos."},
            {"mano|manos|dedos", "Cuentas los dedos? Yo tambien."},
            {"boca|dientes", "Los mios son muchos."},
            {"mapa|brujula", "Todos los caminos vuelven a mi."},
            {"tesoro|cofre", "Los cofres no guardan lo que importa."},
            {"grito|gritar|grita", "Grita. Aqui nadie oye."},
            {"triste|llorar|lloro", "Las cosas tristes se cuentan mejor de noche."},
            {"aburrido|aburrida", "Yo puedo arreglar eso."},
            {"cansado|cansada|sueno", "Duerme. Yo te cuido."},
            {"rapido|veloz", "Soy mas rapido."},
            {"lento|despacio", "Tu eres el lento."},
            {"arriba", "Arriba tambien llego."},
            {"abajo", "Abajo estoy yo."},
            {"atras|detras", "Si, ahi."},
            {"nunca", "Nunca es mucho tiempo. Para ti, poco."},
            {"siempre", "Siempre. Esa es la palabra."},
            {"bonito|bonita|lindo|linda", "Gracias. Tu tambien estas bien... para mi."},
            {"gracioso|chiste", "Mi chiste es lo que viene despues."},
            {"ojala", "Los deseos se pagan."},
            {"mentiroso|mientes", "Yo nunca miento. Tu si."},
            {"trato|pacto", "Aceptado."}
    };

    /** Cuando no reconoce ninguna palabra, contesta segun lo que escribiste. */
    private static String contestar(ServerPlayer p, String original, String t) {
        String frase = original.length() > 40 ? original.substring(0, 40) + "..." : original;
        String[] opciones;
        if (original.contains("?") || t.matches("^(como|cuando|cuanto|cual|que|quien|donde|puedes|eres|tienes|vas)\\b.*")) {
            opciones = new String[]{"Ya sabes la respuesta.", "Preguntamelo cuando sea de noche.",
                    "No te gustaria saberlo.", "\"" + frase + "\"... preguntas demasiado.",
                    "La respuesta esta detras de ti.", "Duerme y te lo enseno."};
        } else if (t.matches("^(yo|estoy|soy|tengo|voy|quiero|me)\\b.*")) {
            opciones = new String[]{"Lo se. Te estaba mirando.", "\"" + frase + "\". Lo voy a recordar.",
                    "No por mucho tiempo.", "Cuentame mas. Me ayuda a imitarte.", "Eso decia Elias."};
        } else {
            opciones = new String[]{"\"" + frase + "\"... eso dijiste.", "Te escucho.", "Sigue hablando.",
                    "Estoy aprendiendo tu forma de hablar.", "Dilo otra vez, mas bajito.",
                    "Interesante, " + p.getGameProfile().getName() + ".", frase + "... " + frase + "..."};
        }
        return opciones[p.getRandom().nextInt(opciones.length)];
    }

    @SubscribeEvent
    public void chat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        String t = Normalizer.normalize(e.getRawText().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        // Si parece algo serio de verdad, se deja el juego de lado
        if (t.matches(".*(quiero morir|quiero morirme|suicid|matarme|hacerme dano|cortarme|no quiero vivir).*")) {
            p.sendSystemMessage(Component.literal("[No Mires Atras] Salgo del juego un momento: si esto te pasa de "
                    + "verdad, no estas solo. Cuentaselo hoy a un adulto o a alguien de confianza. Si estas en peligro, "
                    + "llama a emergencias (123 en Colombia, 112 en Europa).").withStyle(ChatFormatting.AQUA));
            return;
        }
        String r = Cerebro.pensar(p, t);
        for (String[] fila : PALABRAS) {
            if (r != null) break;
            if (t.matches(".*\\b(" + fila[0] + ")\\b.*")) {
                r = fila[1].replace("%n", p.getGameProfile().getName())
                        .replace("%x", "" + p.getBlockX()).replace("%z", "" + p.getBlockZ());
                break;
            }
        }
        if (r == null) r = contestar(p, e.getRawText(), t);
        Logros.dar(p, "contacto");
        if (t.matches(".*\\b(" + PALABRAS[0][0] + "|" + PALABRAS[1][0] + "|" + PALABRAS[2][0] + "|" + PALABRAS[3][0] + ")\\b.*"))
            Logros.dar(p, "groseria");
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
                {"", "llevas " + memoria(p).getInt("bloques"), "bloques rotos", ""},
                {"", "ESTUVE EN", "TU CAMA", ""}, {"NO ABRAS", "LA PUERTA", "", ""}, {"ELLOS YA", "ESTAN", "DENTRO", ""},
                {"Dia " + (p.serverLevel().getDayTime() / 24000L + 1), "sigues aqui", "", ""}, {"", "CORRE", "", ""},
                {"Elias", "no volvio", "", ""}, {"No queda", "nadie mas", "en la aldea", ""}, {"", "ESCUCHA", "", ""},
                {"Mira arriba", "", "", ""}, {"Ya vienen", "a por ti", "", ""}, {"TU CASA", "ARDERA", "", ""},
                {"Soy yo", "el que", "te mira", ""}, {"", "No duermas", "", ""}, {"El Alto", "cuenta", "tus pasos", ""},
                {"Que frio", "hace aqui", "verdad?", ""}, {"", "NO ESTAS", "A SALVO", ""}};
        escribir(p, pos, textos[p.getRandom().nextInt(textos.length)]);
        Logros.dar(p, "cartel");
    }

    static void escribir(ServerPlayer p, BlockPos pos, String[] lineas) {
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
        Logros.dar(p, "estructura");
        ServerLevel level = p.serverLevel();
        int tipo = p.getRandom().nextInt(15);
        if (tipo >= 3) {
            Construcciones.crear(p, tipo - 3);
            return;
        }
        switch (tipo) {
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

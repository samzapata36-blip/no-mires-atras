package com.umbra;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Entiende preguntas sobre la partida y recuerda lo que le cuentas. */
public class Cerebro {
    private static CompoundTag memoria(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag persistente = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, persistente);
        CompoundTag m = persistente.getCompound("umbra_cerebro");
        persistente.put("umbra_cerebro", m);
        return m;
    }

    private static Matcher busca(String t, String patron) {
        Matcher m = Pattern.compile(patron).matcher(t);
        return m.find() ? m : null;
    }

    private static String corto(String s) {
        s = s.trim();
        return s.length() > 30 ? s.substring(0, 30) : s;
    }

    private static String lugar(long codigo) {
        BlockPos b = BlockPos.of(codigo);
        return "X " + b.getX() + ", Y " + b.getY() + ", Z " + b.getZ();
    }

    /** t llega en minusculas y sin tildes. Devuelve null si no sabe que decir. */
    public static String pensar(ServerPlayer p, String t) {
        CompoundTag m = memoria(p);
        String limpio = t.replaceAll("[^a-z0-9+*/. -]", "").trim();
        String anterior = m.getString("ultimo");
        m.putString("ultimo", limpio);
        String nombre = m.contains("apodo") ? m.getString("apodo") : p.getGameProfile().getName();
        CompoundTag visto = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("umbra");
        Matcher x;

        if (!limpio.isEmpty() && limpio.equals(anterior)) return "Ya me lo dijiste, " + nombre + ". No olvido nada.";

        // ----- si eres grosero, te la devuelve (cada vez mas borde) -----
        if (busca(limpio, "\\b(idiota|estupid[oa]|imbecil|tont[oa]|inutil|mierda|puta|puto|hijueputa|gonorrea|malparido|"
                + "cabron|pendej[oa]|gilipollas|verga|fe[oa]|callate|das asco|apestas|bobo|boba|payaso)\\b") != null) {
            int nivel = m.getInt("groserias");
            m.putInt("groserias", nivel + 1);
            String[][] replicas = {
                    {"Que boquita. Y eso que aun no me conoces.", "Grosero. Me caes peor que tu casa, y mira que es fea.",
                            "Eso es lo mejor que tienes? Que pena."},
                    {"Hablas mucho para alguien que corre tan lento.", "Tu cerebro tiene menos luz que tu cueva.",
                            "He visto zombis con mas conversacion que tu.", "Payaso. Hasta los aldeanos se rien de ti."},
                    {"Ya van " + (nivel + 1) + ". Las tengo anotadas, bocazas.", "Sigue, valiente. Apaga la luz y repitelo.",
                            "Construyes feo, peleas feo y encima insultas feo."}};
            String[] grupo = replicas[Math.min(2, nivel / 2)];
            return grupo[p.getRandom().nextInt(grupo.length)];
        }
        if (busca(limpio, "perdon|lo siento|disculpa") != null && m.getInt("groserias") > 0) {
            m.putInt("groserias", 0);
            return "Te perdono, " + nombre + ". Pero no lo olvido.";
        }

        if (busca(limpio, "mi casa|mi base|mi construccion|lo que construyo") != null
                && busca(limpio, "opinas|piensas|parece|como (?:esta|es|va)|ves|gusta") != null) return Casa.resumen(p);

        // ----- conversacion -----
        if (busca(limpio, "como estas|que tal") != null) return "Mejor que tu. Yo no necesito dormir.";
        if (busca(limpio, "eres real|existes") != null) return "Tan real como el ruido que acabas de oir.";
        if (busca(limpio, "quien te (?:creo|hizo|programo)") != null) return "Alguien que tampoco debio mirar atras.";
        if (busca(limpio, "que (?:hago|puedo hacer|debo hacer)") != null) {
            if (p.getHealth() < 8) return "Curate. No tiene gracia si caes tan facil.";
            if (p.getFoodData().getFoodLevel() < 8) return "Come algo. Te quiero con fuerzas para correr.";
            if (p.serverLevel().isNight()) return "Enciende luces y duerme. Si te atreves.";
            return "Aprovecha el sol. Construye paredes. No serviran.";
        }
        if (busca(limpio, "como (?:te|se) (?:mata|vence|gana|escapo)|como (?:escapar|sobrevivir)") != null)
            return "Un secreto: obsidiana llorosa y un hueso. Cinco minutos de paz.";

        // ----- lo que le cuentas -----
        if ((x = busca(limpio, "(?:me llamo|mi nombre es) (.+)")) != null) {
            m.putString("apodo", corto(x.group(1)));
            return corto(x.group(1)) + "... lo voy a escribir en una tumba.";
        }
        if ((x = busca(limpio, "(?:tengo miedo (?:a|de) |me da miedo |me asustan? )(.+)")) != null) {
            m.putString("miedo", corto(x.group(1)));
            return "Miedo a " + corto(x.group(1)) + ". Gracias por decirmelo.";
        }
        if ((x = busca(limpio, "(?:me gustan?|me encantan?|amo) (.+)")) != null) {
            m.putString("gusto", corto(x.group(1)));
            return "Te gusta " + corto(x.group(1)) + ". A mi me gusta lo que a ti te gusta.";
        }
        if ((x = busca(limpio, "^(?:yo )?(?:quiero|necesito) (.+)")) != null) {
            m.putString("deseo", corto(x.group(1)));
            return "Por que quieres " + corto(x.group(1)) + "? Que darias a cambio?";
        }

        // ----- preguntas sobre la partida -----
        if (busca(limpio, "que sabes de mi|me conoces|que recuerdas") != null) {
            StringBuilder s = new StringBuilder("Eres " + nombre + ".");
            if (m.contains("gusto")) s.append(" Te gusta ").append(m.getString("gusto")).append('.');
            if (m.contains("miedo")) s.append(" Temes a ").append(m.getString("miedo")).append('.');
            if (m.contains("deseo")) s.append(" Quieres ").append(m.getString("deseo")).append('.');
            s.append(" Has muerto ").append(visto.getInt("muertes")).append(" veces.");
            return s.toString();
        }
        if (busca(limpio, "como me llamo|mi nombre") != null) return nombre + ". Por ahora.";
        if (busca(limpio, "que (?:hora|momento) es|es de noche|es de dia") != null)
            return p.serverLevel().isNight() ? "Es de noche. Mi hora." : "Aun es de dia. Aprovechalo.";
        if (busca(limpio, "cuantos dias|que dia es") != null)
            return "Dia " + (p.serverLevel().getDayTime() / 24000L + 1) + ". Cada uno te acercas mas.";
        if (busca(limpio, "donde estoy|mis coordenadas") != null) return "En " + lugar(p.blockPosition().asLong()) + ". Yo tambien.";
        if (busca(limpio, "donde (?:mori|esta mi cuerpo)|mis cosas") != null)
            return visto.contains("tumba") ? "Moriste en " + lugar(visto.getLong("tumba")) + ". Ve, si te atreves."
                    : "Todavia no has muerto. Todavia.";
        if (busca(limpio, "donde (?:esta mi cama|duermo|esta mi casa)") != null)
            return visto.contains("cama") ? "Tu cama esta en " + lugar(visto.getLong("cama")) + ". La conozco bien."
                    : "Aun no has dormido. Te espero.";
        if (busca(limpio, "cuanta vida|como estoy|estoy herido") != null)
            return "Te quedan " + (int) Math.ceil(p.getHealth() / 2) + " corazones. Puedo contarlos.";
        if (busca(limpio, "que tengo|en (?:la|mi) mano") != null)
            return p.getMainHandItem().isEmpty() ? "Las manos vacias. Que valiente."
                    : p.getMainHandItem().getHoverName().getString() + ". No te va a servir.";
        if (busca(limpio, "hay (?:alguien|algo|monstruos|mobs)|que hay cerca|estoy solo") != null) {
            int n = p.serverLevel().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(32)).size();
            return n == 0 ? "No ves a nadie. Eso no significa que no haya." : "Hay " + n + " cerca de ti. Y yo.";
        }
        if (busca(limpio, "llueve|que clima") != null)
            return p.serverLevel().isRaining() ? "Llueve. Asi no oyes los pasos." : "Cielo quieto. Demasiado quieto.";
        if (busca(limpio, "cuantos bloques") != null) return visto.getInt("bloques") + " bloques rotos. Los conte uno por uno.";

        // ----- cuentas -----
        if ((x = busca(limpio, "(\\d{1,6}) *(\\+|-|\\*|x|/|mas|menos|por|entre) *(\\d{1,6})")) != null) {
            long a = Long.parseLong(x.group(1)), b = Long.parseLong(x.group(3));
            String op = x.group(2);
            if ((op.equals("/") || op.equals("entre")) && b == 0) return "Entre cero no queda nada. Como tu.";
            long res = switch (op) {
                case "+", "mas" -> a + b;
                case "-", "menos" -> a - b;
                case "*", "x", "por" -> a * b;
                default -> a / b;
            };
            return res + ". Se contar. Tambien cuento tus respiraciones.";
        }

        // ----- a veces saca un recuerdo -----
        if (p.getRandom().nextInt(6) == 0) {
            if (m.contains("miedo")) return "Sigues temiendo a " + m.getString("miedo") + "? Puedo traerlo.";
            if (m.contains("gusto")) return "Deje algo de " + m.getString("gusto") + " en la oscuridad. Ven a buscarlo.";
        }
        return null;
    }
}

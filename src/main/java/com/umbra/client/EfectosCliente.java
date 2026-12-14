package com.umbra.client;

import com.umbra.Red;
import com.umbra.Umbra;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Random;

/** Mundo gris, pantalla glitcheada y temblor de persecucion. */
@Mod.EventBusSubscriber(modid = Umbra.ID, value = Dist.CLIENT)
public class EfectosCliente {
    private static int gris, glitch, persecucion, susto;
    private static boolean shader;
    private static final Random AZAR = new Random();

    public static void recibir(int tipo, int ticks) {
        if (tipo == Red.GRIS) gris = Math.max(gris, ticks);
        else if (tipo == Red.GLITCH) glitch = Math.max(glitch, ticks);
        else if (tipo == Red.SUSTO) susto = ticks;
        else persecucion = Math.max(persecucion, ticks);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            gris = glitch = persecucion = susto = 0;
            shader = false;
            return;
        }
        if (mc.isPaused()) return;
        if (gris > 0) {
            gris--;
            if (!shader || mc.gameRenderer.currentEffect() == null) {
                mc.gameRenderer.loadEffect(new ResourceLocation("shaders/post/desaturate.json"));
                shader = true;
            }
        } else if (shader) {
            mc.gameRenderer.shutdownEffect();
            shader = false;
        }
        if (glitch > 0) glitch--;
        if (persecucion > 0) persecucion--;
        if (susto > 0) susto--;
    }

    @SubscribeEvent
    public static void camara(ViewportEvent.ComputeCameraAngles e) {
        if (glitch > 0) e.setRoll(e.getRoll() + (AZAR.nextFloat() - 0.5F) * 14);
        else if (persecucion > 0) e.setRoll(e.getRoll() + (AZAR.nextFloat() - 0.5F) * 2.5F);
    }

    @SubscribeEvent
    public static void pantalla(RenderGuiEvent.Post e) {
        GuiGraphics g = e.getGuiGraphics();
        int w = e.getWindow().getGuiScaledWidth();
        int h = e.getWindow().getGuiScaledHeight();
        if (susto > 0) { // una cara se te echa encima
            int lado = (int) (h * (1.6 - susto / 40.0));
            int x = w / 2 - lado / 2 + AZAR.nextInt(9) - 4;
            int y = h / 2 - lado / 2 + AZAR.nextInt(9) - 4;
            int u = Math.max(1, lado / 16);
            g.fill(0, 0, w, h, 0xE6000000);
            g.fill(x, y, x + 16 * u, y + 16 * u, 0xFF141116);
            g.fill(x + 2 * u, y + 6 * u, x + 6 * u, y + 8 * u, 0xFFFFFFFF);
            g.fill(x + 10 * u, y + 6 * u, x + 14 * u, y + 8 * u, 0xFFFFFFFF);
            g.fill(x + 3 * u, y + 11 * u, x + 13 * u, y + 14 * u, 0xFF500000);
            for (int i = 3; i < 13; i += 2) g.fill(x + i * u, y + 11 * u, x + (i + 1) * u, y + 12 * u, 0xFFE0D8C8);
            return;
        }
        if (persecucion > 0) { // bordes rojos que laten
            int alfa = 40 + (int) (35 * Math.sin(System.currentTimeMillis() / 130.0));
            for (int i = 0; i < 4; i++) {
                int color = (alfa / (i + 1)) << 24 | 0x600000;
                int a = i * 8, b = a + 8;
                g.fill(0, a, w, b, color);
                g.fill(0, h - b, w, h - a, color);
                g.fill(a, 0, b, h, color);
                g.fill(w - b, 0, w - a, h, color);
            }
        }
        if (glitch > 0) { // franjas rotas, sin destellos a pantalla completa
            int[] colores = {0xAA000000, 0x66FF0040, 0x6600FFD0, 0x55FFFFFF};
            for (int i = 0; i < 22; i++) {
                int y = AZAR.nextInt(h);
                int x = AZAR.nextInt(w) - w / 4;
                g.fill(x, y, x + 20 + AZAR.nextInt(w / 2), y + 1 + AZAR.nextInt(7), colores[AZAR.nextInt(4)]);
            }
            g.drawCenteredString(Minecraft.getInstance().font, "§kNO MIRES ATRAS", w / 2, h / 3, 0xFF3040);
        }
    }
}

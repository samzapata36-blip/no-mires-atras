package com.umbra.client;

import com.umbra.Umbra;
import com.mojang.blaze3d.vertex.PoseStack;
import com.umbra.entity.Alto;
import com.umbra.entity.HorrorEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class HorrorRenderer<T extends HorrorEntity> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
    private final ResourceLocation textura;

    public HorrorRenderer(EntityRendererProvider.Context c, String nombre) {
        super(c, new ModeloTurbio<T>(c.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        textura = new ResourceLocation(Umbra.ID, "textures/entity/" + nombre + ".png");
        RenderType ojos = RenderType.eyes(new ResourceLocation(Umbra.ID, "textures/entity/" + nombre + "_ojos.png"));
        addLayer(new EyesLayer<T, HumanoidModel<T>>(this) {
            @Override
            public RenderType renderType() {
                return ojos;
            }
        });
    }

    @Override
    public void render(T entidad, float giro, float parcial, PoseStack pila, MultiBufferSource buffer, int luz) {
        model.crouching = entidad.getPose() == Pose.CROUCHING;
        pila.pushPose();
        if (entidad instanceof com.umbra.entity.Glitch && entidad.tickCount % 7 < 3) {
            var azar = entidad.getRandom();
            pila.translate((azar.nextFloat() - 0.5F) * 0.5F, 0, (azar.nextFloat() - 0.5F) * 0.5F);
        }
        super.render(entidad, giro, parcial, pila, buffer, luz);
        pila.popPose();
    }

    @Override
    protected void scale(T entidad, PoseStack pila, float parcial) {
        if (entidad instanceof Alto) {
            boolean agachado = entidad.getPose() == Pose.CROUCHING;
            pila.scale(1.2F, agachado ? 1.1F : 1.5F, 1.2F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entidad) {
        return textura;
    }
}

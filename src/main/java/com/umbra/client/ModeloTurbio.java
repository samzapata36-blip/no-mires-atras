package com.umbra.client;

import com.umbra.entity.Alto;
import com.umbra.entity.Glitch;
import com.umbra.entity.HorrorEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/** Cabeza que se tuerce a tirones, brazos colgando o estirados. */
public class ModeloTurbio<T extends HorrorEntity> extends HumanoidModel<T> {
    public ModeloTurbio(ModelPart raiz) {
        super(raiz);
    }

    @Override
    public void setupAnim(T e, float paso, float fuerza, float edad, float giro, float cabeceo) {
        super.setupAnim(e, paso, fuerza, edad, giro, cabeceo);
        // tic del cuello cada poco
        if (((int) edad + e.getId() * 7) % 60 < 8) head.zRot = (float) Math.sin(edad * 3) * 0.7F;
        else head.zRot = 0.25F;

        if (e instanceof Alto) {
            boolean corre = fuerza > 0.2F;
            rightArm.xRot = corre ? -1.5F + (float) Math.sin(edad * 0.9) * 0.9F : (float) Math.sin(edad * 0.05) * 0.1F;
            leftArm.xRot = corre ? -1.5F - (float) Math.sin(edad * 0.9) * 0.9F : -rightArm.xRot;
            rightArm.zRot = 0.2F;
            leftArm.zRot = -0.2F;
        } else if (e instanceof Glitch) {
            rightArm.zRot = (float) Math.sin(edad * 2.7) * 2.0F;
            leftArm.xRot = (float) Math.cos(edad * 3.3) * 2.0F;
            head.yRot += (float) Math.sin(edad * 5) * 0.8F;
        }
        hat.copyFrom(head);
    }
}

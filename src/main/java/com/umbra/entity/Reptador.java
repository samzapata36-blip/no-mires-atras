package com.umbra.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Criatura de las cuevas que arranca las antorchas. */
public class Reptador extends HorrorEntity {
    public Reptador(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved() || tickCount % 20 != 0) return;
        if (!level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-4, -2, -4), blockPosition().offset(4, 3, 4))) {
            BlockState s = level().getBlockState(pos);
            if (s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH)) {
                level().destroyBlock(pos, true); // la antorcha cae como objeto
                return;
            }
        }
    }
}

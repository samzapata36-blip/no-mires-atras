package com.umbra.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

/** Mide tres bloques, se agacha para pasar por huecos de dos y rompe puertas y cristales. */
public class Alto extends HorrorEntity {
    private static final EntityDimensions AGACHADO = EntityDimensions.scalable(0.6F, 1.9F);

    public Alto(EntityType<? extends Monster> tipo, Level level) {
        super(tipo, level);
        net.minecraft.world.entity.ai.attributes.AttributeInstance rango = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        if (rango != null) rango.setBaseValue(128.0D);
    }

    /** Como una arana: trepa si choca con una pared mientras persigue. */
    @Override
    public boolean onClimbable() {
        return (horizontalCollision && getTarget() != null) || super.onClimbable();
    }

    @Override
    protected int vidaMaxima() {
        return 20 * 180;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return pose == Pose.CROUCHING ? AGACHADO : super.getDimensions(pose);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions d) {
        return d.height * 0.9F;
    }

    /** Busca caminos como si midiera dos bloques, y a traves de puertas. */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int max) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    @Override
                    public void prepare(PathNavigationRegion region, Mob mob) {
                        super.prepare(region, mob);
                        entityHeight = 2;
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                nodeEvaluator.setCanOpenDoors(true);
                return new PathFinder(nodeEvaluator, max);
            }
        };
    }

    /** Si te atrapa, te mata y desaparece. */
    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity victima) {
        if (victima instanceof net.minecraft.server.level.ServerPlayer p && !p.isCreative() && !p.isSpectator()) {
            com.umbra.Red.efecto(p, com.umbra.Red.GLITCH, 40);
            com.umbra.Sonidos.tocar(p, com.umbra.Sonidos.GRITO, 1);
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            p.hurt(damageSources().mobAttack(this), 10000.0F);
            desvanecer();
            return true;
        }
        return super.doHurtTarget(victima);
    }

    /** Al desaparecer, corta su musica de persecucion. */
    @Override
    public void desvanecer() {
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            for (net.minecraft.server.level.ServerPlayer sp : sl.players()) {
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                        new net.minecraft.resources.ResourceLocation(com.umbra.Umbra.ID, "persecucion"),
                        net.minecraft.sounds.SoundSource.HOSTILE));
            }
        }
        super.desvanecer();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || isRemoved()) return;
        // Siempre sabe donde estas
        if (tickCount % 40 == 0) {
            var cerca = level().getNearestPlayer(this, 160);
            if (cerca instanceof net.minecraft.server.level.ServerPlayer sp && !sp.isSpectator() && sp.isAlive()
                    && !com.umbra.Sueno.soñando(sp)) {
                if (!sp.isCreative()) setTarget(sp);
                getNavigation().moveTo(sp, 1.0D);
            }
        }
        LivingEntity objetivo = getTarget();

        // Tambien caza en creativo: el juego no lo deja como objetivo, asi que va a mano
        if (objetivo == null) {
            var cerca = level().getNearestPlayer(this, 48);
            if (cerca instanceof net.minecraft.server.level.ServerPlayer c && c.isCreative() && c.isAlive()) {
                objetivo = c;
                if (distanceTo(c) < 2.5F) {
                    com.umbra.Red.efecto(c, com.umbra.Red.GLITCH, 40);
                    com.umbra.Sonidos.tocar(c, com.umbra.Sonidos.GRITO, 1);
                    swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    c.hurt(damageSources().genericKill(), Float.MAX_VALUE);
                    desvanecer();
                    return;
                }
                getMoveControl().setWantedPosition(c.getX(), c.getY(), c.getZ(), 1.0D);
            }
        }
        Vec3 dir = getDeltaMovement().multiply(1, 0, 1);
        if (objetivo != null) dir = objetivo.position().subtract(position()).multiply(1, 0, 1);
        dir = dir.lengthSqr() > 1.0E-4 ? dir.normalize() : Vec3.ZERO;

        // Agacharse si aqui o justo delante no cabe de pie
        boolean cabe = cabeDePie(Vec3.ZERO) && cabeDePie(dir.scale(0.7));
        Pose pose = cabe ? Pose.STANDING : Pose.CROUCHING;
        if (getPose() != pose) {
            setPose(pose);
            refreshDimensions();
        }

        if (objetivo == null) return;

        // Persecucion: latidos, mundo gris y bordes rojos
        if (objetivo instanceof net.minecraft.server.level.ServerPlayer p && tickCount % 20 == 1) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("El Alto esta a " + (int) distanceTo(p) + " bloques")
                    .withStyle(net.minecraft.ChatFormatting.DARK_RED), true);
            if (tickCount % (20 * 54) == 1) com.umbra.Sonidos.tocar(p, com.umbra.Sonidos.PERSECUCION, 0);
            com.umbra.Red.efecto(p, com.umbra.Red.PERSECUCION, 30);
            com.umbra.Red.efecto(p, com.umbra.Red.GRIS, 30);
            com.umbra.Sonidos.tocar(p, com.umbra.Sonidos.LATIDO, 0);
            if (tickCount % 100 == 1) com.umbra.Sonidos.tocar(p, com.umbra.Sonidos.ZUMBIDO, 0);
        }

        // Nada directo hacia ti, por la superficie o buceando
        if (isInWater()) {
            Vec3 hacia = objetivo.position().subtract(position()).normalize();
            setDeltaMovement(getDeltaMovement().scale(0.8).add(hacia.scale(0.06)));
        }
        // Si estas arriba y hay una pared, deja el camino y va a por ella
        if (horizontalCollision && objetivo.getY() > getY() + 1) {
            getNavigation().stop();
        }
        // Si no hay camino (por ejemplo, una ventana), va en linea recta
        if (getNavigation().isDone() && distanceTo(objetivo) > 2) {
            getMoveControl().setWantedPosition(objetivo.getX(), objetivo.getY(), objetivo.getZ(), 1.0D);
        }
        if (tickCount % 15 == 0) {
            // Bloques normales: solo si esta atascado y no estas arriba (ahi trepa)
            boolean atascado = horizontalCollision && objetivo.getY() <= getY() + 1;
            romperDelante(dir, atascado);
            // Si estas justo debajo, cava hacia abajo
            double dx = objetivo.getX() - getX(), dz = objetivo.getZ() - getZ();
            if (objetivo.getY() < getY() - 1.5 && dx * dx + dz * dz < 9) romper(blockPosition().below(), true);
        }
    }

    private boolean cabeDePie(Vec3 avance) {
        AABB caja = new AABB(getX() - 0.3, getY() + 0.05, getZ() - 0.3, getX() + 0.3, getY() + 2.9, getZ() + 0.3)
                .move(avance);
        // puertas y cristales no cuentan: esos los rompe
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(caja.minX, getY() + 2, caja.minZ),
                BlockPos.containing(caja.maxX, caja.maxY, caja.maxZ))) {
            BlockState s = level().getBlockState(pos);
            if (!rompible(s) && !s.getCollisionShape(level(), pos).isEmpty()
                    && s.getCollisionShape(level(), pos).bounds().move(pos).intersects(caja)) return false;
        }
        return true;
    }

    private static boolean rompible(BlockState s) {
        return s.getBlock() instanceof DoorBlock || s.is(Tags.Blocks.GLASS) || s.is(Tags.Blocks.GLASS_PANES);
    }

    private void romperDelante(Vec3 dir, boolean todo) {
        AABB zona = getBoundingBox().expandTowards(dir.scale(0.8)).inflate(0.2, 0, 0.2);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(zona.minX, zona.minY + 0.05, zona.minZ),
                BlockPos.containing(zona.maxX, zona.maxY, zona.maxZ))) {
            romper(pos, todo);
        }
    }

    /** No toca bloques muy duros (obsidiana, roca madre) ni los que guardan cosas (cofres, hornos). */
    private void romper(BlockPos pos, boolean todo) {
        if (!level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        BlockState s = level().getBlockState(pos);
        if (!rompible(s)) {
            if (!todo || s.hasBlockEntity() || s.getCollisionShape(level(), pos).isEmpty()) return;
            float dureza = s.getDestroySpeed(level(), pos);
            if (dureza < 0 || dureza > 5) return;
        }
        level().destroyBlock(pos, true);
        playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.0F, 0.6F);
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }
}

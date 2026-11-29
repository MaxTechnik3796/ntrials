package cz.maxtechnik.ntrials.entity;

import cz.maxtechnik.ntrials.block.CopperBulbBlock;
import cz.maxtechnik.ntrials.init.basic.NTrialsModSounds;
import cz.maxtechnik.ntrials.init.other.NTrialsModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;


public final class WindBurstHelper {
    public static final String TAG_LAUNCH_TIME = "NTrialsWindLaunchTime";
    public static final String TAG_LAUNCH_Y = "NTrialsWindLaunchY";

    private WindBurstHelper() {}

    public static void spawnBurstParticles(ServerLevel level, Vec3 center, double radius, int largeCount, int smallCount) {
        RandomSource random = level.random;
        for (int i = 0; i < largeCount; i++) {
            double angle = (i / (double) largeCount) * Math.PI * 2.0;
            double dist = 0.5 + random.nextDouble() * 1.5;
            double vx = Math.cos(angle) * dist * 0.25;
            double vy = (random.nextDouble() * 0.2);
            double vz = Math.sin(angle) * dist * 0.25;
            level.sendParticles(NTrialsModParticles.GUST.get(), center.x, center.y, center.z, 1, vx, vy, vz, 0.0);
        }
        for (int i = 0; i < smallCount; i++) {
            double ox = (random.nextDouble() - 0.5) * radius * 0.5;
            double oy = (random.nextDouble() - 0.5) * radius * 0.3;
            double oz = (random.nextDouble() - 0.5) * radius * 0.5;
            level.sendParticles(
                    NTrialsModParticles.SMALL_GUST.get(),
                    center.x + ox * 0.25, center.y + oy * 0.25, center.z + oz * 0.25,
                    1, ox * 0.1, Math.abs(oy) * 0.05, oz * 0.1, 0.0
            );
        }
    }

    public static void playWindSound(Level level, Vec3 center, float volume, float pitch) {
        level.playSound(null, center.x, center.y, center.z, NTrialsModSounds.WIND_BURST.get(), SoundSource.NEUTRAL, volume, pitch);
    }

    public static void applyKnockback(
            ServerLevel level,
            @Nullable Entity directSource,
            @Nullable Entity owner,
            @Nullable Entity exclude,
            Vec3 center,
            double radius,
            double horizontalStrength,
            double verticalBoost,
            float damage,
            boolean grantFallProtection
    ) {
        AABB box = new AABB(center, center).inflate(radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity target : targets) {
            if (target == exclude || target == directSource) continue;
            double distance = target.position().distanceTo(center);
            if (distance > radius) continue;

            if (damage > 0.0f && target != owner) {
                target.hurt(level.damageSources().explosion(directSource, owner), damage);
            }

            Vec3 delta = target.position().subtract(center);
            Vec3 dir = delta.lengthSqr() > 1.0E-4 ? delta.normalize() : new Vec3(0.0, 1.0, 0.0);
            double falloff = 1.0 - (distance / radius);
            double kb = horizontalStrength * falloff;
            double vy = Math.max(dir.y * kb + verticalBoost, verticalBoost * 0.75);

            target.setDeltaMovement(target.getDeltaMovement().add(dir.x * kb, vy, dir.z * kb));
            target.hurtMarked = true;

            if (grantFallProtection && target instanceof Player player) {
                markWindLaunch(player);
            }
        }
    }

    public static void markWindLaunch(Player player) {
        CompoundTag data = player.getPersistentData();
        data.putLong(TAG_LAUNCH_TIME, player.level().getGameTime());
        data.putDouble(TAG_LAUNCH_Y, player.getY());
    }

    public static void triggerBlockInteractions(ServerLevel level, Vec3 center, int blockRadius) {
        BlockPos origin = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-blockRadius, -blockRadius, -blockRadius),
                origin.offset(blockRadius, blockRadius, blockRadius)
        )) {
            BlockState state = level.getBlockState(pos);
            Block block = state.getBlock();

            if (block instanceof DoorBlock door && block != Blocks.IRON_DOOR) {
                if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                    door.setOpen(null, level, state, pos, !door.isOpen(state));
                }
            } else if (block instanceof TrapDoorBlock && block != Blocks.IRON_TRAPDOOR) {
                BlockState next = state.cycle(TrapDoorBlock.OPEN);
                level.setBlock(pos, next, Block.UPDATE_ALL);
                level.playSound(null, pos, next.getValue(TrapDoorBlock.OPEN) ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 1.0f);
            } else if (block instanceof FenceGateBlock) {
                BlockState next = state.cycle(FenceGateBlock.OPEN);
                level.setBlock(pos, next, Block.UPDATE_ALL);
                level.playSound(null, pos, next.getValue(FenceGateBlock.OPEN) ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 1.0f, 1.0f);
            } else if (block instanceof ButtonBlock button) {
                button.press(state, level, pos);
            } else if (block instanceof LeverBlock lever) {
                lever.pull(state, level, pos);
            } else if (block instanceof BellBlock bell) {
                bell.attemptToRing(level, pos, null);
            } else if (block instanceof CandleBlock && state.getValue(CandleBlock.LIT)) {
                CandleBlock.extinguish(null, state, level, pos);
            } else if (block instanceof CopperBulbBlock) {
                BlockState next = state.cycle(CopperBulbBlock.LIT);
                level.setBlock(pos, next, Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 0.8f, next.getValue(CopperBulbBlock.LIT) ? 1.2f : 0.8f);
            }
        }
    }
}

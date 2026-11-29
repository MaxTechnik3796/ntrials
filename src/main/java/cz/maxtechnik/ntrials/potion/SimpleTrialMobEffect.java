package cz.maxtechnik.ntrials.potion;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;


public class SimpleTrialMobEffect extends MobEffect {
    private final boolean cobwebMovement;

    public SimpleTrialMobEffect(MobEffectCategory category, int color, boolean cobwebMovement) {
        super(category, color);
        this.cobwebMovement = cobwebMovement;
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return cobwebMovement;
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (cobwebMovement && entity.level().getBlockState(entity.blockPosition()).is(Blocks.COBWEB)) {
            entity.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), new Vec3(0.5D, 0.25D, 0.5D));
        }
    }
}

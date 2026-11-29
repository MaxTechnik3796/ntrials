package cz.maxtechnik.ntrials.entity;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.init.basic.NTrialsModSounds;
import cz.maxtechnik.ntrials.init.other.NTrialsModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class BreezeEntity extends Monster {
    protected static final EntityDataAccessor<Boolean> DATA_IS_CHARGING =
            SynchedEntityData.defineId(BreezeEntity.class, EntityDataSerializers.BOOLEAN);

    protected int attackCooldown = 0;
    protected int jumpCooldown = 20;
    protected boolean inLongJump = false;

    public BreezeEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.setMaxUpStep(1.0F);
        this.setPathfindingMalus(BlockPathTypes.TRAPDOOR, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.LAVA, -1.0F);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_IS_CHARGING, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.63D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BreezeLongJumpGoal(this));
        this.goalSelector.addGoal(3, new BreezeShootGoal(this));
        this.goalSelector.addGoal(4, new BreezeSlideGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, BreezeEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    // --- Hooks for BreezeBossEntity ---

    protected int getAttackInterval() {
        return 40;
    }

    protected int getJumpCooldownTicks() {
        return 40 + this.random.nextInt(30);
    }

    protected double getIdealMinDistance() {
        return 4.0D;
    }

    protected double getIdealMaxDistance() {
        return 8.0D;
    }

    protected boolean shouldJumpOntoTarget() {
        return false;
    }

    protected void onJumpLanded() {
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            spawnClientWindParticles();
            return;
        }

        if (attackCooldown > 0) attackCooldown--;
        if (jumpCooldown > 0) jumpCooldown--;

        if (inLongJump && this.onGround()) {
            inLongJump = false;
            onJumpLanded();
        }
    }

    private void spawnClientWindParticles() {
        if (!this.onGround() || this.getDeltaMovement().horizontalDistanceSqr() > 0.01D) {
            if (this.random.nextFloat() < 0.25F) {
                double angle = this.random.nextDouble() * Math.PI * 2.0;
                double radius = 0.4 + this.random.nextDouble() * 0.4;
                this.level().addParticle(
                        NTrialsModParticles.SMALL_GUST.get(),
                        this.getX() + Math.cos(angle) * radius,
                        this.getY() + 0.2 + this.random.nextDouble() * 0.4,
                        this.getZ() + Math.sin(angle) * radius,
                        Math.cos(angle) * 0.04, 0.02, Math.sin(angle) * 0.04
                );
            }
        }
        if (this.entityData.get(DATA_IS_CHARGING) && this.random.nextFloat() < 0.35F) {
            this.level().addParticle(
                    NTrialsModParticles.GUST.get(),
                    this.getX() + (this.random.nextDouble() - 0.5) * 0.8,
                    this.getY() + 0.4,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.8,
                    0.0, 0.08, 0.0
            );
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, @NotNull DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Projectile projectile) {
            // Allow player-deflected Wind Charges to damage the Breeze (for Blowback advancement)
            if (projectile instanceof WindChargeProjectile wc && wc.isReflectedByPlayer()) {
                return super.hurt(source, amount);
            }
            if (projectile.getOwner() != this && !this.level().isClientSide) {
                deflectProjectile(projectile);
            }
            this.playSound(NTrialsModSounds.ENTITY_BREEZE_DEFLECT.get(), 1.0F, 1.0F);
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(@NotNull DamageSource source) {
        if (!this.level().isClientSide
                && source.getDirectEntity() instanceof WindChargeProjectile wc
                && wc.isReflectedByPlayer()
                && source.getEntity() instanceof ServerPlayer player) {
            NTrialsMod.adv(player, ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, "blowback"));
        }
        super.die(source);
    }

    private void deflectProjectile(Projectile projectile) {
        Entity shooter = projectile.getOwner();
        Vec3 reflectDir;
        if (shooter != null) {
            reflectDir = shooter.getEyePosition().subtract(projectile.position()).normalize();
        } else {
            reflectDir = projectile.getDeltaMovement().scale(-1.0).normalize();
        }
        double speed = Math.max(1.1, projectile.getDeltaMovement().length());
        projectile.setOwner(this);
        projectile.setDeltaMovement(reflectDir.scale(speed));
        projectile.hurtMarked = true;
    }

    protected void performRangedAttack(LivingEntity target) {
        shootWindChargeAt(target, 0.0F);
    }

    protected void shootWindChargeAt(LivingEntity target, float yawOffsetDegrees) {
        this.playSound(NTrialsModSounds.ENTITY_BREEZE_SHOOT.get(), 1.0F, 1.0F);
        WindChargeProjectile windCharge = new WindChargeProjectile(this.level(), this);
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333D) - windCharge.getY();
        double dz = target.getZ() - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);

        if (yawOffsetDegrees != 0.0F) {
            double rad = Math.toRadians(yawOffsetDegrees);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            double rdx = dx * cos - dz * sin;
            double rdz = dx * sin + dz * cos;
            dx = rdx;
            dz = rdz;
        }

        windCharge.shoot(dx, dy + horiz * 0.15D, dz, 1.6F, 1.0F);
        this.level().addFreshEntity(windCharge);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.level().dimensionType().hasCeiling()
                ? NTrialsModSounds.ENTITY_BREEZE_AMBIENT_CAVE.get()
                : NTrialsModSounds.ENTITY_BREEZE_AMBIENT.get();
    }

    @Override
    protected @NotNull SoundEvent getHurtSound(@NotNull DamageSource damageSource) {
        return NTrialsModSounds.ENTITY_BREEZE_HURT.get();
    }

    @Override
    protected @NotNull SoundEvent getDeathSound() {
        return NTrialsModSounds.ENTITY_BREEZE_DEATH.get();
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("AttackCooldown", this.attackCooldown);
        compound.putInt("JumpCooldown", this.jumpCooldown);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.attackCooldown = compound.getInt("AttackCooldown");
        this.jumpCooldown = compound.getInt("JumpCooldown");
    }
    static class BreezeShootGoal extends Goal {
        private static final int INHALE_TICKS = 10;
        private final BreezeEntity breeze;
        private int inhaleTimer = 0;

        BreezeShootGoal(BreezeEntity breeze) {
            this.breeze = breeze;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = breeze.getTarget();
            if (target == null || !target.isAlive() || breeze.attackCooldown > 0 || breeze.inLongJump) {
                return false;
            }
            double distSqr = breeze.distanceToSqr(target);
            return distSqr >= 4.0D && distSqr <= 576.0D && breeze.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = breeze.getTarget();
            return inhaleTimer > 0 && target != null && target.isAlive() && breeze.hasLineOfSight(target);
        }

        @Override
        public void start() {
            inhaleTimer = INHALE_TICKS;
            breeze.entityData.set(DATA_IS_CHARGING, true);
            breeze.playSound(NTrialsModSounds.ENTITY_BREEZE_INHALE.get(), 0.8F, 1.1F);
        }

        @Override
        public void tick() {
            LivingEntity target = breeze.getTarget();
            if (target == null) return;
            breeze.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--inhaleTimer <= 0) {
                breeze.performRangedAttack(target);
                breeze.attackCooldown = breeze.getAttackInterval();
                breeze.entityData.set(DATA_IS_CHARGING, false);
            }
        }

        @Override
        public void stop() {
            inhaleTimer = 0;
            breeze.entityData.set(DATA_IS_CHARGING, false);
        }
    }

    static class BreezeLongJumpGoal extends Goal {
        private static final int INHALE_TICKS = 10;
        private final BreezeEntity breeze;
        private int inhaleTimer = 0;
        @Nullable private Vec3 jumpTarget = null;

        BreezeLongJumpGoal(BreezeEntity breeze) {
            this.breeze = breeze;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (breeze.jumpCooldown > 0 || !breeze.onGround() || breeze.isInWater()) {
                return false;
            }
            LivingEntity target = breeze.getTarget();
            if (target == null || !target.isAlive()) return false;

            double distSqr = breeze.distanceToSqr(target);
            if (distSqr > 576.0D) return false;

            jumpTarget = findLandingSpot(target);
            return jumpTarget != null;
        }

        @Override
        public boolean canContinueToUse() {
            return inhaleTimer > 0 && jumpTarget != null && breeze.getTarget() != null;
        }

        @Override
        public void start() {
            inhaleTimer = INHALE_TICKS;
            breeze.getNavigation().stop();
            breeze.entityData.set(DATA_IS_CHARGING, true);
            breeze.playSound(NTrialsModSounds.ENTITY_BREEZE_INHALE.get(), 1.0F, 1.0F);
        }

        @Override
        public void tick() {
            LivingEntity target = breeze.getTarget();
            if (target != null) {
                breeze.getLookControl().setLookAt(target, 30.0F, 30.0F);
            }
            if (--inhaleTimer <= 0 && jumpTarget != null) {
                executeJump(jumpTarget);
                jumpTarget = null;
            }
        }

        @Override
        public void stop() {
            inhaleTimer = 0;
            jumpTarget = null;
            breeze.entityData.set(DATA_IS_CHARGING, false);
        }

        @Nullable
        private Vec3 findLandingSpot(LivingEntity target) {
            if (breeze.shouldJumpOntoTarget() && breeze.distanceToSqr(target) > 16.0D) {
                return target.position();
            }
            double minR = breeze.getIdealMinDistance();
            double maxR = breeze.getIdealMaxDistance() + 2.0D;
            for (int attempt = 0; attempt < 8; attempt++) {
                double angle = breeze.random.nextDouble() * Math.PI * 2.0;
                double radius = minR + breeze.random.nextDouble() * (maxR - minR);
                int x = Mth.floor(target.getX() + Math.cos(angle) * radius);
                int z = Mth.floor(target.getZ() + Math.sin(angle) * radius);
                int baseY = Mth.floor(target.getY());
                for (int dy = -2; dy <= 3; dy++) {
                    BlockPos candidate = new BlockPos(x, baseY + dy, z);
                    if (isSafeLanding(candidate)) {
                        Vec3 center = Vec3.atBottomCenterOf(candidate);
                        if (center.distanceToSqr(breeze.position()) >= 9.0D) {
                            return center;
                        }
                    }
                }
            }
            return null;
        }

        private boolean isSafeLanding(BlockPos pos) {
            Level level = breeze.level();
            return level.getBlockState(pos).isAir()
                    && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                    && level.getFluidState(pos).isEmpty();
        }

        private void executeJump(Vec3 dest) {
            breeze.playSound(NTrialsModSounds.ENTITY_BREEZE_JUMP.get(), 1.0F, 1.0F);
            Vec3 diff = dest.subtract(breeze.position());
            double horizDist = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
            Vec3 horizDir = horizDist > 1.0E-4 ? new Vec3(diff.x / horizDist, 0.0, diff.z / horizDist) : Vec3.ZERO;

            double horizSpeed = Mth.clamp(horizDist * 0.14D, 0.55D, 1.35D);
            double vertSpeed = Mth.clamp(0.62D + Math.max(0.0D, diff.y) * 0.12D, 0.62D, 0.98D);

            breeze.setDeltaMovement(horizDir.x * horizSpeed, vertSpeed, horizDir.z * horizSpeed);
            breeze.hasImpulse = true;
            breeze.inLongJump = true;
            breeze.jumpCooldown = breeze.getJumpCooldownTicks();
            breeze.entityData.set(DATA_IS_CHARGING, false);
        }
    }
    static class BreezeSlideGoal extends Goal {
        private final BreezeEntity breeze;
        private int repathTicks = 0;
        private int strafeDir = 1;

        BreezeSlideGoal(BreezeEntity breeze) {
            this.breeze = breeze;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = breeze.getTarget();
            return target != null && target.isAlive() && !breeze.inLongJump;
        }

        @Override
        public void start() {
            repathTicks = 0;
            strafeDir = breeze.random.nextBoolean() ? 1 : -1;
        }

        @Override
        public void tick() {
            LivingEntity target = breeze.getTarget();
            if (target == null) return;

            breeze.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--repathTicks > 0) return;
            repathTicks = 12 + breeze.random.nextInt(8);

            if (breeze.random.nextFloat() < 0.25F) {
                strafeDir = -strafeDir;
            }

            double dist = breeze.distanceTo(target);
            if (!breeze.hasLineOfSight(target) || dist > breeze.getIdealMaxDistance() + 4.0D) {
                breeze.getNavigation().moveTo(target, 1.0D);
                return;
            }

            Vec3 fromTarget = breeze.position().subtract(target.position());
            double currentAngle = Math.atan2(fromTarget.z, fromTarget.x);
            double nextAngle = currentAngle + strafeDir * (Math.PI / 3.0D);
            double desiredDist = Mth.clamp(dist, breeze.getIdealMinDistance(), breeze.getIdealMaxDistance());
            if (dist < breeze.getIdealMinDistance()) {
                desiredDist = breeze.getIdealMinDistance() + 1.5D;
            }

            double destX = target.getX() + Math.cos(nextAngle) * desiredDist;
            double destZ = target.getZ() + Math.sin(nextAngle) * desiredDist;
            breeze.getNavigation().moveTo(destX, target.getY(), destZ, 1.0D);
        }
    }
}
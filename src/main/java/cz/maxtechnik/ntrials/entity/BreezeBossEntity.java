package cz.maxtechnik.ntrials.entity;

import cz.maxtechnik.ntrials.init.other.NTrialsModEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class BreezeBossEntity extends BreezeEntity {
    private static final int MELEE_COOLDOWN = 20;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            this.getDisplayName(),
            BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.PROGRESS
    );

    private int meleeAttackCooldown = 0;
    private boolean phaseTwoTriggered = false;

    public BreezeBossEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 50;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.55D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7D);
    }

    @Override
    @SuppressWarnings("deprecation")
    public @Nullable SpawnGroupData finalizeSpawn(
            @NotNull ServerLevelAccessor level,
            @NotNull DifficultyInstance difficulty,
            @NotNull MobSpawnType reason,
            @Nullable SpawnGroupData spawnData,
            @Nullable CompoundTag dataTag
    ) {
        this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 999999, 0, false, false));
        this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 999999, 0, false, false));
        return super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
    }

    public boolean isPhaseTwo() {
        return phaseTwoTriggered || this.getHealth() <= this.getMaxHealth() * 0.5F;
    }

    @Override
    protected int getAttackInterval() {
        return isPhaseTwo() ? 22 : 30;
    }

    @Override
    protected int getJumpCooldownTicks() {
        return isPhaseTwo() ? 32 : 45;
    }

    @Override
    protected double getIdealMinDistance() {
        return 3.5D;
    }

    @Override
    protected double getIdealMaxDistance() {
        return 7.0D;
    }

    @Override
    protected boolean shouldJumpOntoTarget() {
        return isPhaseTwo();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        if (meleeAttackCooldown > 0) meleeAttackCooldown--;

        if (!phaseTwoTriggered && this.isAlive() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            triggerPhaseTwo();
        }

        // Melee slam when target gets close
        LivingEntity target = this.getTarget();
        if (target != null && meleeAttackCooldown <= 0
                && this.distanceToSqr(target) < 5.0D
                && this.hasLineOfSight(target)) {
            this.doHurtTarget(target);
            meleeAttackCooldown = MELEE_COOLDOWN;
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
    }

    private void triggerPhaseTwo() {
        phaseTwoTriggered = true;
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        this.bossEvent.setOverlay(BossEvent.BossBarOverlay.NOTCHED_10);

        if (this.level() instanceof ServerLevel serverLevel) {
            Vec3 center = this.position().add(0.0, 1.0, 0.0);
            WindBurstHelper.playWindSound(serverLevel, center, 1.4f, 0.8f);
            WindBurstHelper.spawnBurstParticles(serverLevel, center, 6.0, 12, 24);
            WindBurstHelper.applyKnockback(serverLevel, this, this, this, center, 6.0, 1.4, 0.7, 8.0f, false);

            // Summon 2 Breeze minions
            for (int i = 0; i < 2; i++) {
                BreezeEntity minion = NTrialsModEntityTypes.BREEZE.get().create(serverLevel);
                if (minion != null) {
                    double angle = i * Math.PI;
                    double sx = this.getX() + Math.cos(angle) * 2.5;
                    double sz = this.getZ() + Math.sin(angle) * 2.5;
                    minion.setPos(sx, this.getY() + 0.5, sz);
                    ForgeEventFactory.onFinalizeSpawn(minion, serverLevel, serverLevel.getCurrentDifficultyAt(minion.blockPosition()), MobSpawnType.REINFORCEMENT, null, null);
                    minion.setTarget(this.getTarget());
                    serverLevel.addFreshEntity(minion);
                }
            }
        }
    }

    @Override
    protected void performRangedAttack(LivingEntity target) {
        if (isPhaseTwo()) {
            shootWindChargeAt(target, -14.0F);
            shootWindChargeAt(target, 0.0F);
            shootWindChargeAt(target, 14.0F);
        } else {
            shootWindChargeAt(target, 0.0F);
        }
    }

    @Override
    protected void onJumpLanded() {
        if (!isPhaseTwo() || !(this.level() instanceof ServerLevel serverLevel)) return;
        Vec3 center = this.position();
        WindBurstHelper.playWindSound(serverLevel, center, 1.1f, 1.0f);
        WindBurstHelper.spawnBurstParticles(serverLevel, center, 4.5, 8, 14);
        WindBurstHelper.applyKnockback(serverLevel, this, this, this, center, 4.5, 1.1, 0.55, 6.0f, false);
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity target) {
        if (target instanceof LivingEntity livingTarget) {
            boolean hurt = livingTarget.hurt(this.damageSources().mobAttack(this), 12.0F);
            if (hurt) {
                Vec3 dir = livingTarget.position().subtract(this.position()).normalize();
                livingTarget.setDeltaMovement(livingTarget.getDeltaMovement().add(dir.x * 0.8, 0.35, dir.z * 0.8));
                livingTarget.hurtMarked = true;
                this.doEnchantDamageEffects(this, livingTarget);
            }
            return hurt;
        }
        return super.doHurtTarget(target);
    }

    @Override
    public void startSeenByPlayer(@NotNull ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(@NotNull ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("MeleeAttackCooldown", this.meleeAttackCooldown);
        compound.putBoolean("PhaseTwoTriggered", this.phaseTwoTriggered);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.meleeAttackCooldown = compound.getInt("MeleeAttackCooldown");
        this.phaseTwoTriggered = compound.getBoolean("PhaseTwoTriggered");
        if (this.phaseTwoTriggered) {
            this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
            this.bossEvent.setOverlay(BossEvent.BossBarOverlay.NOTCHED_10);
        }
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }
}

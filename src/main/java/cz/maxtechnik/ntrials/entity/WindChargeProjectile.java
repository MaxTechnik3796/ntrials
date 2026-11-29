package cz.maxtechnik.ntrials.entity;

import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import cz.maxtechnik.ntrials.init.other.NTrialsModEntityTypes;
import cz.maxtechnik.ntrials.init.other.NTrialsModParticles;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.NotNull;

public class WindChargeProjectile extends ThrowableItemProjectile {
    private static final int MAX_LIFETIME = 100;
    private int lifeTicks = 0;
    private boolean exploded = false;

    public WindChargeProjectile(EntityType<? extends WindChargeProjectile> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public WindChargeProjectile(Level level, LivingEntity shooter) {
        super(NTrialsModEntityTypes.WIND_CHARGE_PROJECTILE.get(), shooter, level);
        this.setNoGravity(true);
    }

    @Override
    protected @NotNull Item getDefaultItem() {
        return NTrialsModItems.WIND_CHARGE.get();
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        if (this.level().isClientSide) {
            this.level().addParticle(
                    NTrialsModParticles.SMALL_GUST.get(),
                    this.getX(), this.getY(), this.getZ(),
                    0.0, 0.0, 0.0
            );
            return;
        }

        if (lifeTicks >= MAX_LIFETIME || this.getDeltaMovement().lengthSqr() < 0.005) {
            explode();
            this.discard();
        }
    }

    @Override
    protected void onHit(@NotNull HitResult hitResult) {
        super.onHit(hitResult);
        if (!this.level().isClientSide) {
            explode();
            this.discard();
        }
    }

    private void explode() {
        if (exploded || !(this.level() instanceof ServerLevel serverLevel)) return;
        exploded = true;

        Vec3 center = this.position();
        Vec3 burstOrigin = center.subtract(0.0, 0.4, 0.0);
        Entity owner = this.getOwner();

        float damage = 0.0f;
        double radius = 3.5;
        if (owner instanceof BreezeBossEntity) {
            damage = 9.0f;
            radius = 4.0;
        } else if (owner instanceof BreezeEntity) {
            damage = 6.0f;
        }

        WindBurstHelper.playWindSound(serverLevel, center, 0.8f, 1.2f);
        WindBurstHelper.spawnBurstParticles(serverLevel, center, radius, 5, 10);
        WindBurstHelper.triggerBlockInteractions(serverLevel, center, 2);
        WindBurstHelper.applyKnockback(
                serverLevel, this, owner, null,
                burstOrigin, radius, 0.7, 0.7, damage, true
        );
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
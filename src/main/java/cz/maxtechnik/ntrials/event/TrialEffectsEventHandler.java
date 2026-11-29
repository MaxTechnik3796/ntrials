package cz.maxtechnik.ntrials.event;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.entity.WindBurstHelper;
import cz.maxtechnik.ntrials.init.other.NTrialsModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NTrialsMod.MODID)
public class TrialEffectsEventHandler {
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.hasEffect(NTrialsModMobEffects.INFESTED.get())) return;
        if (entity instanceof Silverfish) return;
        if (!(entity.level() instanceof ServerLevel serverLevel)) return;

        RandomSource random = serverLevel.random;
        if (random.nextFloat() < 0.1F) {
            int count = 1 + random.nextInt(2);
            for (int i = 0; i < count; i++) {
                Silverfish silverfish = EntityType.SILVERFISH.create(serverLevel);
                if (silverfish != null) {
                    silverfish.moveTo(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ(), random.nextFloat() * 360.0F, 0.0F);
                    double vx = (random.nextDouble() - 0.5) * 0.4;
                    double vz = (random.nextDouble() - 0.5) * 0.4;
                    silverfish.setDeltaMovement(vx, 0.25, vz);
                    serverLevel.addFreshEntity(silverfish);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !(entity.level() instanceof ServerLevel serverLevel)) return;

       if (entity.hasEffect(NTrialsModMobEffects.OOZING.get()) && !(entity instanceof Slime)) {
            int cramming = serverLevel.getGameRules().getInt(GameRules.RULE_MAX_ENTITY_CRAMMING);
            int nearbySlimes = serverLevel.getEntitiesOfClass(Slime.class, new AABB(entity.blockPosition()).inflate(2.0)).size();
            int toSpawn = cramming > 0 ? Math.min(2, Math.max(0, cramming - nearbySlimes)) : 2;
            for (int i = 0; i < toSpawn; i++) {
                Slime slime = EntityType.SLIME.create(serverLevel);
                if (slime != null) {
                    slime.setSize(2, true);
                    slime.moveTo(entity.getX(), entity.getY() + 0.5, entity.getZ(), serverLevel.random.nextFloat() * 360.0F, 0.0F);
                    serverLevel.addFreshEntity(slime);
                }
            }
        }

        if (entity.hasEffect(NTrialsModMobEffects.WEAVING.get())) {
            if (entity instanceof Player || serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
                BlockPos center = entity.blockPosition();
                RandomSource random = serverLevel.random;
                int targetCount = 2 + random.nextInt(2);
                int placed = 0;
                for (int attempt = 0; attempt < 12 && placed < targetCount; attempt++) {
                    BlockPos pos = center.offset(random.nextInt(3) - 1, random.nextInt(2), random.nextInt(3) - 1);
                    if (serverLevel.getBlockState(pos).isAir()) {
                        serverLevel.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
                        placed++;
                    }
                }
            }
        }

         if (entity.hasEffect(NTrialsModMobEffects.WIND_CHARGED.get())) {
            Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
            WindBurstHelper.playWindSound(serverLevel, center, 1.0f, 1.1f);
            WindBurstHelper.spawnBurstParticles(serverLevel, center, 3.5, 6, 12);
            WindBurstHelper.applyKnockback(serverLevel, entity, entity, entity, center, 3.5, 1.1, 0.65, 0.0f, true);
        }
    }
}

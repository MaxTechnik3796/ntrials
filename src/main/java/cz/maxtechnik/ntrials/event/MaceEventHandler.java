package cz.maxtechnik.ntrials.event;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.entity.WindBurstHelper;
import cz.maxtechnik.ntrials.init.basic.NTrialsModSounds;
import cz.maxtechnik.ntrials.init.other.NTrialsModEnchantments;
import cz.maxtechnik.ntrials.item.MaceItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NTrialsMod.MODID)
public class MaceEventHandler {
    private static final float MIN_FALL_DISTANCE = 1.5f;

    // Vanilla tiered smash damage: 4 HP/block (first 3), 2 HP/block (next 5), 1 HP/block after
    private static float calculateSmashDamage(float fallDistance) {
        if (fallDistance <= 3.0f) {
            return fallDistance * 4.0f;
        } else if (fallDistance <= 8.0f) {
            return 12.0f + (fallDistance - 3.0f) * 2.0f;
        } else {
            return 22.0f + (fallDistance - 8.0f);
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof Player player)) return;
        ItemStack heldItem = player.getMainHandItem();
        if (!(heldItem.getItem() instanceof MaceItem)) return;

        LivingEntity target = event.getEntity();
        float totalDamage = event.getAmount();

        int densityLevel = heldItem.getEnchantmentLevel(NTrialsModEnchantments.DENSITY.get());
        int breachLevel = heldItem.getEnchantmentLevel(NTrialsModEnchantments.BREACH.get());
        int windBurstLevel = heldItem.getEnchantmentLevel(NTrialsModEnchantments.WIND_BURST.get());

        // 1. Smash attack
        float fallDistance = player.fallDistance;
        if (fallDistance > MIN_FALL_DISTANCE && !player.isFallFlying()) {
            float bonusDamage = calculateSmashDamage(fallDistance);
            if (densityLevel > 0) {
                bonusDamage += (0.5f * densityLevel) * fallDistance;
            }
            totalDamage += bonusDamage;

            // Smash sound
            if (fallDistance > 5.0f) {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        NTrialsModSounds.MACE_SMASH_GROUND_HEAVY.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
            } else {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        NTrialsModSounds.MACE_SMASH_AIR.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            }

            if (player.level() instanceof ServerLevel serverLevel) {
                WindBurstHelper.applyKnockback(
                        serverLevel, player, player, player,
                        target.position(), 3.5, 1.1, 0.35, 0.0f, false
                );

                // Wind Burst enchantment
                if (windBurstLevel > 0) {
                    Vec3 center = player.position();
                    WindBurstHelper.playWindSound(serverLevel, center, 1.0f, 1.0f);
                    WindBurstHelper.spawnBurstParticles(serverLevel, center, 4.0, 6, 12);
                    Vec3 vel = player.getDeltaMovement();
                    double upward = 0.7 + (windBurstLevel * 0.35);
                    player.setDeltaMovement(vel.x, upward, vel.z);
                    player.hurtMarked = true;
                    WindBurstHelper.markWindLaunch(player);
                }
            }

            player.fallDistance = 0.0f;
        }

        // 2. Breach applies on every Mace hit
        if (breachLevel > 0) {
            float armor = target.getArmorValue();
            float toughness = (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            if (armor > 0.0f) {
                float reduction = Math.min(0.8f, (armor + toughness * 0.5f) / (armor + toughness * 0.5f + 20.0f));
                float bypass = Math.min(0.15f * breachLevel, 0.85f);
                float effectiveMultiplier = (1.0f - reduction * (1.0f - bypass)) / Math.max(0.1f, 1.0f - reduction);
                totalDamage *= effectiveMultiplier;
            }
        }

        event.setAmount(totalDamage);

        if (totalDamage >= 100.0f && player instanceof ServerPlayer sp) {
            NTrialsMod.adv(sp, ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, "overoverkill"));
        }
    }
}

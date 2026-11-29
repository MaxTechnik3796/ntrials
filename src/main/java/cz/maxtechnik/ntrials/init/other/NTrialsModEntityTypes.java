package cz.maxtechnik.ntrials.init.other;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.entity.BoggedEntity;
import cz.maxtechnik.ntrials.entity.BreezeBossEntity;
import cz.maxtechnik.ntrials.entity.BreezeEntity;
import cz.maxtechnik.ntrials.entity.WindChargeProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD)
public class NTrialsModEntityTypes {
    public static final DeferredRegister<EntityType<?>> REGISTRY = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, NTrialsMod.MODID);

    public static final RegistryObject<EntityType<BoggedEntity>> BOGGED = REGISTRY.register("bogged",
            () -> EntityType.Builder.of(BoggedEntity::new, MobCategory.MONSTER)
                    .setShouldReceiveVelocityUpdates(true)
                    .setTrackingRange(64)
                    .setUpdateInterval(3)
                    .sized(0.6f, 1.8f)
                    .build("bogged"));

    public static final RegistryObject<EntityType<WindChargeProjectile>> WIND_CHARGE_PROJECTILE = REGISTRY.register("wind_charge_projectile",
            () -> EntityType.Builder.<WindChargeProjectile>of(WindChargeProjectile::new, MobCategory.MISC)
                    .sized(0.3125F, 0.3125F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("wind_charge_projectile"));

    public static final RegistryObject<EntityType<BreezeEntity>> BREEZE = REGISTRY.register("breeze",
            () -> EntityType.Builder.of(BreezeEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .fireImmune()
                    .build("breeze"));

    public static final RegistryObject<EntityType<BreezeBossEntity>> BREEZE_BOSS = REGISTRY.register("breeze_boss",
            () -> EntityType.Builder.of(BreezeBossEntity::new, MobCategory.MONSTER)
                    .sized(1.5F, 3.5F)
                    .clientTrackingRange(8)
                    .fireImmune()
                    .build("breeze_boss"));

    @SubscribeEvent
    public static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(
                BOGGED.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE
        );
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BOGGED.get(), BoggedEntity.createAttributes().build());
        event.put(BREEZE.get(), BreezeEntity.createAttributes().build());
        event.put(BREEZE_BOSS.get(), BreezeBossEntity.createAttributes().build());
    }
}

package cz.maxtechnik.ntrials.block.entity;

import cz.maxtechnik.ntrials.block.TrialSpawnerBlock;
import cz.maxtechnik.ntrials.block.TrialSpawnerBlock.SpawnerType;
import cz.maxtechnik.ntrials.block.TrialSpawnerBlock.TrialSpawnerState;
import cz.maxtechnik.ntrials.block.trial.LootEjector;
import cz.maxtechnik.ntrials.block.trial.TrialLegacyNbtMigrator;
import cz.maxtechnik.ntrials.block.trial.TrialNbtHelper;
import cz.maxtechnik.ntrials.block.trial.TrialSpawnerParticles;
import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import cz.maxtechnik.ntrials.init.basic.NTrialsModSounds;
import cz.maxtechnik.ntrials.init.other.NTrialsModBlockEntities;
import cz.maxtechnik.ntrials.init.other.NTrialsModEntityTypes;
import cz.maxtechnik.ntrials.init.other.NTrialsModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class TrialSpawnerBlockEntity extends BlockEntity {
    private static final String DEFAULT_NORMAL_LOOT = "ntrials:chests/spawner";
    private static final String DEFAULT_OMINOUS_LOOT = "ntrials:chests/spawner_ominous";
    private static final String DEFAULT_BOSS_LOOT = "ntrials:chests/spawner_boss";
    private static final String DEFAULT_OMINOUS_EQUIPMENT = "ntrials:equipment/ominous";
    private static final int DEFAULT_COOLDOWN_TICKS = 36000;
    private static final int DEFAULT_LOOT_INITIAL_DELAY = 10;
    private static final int DEFAULT_LOOT_INTERVAL = 15;
    private static final int DEFAULT_LOOT_CLOSE_DELAY = 20;

    private static final List<java.util.function.Supplier<MobEffect>> OMINOUS_CLOUD_EFFECTS = List.of(
            () -> MobEffects.BLINDNESS,
            () -> MobEffects.POISON,
            () -> MobEffects.MOVEMENT_SLOWDOWN,
            () -> MobEffects.WEAKNESS,
            NTrialsModMobEffects.INFESTED,
            NTrialsModMobEffects.OOZING,
            NTrialsModMobEffects.WEAVING,
            NTrialsModMobEffects.WIND_CHARGED
    );

    @Nullable private EntityType<?> spawnEntity = null;
    private int mobsPerWaveOverride = -1;
    private int totalMobsOverride = -1;
    private int mobsPerPlayerOverride = -1;
    private int totalPerPlayerOverride = -1;
    private int cooldownTicksOverride = -1;
    private double detectionRangeOverride = -1.0;
    private int spawnRangeOverride = -1;
    private String lootTable = "";
    private String ominousLootTable = "";
    private String ominousEquipmentTable = "";
    @Nullable private Boolean requiresKeyOverride = null;
    private String keyItem = "";
    private String keyTag = "";
    private String rewardTag = "";
    private int bossHpOverride = -1;
    private float hpPerPlayerOverride = -1.0f;
    @Nullable private Boolean oncePerPlayerOverride = null;

    // Runtime state
    private final Set<UUID> spawnedEntities = new HashSet<>();
    private final Set<UUID> activePlayers = new HashSet<>();
    private final Set<UUID> rewardedPlayers = new HashSet<>();
    private final LootEjector lootEjector = new LootEjector();
    private boolean trialActive = false;
    private boolean playerDetected = false;
    private boolean resetOminousAfterCooldown = false;
    private int cooldown = 0;
    private int remainingMobs = 0;
    private int currentMobsPerWave = 3;
    private int startDelayTimer = -1;
    private int completeDelayTimer = -1;
    private int tickCount = 0;

    // Client-only animation state
    private transient int clientTickCount = 0;
    private transient boolean wasOminous = false;
    private transient TrialSpawnerState lastClientState = null;
    private transient float spin = 0.0f;
    private transient float oSpin = 0.0f;

    public TrialSpawnerBlockEntity(BlockPos pos, BlockState state) {
        super(NTrialsModBlockEntities.TRIAL_SPAWNER_BLOCK_ENTITY.get(), pos, state);
    }

    // --- Type & effective config accessors ---

    public SpawnerType getSpawnerType() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof TrialSpawnerBlock ? state.getValue(TrialSpawnerBlock.TYPE) : SpawnerType.NORMAL;
    }

    public boolean isBossType() {
        return getSpawnerType() == SpawnerType.BOSS;
    }

    public boolean isOminousBlock() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof TrialSpawnerBlock && state.getValue(TrialSpawnerBlock.OMINOUS);
    }

    @Nullable
    public EntityType<?> getEffectiveSpawnEntity() {
        if (spawnEntity != null) return spawnEntity;
        return isBossType() ? NTrialsModEntityTypes.BREEZE_BOSS.get() : null;
    }

    private boolean isBreeze() {
        return getEffectiveSpawnEntity() == NTrialsModEntityTypes.BREEZE.get();
    }

    private int getBaseMobsPerWave() {
        if (mobsPerWaveOverride > 0) return mobsPerWaveOverride;
        return (isBossType() || isBreeze()) ? 1 : 3;
    }

    private int getBaseTotalMobs() {
        if (totalMobsOverride > 0) return totalMobsOverride;
        if (isBossType()) return 1;
        return isBreeze() ? 3 : 6;
    }

    private int getMobsPerPlayer() {
        if (mobsPerPlayerOverride >= 0) return mobsPerPlayerOverride;
        return isBossType() ? 0 : 1;
    }

    private int getTotalPerPlayer() {
        if (totalPerPlayerOverride >= 0) return totalPerPlayerOverride;
        return isBossType() ? 0 : 2;
    }

    private int getCooldownTicks() {
        return cooldownTicksOverride > 0 ? cooldownTicksOverride : DEFAULT_COOLDOWN_TICKS;
    }

    private double getDetectionRange() {
        if (detectionRangeOverride > 0) return detectionRangeOverride;
        return isBossType() ? 8.0 : 14.0;
    }

    private int getSpawnRange() {
        return spawnRangeOverride > 0 ? spawnRangeOverride : 4;
    }

    public boolean isRequiresKey() {
        return requiresKeyOverride != null ? requiresKeyOverride : isBossType();
    }

    private Item getEffectiveKeyItem() {
        Item custom = TrialNbtHelper.parseItem(keyItem);
        return custom != null ? custom : NTrialsModItems.OMINOUS_TRIAL_KEY.get();
    }

    private int getBaseBossHp() {
        if (bossHpOverride >= 0) return bossHpOverride;
        return isBossType() ? 200 : 0;
    }

    private float getHpPerPlayer() {
        if (hpPerPlayerOverride > 0) return hpPerPlayerOverride;
        return isBossType() ? 1.5f : 1.0f;
    }

    private boolean isOncePerPlayer() {
        return oncePerPlayerOverride != null ? oncePerPlayerOverride : isBossType();
    }

    // --- Ticking ---

    public void tickServer(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            tickServer(serverLevel);
        }
    }

    private void tickServer(ServerLevel serverLevel) {
        tickCount++;

        if (cooldown > 0) {
            cooldown--;
            if (cooldown == 0 && resetOminousAfterCooldown) {
                setOminousBlockState(serverLevel, false);
                resetOminousAfterCooldown = false;
                setChanged();
            }
        }

        if (startDelayTimer > 0 && --startDelayTimer == 0) {
            spawnMobs(serverLevel, Math.min(currentMobsPerWave, Math.max(0, remainingMobs)));
        }

        if (completeDelayTimer > 0 && --completeDelayTimer == 0) {
            finishTrialAndEjectLoot(serverLevel);
        }

        if (lootEjector.isActive()) {
            boolean changed = lootEjector.tick(
                    serverLevel, worldPosition,
                    null,
                    NTrialsModSounds.BLOCK_TRIAL_SPAWNER_EJECT_ITEM.get(),
                    NTrialsModSounds.BLOCK_TRIAL_SPAWNER_CLOSE_SHUTTER.get(),
                    0.8, 0.15,
                    null,
                    () -> {
                        syncBlockState(serverLevel);
                        markAndSync();
                    }
            );
            if (changed) setChanged();
        }

        if (tickCount % 100 == 0 && getEffectiveSpawnEntity() != null && !trialActive && cooldown == 0) {
            boolean soul = isOminousBlock() || isBossType();
            serverLevel.playSound(null, worldPosition,
                    soul ? NTrialsModSounds.BLOCK_TRIAL_SPAWNER_AMBIENT_OMINOUS.get() : NTrialsModSounds.BLOCK_TRIAL_SPAWNER_AMBIENT.get(),
                    SoundSource.BLOCKS, soul ? 0.8f : 0.6f, 1.0f);
        }

        if (tickCount % 10 == 0) {
            if (trialActive) {
                manageActiveWave(serverLevel);
                syncBlockState(serverLevel);
            }
            if (tickCount % 20 == 0) {
                manageTrial(serverLevel);
            }
        }

        if (trialActive && isOminousBlock() && !isBossType() && tickCount % 600 == 0) {
            spawnOminousCloud(serverLevel);
        }
    }

    public void tickClient(Level level, BlockPos pos, BlockState state) {
        clientTickCount++;
        if (!(state.getBlock() instanceof TrialSpawnerBlock)) return;

        boolean ominous = state.getValue(TrialSpawnerBlock.OMINOUS);
        boolean soulFlame = ominous || state.getValue(TrialSpawnerBlock.TYPE) == SpawnerType.BOSS;
        TrialSpawnerState spawnerState = state.getValue(TrialSpawnerBlock.STATE);

        // Smooth state-dependent mob rotation speed
        oSpin = spin;
        float speed = switch (spawnerState) {
            case ACTIVE -> 16.0f;
            case EJECTING_REWARD -> 8.0f;
            case WAITING_FOR_PLAYERS -> 4.0f;
            case INACTIVE, COOLDOWN -> 0.0f;
        };
        spin = (spin + speed) % 360.0f;

        if (ominous && !wasOminous) {
            TrialSpawnerParticles.spawnClientBurst(level, pos, true, 20);
            wasOminous = true;
        } else if (!ominous) {
            wasOminous = false;
        }

        if (lastClientState != spawnerState
                && (spawnerState == TrialSpawnerState.WAITING_FOR_PLAYERS || spawnerState == TrialSpawnerState.ACTIVE)) {
            TrialSpawnerParticles.spawnClientBurst(level, pos, soulFlame, 15);
        }
        lastClientState = spawnerState;

        if ((spawnerState == TrialSpawnerState.WAITING_FOR_PLAYERS || spawnerState == TrialSpawnerState.ACTIVE)
                && clientTickCount % 10 == 0) {
            TrialSpawnerParticles.spawnClientAmbient(level, pos, soulFlame);
        }
    }

    // --- Core trial management ---

    private void manageTrial(ServerLevel serverLevel) {
        if (getEffectiveSpawnEntity() == null) {
            syncBlockState(serverLevel);
            return;
        }

        boolean redstoneDisabled = serverLevel.hasNeighborSignal(worldPosition);
        List<Player> detected = findEligiblePlayers(serverLevel, getDetectionRange(), true);

        if (!isRequiresKey() && !isBossType() && !redstoneDisabled) {
            boolean hasTrialOmen = false;
            for (Player player : detected) {
                MobEffectInstance badOmen = player.getEffect(MobEffects.BAD_OMEN);
                if (badOmen != null) {
                    int duration = 18000 * (badOmen.getAmplifier() + 1);
                    player.removeEffect(MobEffects.BAD_OMEN);
                    player.addEffect(new MobEffectInstance(NTrialsModMobEffects.TRIAL_OMEN.get(), duration, 0));
                }
                if (player.hasEffect(NTrialsModMobEffects.TRIAL_OMEN.get())) {
                    hasTrialOmen = true;
                }
            }
            if (hasTrialOmen) {
                if (!isOminousBlock()) {
                    setOminousBlockState(serverLevel, true);
                    serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_TRIAL_SPAWNER_OMINOUS_ACTIVATE.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                }
                if (cooldown > 0 && !resetOminousAfterCooldown) {
                    cooldown = 0;
                    setChanged();
                }
            }
        }

        if (cooldown > 0 || lootEjector.isActive() || completeDelayTimer > 0) {
            syncBlockState(serverLevel);
            return;
        }

        playerDetected = !detected.isEmpty();

        if (!trialActive) {
            if (!isRequiresKey() && playerDetected && !redstoneDisabled) {
                serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_TRIAL_SPAWNER_DETECT_PLAYER.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                startTrial(serverLevel, detected, 20);
            }
        } else if (!isRequiresKey()) {
            for (Player p : detected) {
                if (activePlayers.add(p.getUUID())) {
                    recalculateCounts();
                }
            }
        }

        syncBlockState(serverLevel);
    }

    private void startTrial(ServerLevel serverLevel, List<Player> initialPlayers, int delayTicks) {
        trialActive = true;
        spawnedEntities.clear();
        activePlayers.clear();
        for (Player p : initialPlayers) {
            activePlayers.add(p.getUUID());
        }
        recalculateCounts();
        remainingMobs = Math.max(1, getBaseTotalMobs() + Math.max(0, activePlayers.size() - 1) * getTotalPerPlayer());
        startDelayTimer = Math.max(1, delayTicks);
        setChanged();
        syncBlockState(serverLevel);
    }

    private void recalculateCounts() {
        int extraPlayers = Math.max(0, activePlayers.size() - 1);
        currentMobsPerWave = Math.max(1, getBaseMobsPerWave() + extraPlayers * getMobsPerPlayer());
    }

    private void manageActiveWave(ServerLevel serverLevel) {
        if (startDelayTimer > 0 || completeDelayTimer > 0) return;

        double keepAliveRange = Math.max(24.0, getDetectionRange() * 2.0);
        boolean anyPlayerNearby = hasAnyPlayerNearby(serverLevel, keepAliveRange);

        spawnedEntities.removeIf(uuid -> {
            Entity entity = serverLevel.getEntity(uuid);
            if (entity == null) {
                return anyPlayerNearby;
            }
            return !entity.isAlive();
        });

        int alive = spawnedEntities.size();
        if (alive == 0 && remainingMobs <= 0) {
            if (anyPlayerNearby) {
                completeDelayTimer = 10;
                setChanged();
            }
            return;
        }

        int needed = currentMobsPerWave - alive;
        if (needed > 0 && remainingMobs > 0) {
            spawnMobs(serverLevel, Math.min(needed, remainingMobs));
        }
    }

    private boolean hasAnyPlayerNearby(ServerLevel level, double range) {
        AABB box = new AABB(worldPosition).inflate(range);
        for (Player player : level.getEntitiesOfClass(Player.class, box)) {
            if (player.isAlive() && !player.isSpectator()) {
                return true;
            }
        }
        return false;
    }

    private void spawnMobs(ServerLevel serverLevel, int count) {
        EntityType<?> type = getEffectiveSpawnEntity();
        if (type == null || count <= 0) return;

        boolean ominous = isOminousBlock();
        boolean soulFlame = ominous || isBossType();
        serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_TRIAL_SPAWNER_SPAWN.get(), SoundSource.BLOCKS, 1.0f, 1.0f);

        int baseHp = getBaseBossHp();
        int playerCount = Math.max(1, activePlayers.size());
        int scaledHp = baseHp;
        if (baseHp > 0 && playerCount > 1) {
            for (int i = 1; i < playerCount; i++) {
                scaledHp = (int) (scaledHp * getHpPerPlayer());
            }
        }

        for (int i = 0; i < count; i++) {
            BlockPos spawnPos = findSpawnPosition(serverLevel);
            Entity entity = type.create(serverLevel);
            if (entity == null) continue;

            entity.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
            if (entity instanceof Mob mob) {
                mob.setPersistenceRequired();
                if (scaledHp > 0) {
                    AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
                    if (maxHealth != null) {
                        maxHealth.setBaseValue(scaledHp);
                        mob.setHealth(mob.getMaxHealth());
                    }
                }
                ForgeEventFactory.onFinalizeSpawn(mob, serverLevel, serverLevel.getCurrentDifficultyAt(spawnPos), MobSpawnType.SPAWNER, null, null);
                if (ominous && !isBossType()) {
                    equipOminousMob(serverLevel, mob);
                }
            }

            serverLevel.addFreshEntity(entity);
            spawnedEntities.add(entity.getUUID());
            remainingMobs = Math.max(0, remainingMobs - 1);
            TrialSpawnerParticles.sendServerBurst(serverLevel, worldPosition, soulFlame, 10);
        }
        setChanged();
    }

    private void finishTrialAndEjectLoot(ServerLevel serverLevel) {
        boolean ominous = isOminousBlock();
        if (ominous && !isBossType()) {
            resetOminousAfterCooldown = true;
        }

        String defaultPath = isBossType() ? DEFAULT_BOSS_LOOT : (ominous ? DEFAULT_OMINOUS_LOOT : DEFAULT_NORMAL_LOOT);
        String chosenPath = (ominous && !isBossType()) ? ominousLootTable : lootTable;
        LootTable table = TrialNbtHelper.resolveLootTable(serverLevel, chosenPath, defaultPath);

        LootParams params = new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .create(LootContextParamSets.CHEST);

        int rewardCount;
        if (isOncePerPlayer()) {
            int unrewarded = 0;
            for (UUID uuid : activePlayers) {
                if (!rewardedPlayers.contains(uuid)) {
                    unrewarded++;
                }
            }
            rewardCount = Math.max(1, unrewarded);
        } else {
            rewardCount = Math.max(1, activePlayers.size());
        }

        List<ItemStack> baseLoot = table.getRandomItems(params);
        List<ItemStack> allLoot = new ArrayList<>();
        for (int i = 0; i < rewardCount; i++) {
            for (ItemStack item : baseLoot) {
                if (!item.isEmpty()) {
                    allLoot.add(item.copy());
                }
            }
        }
        TrialNbtHelper.applyRewardTag(allLoot, rewardTag);

        if (isOncePerPlayer()) {
            rewardedPlayers.addAll(activePlayers);
        }

        trialActive = false;
        remainingMobs = 0;
        spawnedEntities.clear();
        activePlayers.clear();
        cooldown = getCooldownTicks();

        if (!allLoot.isEmpty()) {
            lootEjector.start(allLoot, DEFAULT_LOOT_INITIAL_DELAY, DEFAULT_LOOT_INTERVAL, DEFAULT_LOOT_CLOSE_DELAY);
            serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_TRIAL_SPAWNER_OPEN_SHUTTER.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_TRIAL_SPAWNER_SPAWN_ITEM_BEGIN.get(), SoundSource.BLOCKS, 0.8f, 1.0f);
        }

        syncBlockState(serverLevel);
        markAndSync();
    }

    // --- Interaction ---

    public InteractionResult tryUse(ServerLevel serverLevel, Player player, ItemStack heldItem) {
        if (heldItem.getItem() instanceof SpawnEggItem spawnEgg) {
            if (!player.getAbilities().instabuild) {
                player.displayClientMessage(Component.translatable("message.ntrials.spawner.creative_only"), true);
                serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_REJECT_REWARDED_PLAYER.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                return InteractionResult.FAIL;
            }
            EntityType<?> entityType = spawnEgg.getType(heldItem.getTag());
            setSpawnEntity(entityType);
            player.displayClientMessage(Component.translatable("message.ntrials.spawner.entity_set"), true);
            return InteractionResult.SUCCESS;
        }

        if (cooldown > 0) {
            if (isOncePerPlayer() && rewardedPlayers.contains(player.getUUID())) {
                player.displayClientMessage(Component.translatable("message.ntrials.spawner.cooldown_defeated", TrialNbtHelper.formatCooldown(cooldown)), true);
            } else {
                player.displayClientMessage(Component.translatable("message.ntrials.spawner.cooldown", TrialNbtHelper.formatCooldown(cooldown)), true);
            }
            return InteractionResult.SUCCESS;
        }

        if (isRequiresKey()) {
            if (isOncePerPlayer() && rewardedPlayers.contains(player.getUUID())) {
                player.displayClientMessage(Component.translatable("message.ntrials.spawner.already_defeated"), true);
                serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_REJECT_REWARDED_PLAYER.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                return InteractionResult.FAIL;
            }
            if (heldItem.getItem() != getEffectiveKeyItem()) {
                player.displayClientMessage(Component.translatable("message.ntrials.spawner.need_key", getEffectiveKeyItem().getDescription()), true);
                serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_INSERT_ITEM_FAIL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                return InteractionResult.FAIL;
            }
            if (TrialNbtHelper.isWrongKeyTag(heldItem, keyTag)) {
                player.displayClientMessage(Component.translatable("message.ntrials.spawner.wrong_key_tag"), true);
                serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_INSERT_ITEM_FAIL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                return InteractionResult.FAIL;
            }
            if (trialActive || (!playerDetected && !player.getAbilities().instabuild)) {
                return InteractionResult.FAIL;
            }

            List<Player> participants = findEligiblePlayers(serverLevel, Math.max(20.0, getDetectionRange() * 2.0), false);
            if (!participants.contains(player)) {
                participants.add(player);
            }
            startTrial(serverLevel, participants, 60);
            serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_TRIAL_SPAWNER_DETECT_PLAYER.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            TrialSpawnerParticles.sendServerBurst(serverLevel, worldPosition, true, 15);
            if (!player.getAbilities().instabuild) {
                heldItem.shrink(1);
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    // --- Helpers ---

    private void equipOminousMob(ServerLevel serverLevel, Mob mob) {
        AttributeInstance attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(attack.getBaseValue() * 1.25);
        }
        LootTable eqTable = TrialNbtHelper.resolveLootTable(serverLevel, ominousEquipmentTable, DEFAULT_OMINOUS_EQUIPMENT);
        LootParams params = new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, mob.position())
                .create(LootContextParamSets.CHEST);

        boolean holdsRanged = mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem;
        for (ItemStack item : eqTable.getRandomItems(params)) {
            if (item.isEmpty()) continue;
            if (item.getItem() instanceof ArmorItem armor) {
                EquipmentSlot slot = armor.getEquipmentSlot();
                if (mob.getItemBySlot(slot).isEmpty()) {
                    mob.setItemSlot(slot, item);
                    mob.setDropChance(slot, 0.0f);
                }
            } else if (!holdsRanged && mob.getMainHandItem().isEmpty()) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, item);
                mob.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            }
        }
    }

    private void spawnOminousCloud(ServerLevel serverLevel) {
        MobEffect effect = OMINOUS_CLOUD_EFFECTS.get(serverLevel.random.nextInt(OMINOUS_CLOUD_EFFECTS.size())).get();
        BlockPos effectPos = findValidAirPos(serverLevel, 10, 20);
        if (effectPos == null) return;
        AreaEffectCloud cloud = new AreaEffectCloud(EntityType.AREA_EFFECT_CLOUD, serverLevel);
        cloud.setPos(effectPos.getX() + 0.5, effectPos.getY() + 0.5, effectPos.getZ() + 0.5);
        cloud.setRadius(3.0f);
        cloud.setDuration(200);
        cloud.addEffect(new MobEffectInstance(effect, 200, 0));
        cloud.setParticle(ParticleTypes.ENTITY_EFFECT);
        serverLevel.addFreshEntity(cloud);
    }

    private List<Player> findEligiblePlayers(ServerLevel level, double range, boolean requireLos) {
        AABB box = new AABB(worldPosition).inflate(range);
        List<Player> result = new ArrayList<>();
        for (Player player : level.getEntitiesOfClass(Player.class, box)) {
            if (!TrialNbtHelper.isEligibleTrialPlayer(player)) continue;
            if (requireLos && !TrialNbtHelper.hasLineOfSight(level, worldPosition, player.getEyePosition())) continue;
            result.add(player);
        }
        return result;
    }

    private BlockPos findSpawnPosition(ServerLevel level) {
        BlockPos found = findValidAirPos(level, getSpawnRange(), 12);
        return found != null ? found : worldPosition.above();
    }

    @Nullable
    private BlockPos findValidAirPos(ServerLevel level, int radius, int attempts) {
        for (int i = 0; i < attempts; i++) {
            int dx = level.random.nextInt(radius * 2 + 1) - radius;
            int dz = level.random.nextInt(radius * 2 + 1) - radius;
            for (int dy = -1; dy <= 2; dy++) {
                BlockPos pos = worldPosition.offset(dx, dy, dz);
                if (level.getBlockState(pos).isAir()
                        && level.getBlockState(pos.above()).isAir()
                        && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        && TrialNbtHelper.hasLineOfSight(level, worldPosition, Vec3.atCenterOf(pos))) {
                    return pos;
                }
            }
        }
        return null;
    }

    private void setOminousBlockState(ServerLevel level, boolean ominous) {
        BlockState current = level.getBlockState(worldPosition);
        if (current.getBlock() instanceof TrialSpawnerBlock && current.getValue(TrialSpawnerBlock.OMINOUS) != ominous) {
            level.setBlock(worldPosition, current.setValue(TrialSpawnerBlock.OMINOUS, ominous), Block.UPDATE_ALL);
        }
    }

    private void syncBlockState(ServerLevel level) {
        BlockState current = level.getBlockState(worldPosition);
        if (!(current.getBlock() instanceof TrialSpawnerBlock)) return;
        TrialSpawnerState target = computeDesiredState();
        if (current.getValue(TrialSpawnerBlock.STATE) != target) {
            level.setBlock(worldPosition, current.setValue(TrialSpawnerBlock.STATE, target), Block.UPDATE_ALL);
        }
    }

    private TrialSpawnerState computeDesiredState() {
        if (completeDelayTimer > 0 || lootEjector.hasPending()) {
            return TrialSpawnerState.EJECTING_REWARD;
        }
        if (cooldown > 0) {
            return TrialSpawnerState.COOLDOWN;
        }
        if (trialActive) {
            return TrialSpawnerState.ACTIVE;
        }
        if (getEffectiveSpawnEntity() == null) {
            return TrialSpawnerState.INACTIVE;
        }
        if (isRequiresKey()) {
            return playerDetected ? TrialSpawnerState.WAITING_FOR_PLAYERS : TrialSpawnerState.INACTIVE;
        }
        return TrialSpawnerState.WAITING_FOR_PLAYERS;
    }

    // --- Public getters/setters & NBT ---

    public void setSpawnEntity(@Nullable EntityType<?> entityType) {
        this.spawnEntity = entityType;
        markAndSync();
    }

    public float getSpin(float partialTick) {
        return net.minecraft.util.Mth.rotLerp(partialTick, oSpin, spin);
    }

    public void applyPlacementNbt(CompoundTag tag) {
        CompoundTag migrated = TrialLegacyNbtMigrator.migrateSpawner(tag, getSpawnerType());
        loadConfigFields(migrated);
        markAndSync();
    }

    private void markAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    private void loadConfigFields(CompoundTag tag) {
        if (tag.contains("spawn_entity", Tag.TAG_STRING)) {
            this.spawnEntity = TrialNbtHelper.parseEntityType(tag.getString("spawn_entity"));
        }
        if (tag.contains("mobs_per_wave", Tag.TAG_INT)) this.mobsPerWaveOverride = tag.getInt("mobs_per_wave");
        if (tag.contains("total_mobs", Tag.TAG_INT)) this.totalMobsOverride = tag.getInt("total_mobs");
        if (tag.contains("mobs_per_player", Tag.TAG_INT)) this.mobsPerPlayerOverride = tag.getInt("mobs_per_player");
        if (tag.contains("total_per_player", Tag.TAG_INT)) this.totalPerPlayerOverride = tag.getInt("total_per_player");
        if (tag.contains("cooldown_ticks", Tag.TAG_INT)) this.cooldownTicksOverride = tag.getInt("cooldown_ticks");
        if (tag.contains("detection_range", Tag.TAG_DOUBLE)) this.detectionRangeOverride = tag.getDouble("detection_range");
        if (tag.contains("spawn_range", Tag.TAG_INT)) this.spawnRangeOverride = tag.getInt("spawn_range");
        if (tag.contains("loot_table", Tag.TAG_STRING)) this.lootTable = tag.getString("loot_table");
        if (tag.contains("ominous_loot_table", Tag.TAG_STRING)) this.ominousLootTable = tag.getString("ominous_loot_table");
        if (tag.contains("ominous_equipment", Tag.TAG_STRING)) this.ominousEquipmentTable = tag.getString("ominous_equipment");
        if (tag.contains("requires_key", Tag.TAG_BYTE)) this.requiresKeyOverride = tag.getBoolean("requires_key");
        if (tag.contains("key_item", Tag.TAG_STRING)) this.keyItem = tag.getString("key_item");
        if (tag.contains("key_tag", Tag.TAG_STRING)) this.keyTag = tag.getString("key_tag");
        if (tag.contains("reward_tag", Tag.TAG_STRING)) this.rewardTag = tag.getString("reward_tag");
        if (tag.contains("boss_hp", Tag.TAG_INT)) this.bossHpOverride = tag.getInt("boss_hp");
        if (tag.contains("hp_per_player", Tag.TAG_FLOAT)) this.hpPerPlayerOverride = tag.getFloat("hp_per_player");
        if (tag.contains("once_per_player", Tag.TAG_BYTE)) this.oncePerPlayerOverride = tag.getBoolean("once_per_player");
    }

    @Override
    public void load(@NotNull CompoundTag rawTag) {
        super.load(rawTag);
        CompoundTag tag = TrialLegacyNbtMigrator.migrateSpawner(rawTag, getSpawnerType());

        loadConfigFields(tag);

        this.trialActive = tag.getBoolean("trial_active");
        this.resetOminousAfterCooldown = tag.getBoolean("reset_ominous_after_cooldown");
        this.cooldown = Math.max(0, tag.getInt("cooldown"));
        this.remainingMobs = Math.max(0, tag.getInt("remaining_mobs"));
        this.currentMobsPerWave = tag.contains("current_mobs_per_wave", Tag.TAG_INT)
                ? Math.max(1, tag.getInt("current_mobs_per_wave")) : getBaseMobsPerWave();
        this.startDelayTimer = tag.contains("start_delay_timer", Tag.TAG_INT) ? tag.getInt("start_delay_timer") : -1;
        this.completeDelayTimer = tag.contains("complete_delay_timer", Tag.TAG_INT) ? tag.getInt("complete_delay_timer") : -1;

        this.spawnedEntities.clear();
        this.spawnedEntities.addAll(TrialNbtHelper.readUuidSet(tag, "spawned_entities"));
        this.activePlayers.clear();
        this.activePlayers.addAll(TrialNbtHelper.readUuidSet(tag, "active_players"));
        this.rewardedPlayers.clear();
        this.rewardedPlayers.addAll(TrialNbtHelper.readUuidSet(tag, "rewarded_players"));

        this.lootEjector.load(tag);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("format_version", TrialLegacyNbtMigrator.CURRENT_FORMAT_VERSION);

        if (spawnEntity != null) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(spawnEntity);
            if (key != null) tag.putString("spawn_entity", key.toString());
        }
        if (mobsPerWaveOverride > 0) tag.putInt("mobs_per_wave", mobsPerWaveOverride);
        if (totalMobsOverride > 0) tag.putInt("total_mobs", totalMobsOverride);
        if (mobsPerPlayerOverride >= 0) tag.putInt("mobs_per_player", mobsPerPlayerOverride);
        if (totalPerPlayerOverride >= 0) tag.putInt("total_per_player", totalPerPlayerOverride);
        if (cooldownTicksOverride > 0) tag.putInt("cooldown_ticks", cooldownTicksOverride);
        if (detectionRangeOverride > 0) tag.putDouble("detection_range", detectionRangeOverride);
        if (spawnRangeOverride > 0) tag.putInt("spawn_range", spawnRangeOverride);
        if (!lootTable.isEmpty()) tag.putString("loot_table", lootTable);
        if (!ominousLootTable.isEmpty()) tag.putString("ominous_loot_table", ominousLootTable);
        if (!ominousEquipmentTable.isEmpty()) tag.putString("ominous_equipment", ominousEquipmentTable);
        if (requiresKeyOverride != null) tag.putBoolean("requires_key", requiresKeyOverride);
        if (!keyItem.isEmpty()) tag.putString("key_item", keyItem);
        if (!keyTag.isEmpty()) tag.putString("key_tag", keyTag);
        if (!rewardTag.isEmpty()) tag.putString("reward_tag", rewardTag);
        if (bossHpOverride >= 0) tag.putInt("boss_hp", bossHpOverride);
        if (hpPerPlayerOverride > 0) tag.putFloat("hp_per_player", hpPerPlayerOverride);
        if (oncePerPlayerOverride != null) tag.putBoolean("once_per_player", oncePerPlayerOverride);

        tag.putBoolean("trial_active", trialActive);
        tag.putBoolean("reset_ominous_after_cooldown", resetOminousAfterCooldown);
        tag.putInt("cooldown", cooldown);
        tag.putInt("remaining_mobs", remainingMobs);
        tag.putInt("current_mobs_per_wave", currentMobsPerWave);
        tag.putInt("start_delay_timer", startDelayTimer);
        tag.putInt("complete_delay_timer", completeDelayTimer);

        TrialNbtHelper.writeUuidSet(tag, "spawned_entities", spawnedEntities);
        TrialNbtHelper.writeUuidSet(tag, "active_players", activePlayers);
        TrialNbtHelper.writeUuidSet(tag, "rewarded_players", rewardedPlayers);

        lootEjector.save(tag);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putInt("format_version", TrialLegacyNbtMigrator.CURRENT_FORMAT_VERSION);
        if (spawnEntity != null) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(spawnEntity);
            if (key != null) tag.putString("spawn_entity", key.toString());
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        if (tag.contains("spawn_entity", Tag.TAG_STRING)) {
            this.spawnEntity = TrialNbtHelper.parseEntityType(tag.getString("spawn_entity"));
        } else {
            this.spawnEntity = null;
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            handleUpdateTag(tag);
        }
    }
}

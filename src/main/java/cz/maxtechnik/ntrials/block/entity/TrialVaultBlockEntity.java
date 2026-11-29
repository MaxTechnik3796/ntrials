package cz.maxtechnik.ntrials.block.entity;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.block.TrialVaultBlock;
import cz.maxtechnik.ntrials.block.TrialVaultBlock.VaultState;
import cz.maxtechnik.ntrials.block.TrialVaultBlock.VaultType;
import cz.maxtechnik.ntrials.block.trial.LootEjector;
import cz.maxtechnik.ntrials.block.trial.TrialLegacyNbtMigrator;
import cz.maxtechnik.ntrials.block.trial.TrialNbtHelper;
import cz.maxtechnik.ntrials.block.trial.TrialSpawnerParticles;
import cz.maxtechnik.ntrials.init.basic.NTrialsModSounds;
import cz.maxtechnik.ntrials.init.other.NTrialsModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class TrialVaultBlockEntity extends BlockEntity {
    private static final int UNLOCKING_DURATION = 10;
    private static final int EJECT_INTERVAL = 20;
    private static final int CLOSE_DELAY = 20;
    private static final int DISPLAY_SWITCH_INTERVAL = 20;
    private static final double DEFAULT_DETECTION_RANGE = 4.0;

    // Configurable NBT fields
    private String vaultTag = "";
    private String lootTable = "";
    private String displayLootTable = "";
    private String keyItem = "";
    private double detectionRangeOverride = -1.0;

    // Runtime & persisted state
    private final Set<UUID> rewardedPlayers = new HashSet<>();
    private final LootEjector lootEjector = new LootEjector();
    private final List<ItemStack> displayItems = new ArrayList<>();

    // Client-only animation state
    private transient int clientDisplayIndex = 0;
    private transient int clientSwitchTick = 0;

    public TrialVaultBlockEntity(BlockPos pos, BlockState state) {
        super(NTrialsModBlockEntities.VAULT_BLOCK_ENTITY.get(), pos, state);
    }

    private double getDetectionRange() {
        return detectionRangeOverride > 0 ? detectionRangeOverride : DEFAULT_DETECTION_RANGE;
    }

    private Item getEffectiveKey(BlockState state) {
        Item custom = TrialNbtHelper.parseItem(keyItem);
        if (custom != null) return custom;
        return ((TrialVaultBlock) state.getBlock()).getDefaultKey(state);
    }

    public boolean hasPlayerOpened(UUID uuid) {
        return rewardedPlayers.contains(uuid);
    }

    public boolean hasDisplayItems() {
        return !displayItems.isEmpty();
    }

    public ItemStack getCurrentDisplayItem() {
        if (displayItems.isEmpty()) return ItemStack.EMPTY;
        return displayItems.get(Math.floorMod(clientDisplayIndex, displayItems.size()));
    }

    // --- Ticking ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, TrialVaultBlockEntity be) {
        if (level instanceof ServerLevel serverLevel) {
            be.tickServer(serverLevel, pos, state);
        }
    }

    public void tickClient(BlockState state) {
        VaultState vs = state.getValue(TrialVaultBlock.STATE);
        if ((vs == VaultState.ACTIVE || vs == VaultState.UNLOCKING) && !displayItems.isEmpty()) {
            if (++clientSwitchTick >= DISPLAY_SWITCH_INTERVAL) {
                clientSwitchTick = 0;
                clientDisplayIndex = (clientDisplayIndex + 1) % displayItems.size();
            }
        }
    }

    private void tickServer(ServerLevel serverLevel, BlockPos pos, BlockState state) {
        long time = serverLevel.getGameTime();
        VaultState vaultState = state.getValue(TrialVaultBlock.STATE);
        boolean soulFlame = state.getValue(TrialVaultBlock.TYPE) != VaultType.NORMAL;

        if (time % 10 == 0) {
            sendAmbientParticles(serverLevel, pos, ParticleTypes.SMOKE, 0.8);
        }

        if (vaultState == VaultState.ACTIVE) {
            if (time % 20 == 0) {
                sendAmbientParticles(serverLevel, pos, TrialSpawnerParticles.flameFor(soulFlame), 0.2);
            }
            if (displayItems.isEmpty()) {
                generateDisplayItems(serverLevel, pos, state);
            }
        } else if (vaultState == VaultState.INACTIVE && !displayItems.isEmpty()) {
            displayItems.clear();
            markAndSync();
        }

        if (lootEjector.isActive()) {
            boolean changed = lootEjector.tick(
                    serverLevel, pos,
                    NTrialsModSounds.BLOCK_VAULT_OPEN_SHUTTER.get(),
                    NTrialsModSounds.BLOCK_VAULT_EJECT_ITEM.get(),
                    NTrialsModSounds.BLOCK_VAULT_CLOSE_SHUTTER.get(),
                    0.0, 0.2,
                    () -> {
                        BlockState cur = serverLevel.getBlockState(pos);
                        if (cur.getBlock() instanceof TrialVaultBlock) {
                            serverLevel.setBlock(pos, cur.setValue(TrialVaultBlock.STATE, VaultState.EJECTING), Block.UPDATE_ALL);
                        }
                    },
                    () -> {
                        BlockState cur = serverLevel.getBlockState(pos);
                        if (cur.getBlock() instanceof TrialVaultBlock) {
                            serverLevel.setBlock(pos, cur.setValue(TrialVaultBlock.STATE, VaultState.INACTIVE), Block.UPDATE_ALL);
                        }
                        markAndSync();
                    }
            );
            if (changed) setChanged();
        } else if (time % 10 == 0) {
            checkNearbyPlayers(serverLevel, pos, state);
        }
    }

    // --- Interaction ---

    public InteractionResult tryUnlock(ServerLevel serverLevel, BlockState state, Player player, ItemStack heldItem) {
        if (hasPlayerOpened(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.ntrials.vault.already_opened"), true);
            serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_REJECT_REWARDED_PLAYER.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.FAIL;
        }

        if (state.getValue(TrialVaultBlock.STATE) != VaultState.ACTIVE || heldItem.getItem() != getEffectiveKey(state)) {
            serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_INSERT_ITEM_FAIL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.PASS;
        }

        if (TrialNbtHelper.isWrongKeyTag(heldItem, vaultTag)) {
            serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_INSERT_ITEM_FAIL.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.PASS;
        }

        rewardedPlayers.add(player.getUUID());
        String defaultLoot = ((TrialVaultBlock) state.getBlock()).getDefaultLootTable(state);
        LootTable table = TrialNbtHelper.resolveLootTable(serverLevel, lootTable, defaultLoot);
        LootParams params = new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.CHEST);

        serverLevel.setBlock(worldPosition, state.setValue(TrialVaultBlock.STATE, VaultState.UNLOCKING), Block.UPDATE_ALL);
        lootEjector.start(table.getRandomItems(params), UNLOCKING_DURATION, EJECT_INTERVAL, CLOSE_DELAY);

        if (player instanceof ServerPlayer serverPlayer) {
            String adv = switch (state.getValue(TrialVaultBlock.TYPE)) {
                case NORMAL -> "vault";
                case OMINOUS -> "vault_ominous";
                case BOSS -> "vault_boss";
            };
            NTrialsMod.adv(serverPlayer, ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, adv));
        }

        serverLevel.playSound(null, worldPosition, NTrialsModSounds.BLOCK_VAULT_INSERT_ITEM.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
        if (!player.getAbilities().instabuild) {
            heldItem.shrink(1);
        }
        setChanged();
        return InteractionResult.SUCCESS;
    }

    // --- Detection & display items ---

    private void checkNearbyPlayers(ServerLevel serverLevel, BlockPos pos, BlockState state) {
        VaultState current = state.getValue(TrialVaultBlock.STATE);
        double range = current == VaultState.ACTIVE ? getDetectionRange() + 0.5 : getDetectionRange();
        boolean hasUnopened = findNearestUnopenedPlayer(serverLevel, pos, range) != null;
        VaultState target = hasUnopened ? VaultState.ACTIVE : VaultState.INACTIVE;

        if (current != target) {
            BlockState newState = state.setValue(TrialVaultBlock.STATE, target);
            serverLevel.setBlock(pos, newState, Block.UPDATE_ALL);
            serverLevel.playSound(null, pos,
                    target == VaultState.ACTIVE
                            ? NTrialsModSounds.BLOCK_VAULT_ACTIVATE.get()
                            : NTrialsModSounds.BLOCK_VAULT_DEACTIVATE.get(),
                    SoundSource.BLOCKS, 1.0f, 1.0f);
        }
    }

    @Nullable
    private Player findNearestUnopenedPlayer(ServerLevel level, BlockPos pos, double range) {
        AABB box = new AABB(pos).inflate(range);
        Player nearest = null;
        double nearestDistSqr = range * range;
        Vec3 center = Vec3.atCenterOf(pos);
        for (Player player : level.getEntitiesOfClass(Player.class, box)) {
            if (player.isSpectator() || !player.isAlive() || hasPlayerOpened(player.getUUID())) continue;
            double distSqr = player.position().distanceToSqr(center);
            if (distSqr <= nearestDistSqr && TrialNbtHelper.hasLineOfSight(level, pos, player.getEyePosition())) {
                nearestDistSqr = distSqr;
                nearest = player;
            }
        }
        return nearest;
    }

    private void generateDisplayItems(ServerLevel level, BlockPos pos, BlockState state) {
        String defaultLoot = ((TrialVaultBlock) state.getBlock()).getDefaultLootTable(state);
        String source = !displayLootTable.isEmpty() ? displayLootTable : lootTable;
        LootTable table = TrialNbtHelper.resolveLootTable(level, source, defaultLoot);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        displayItems.clear();
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) displayItems.add(stack);
        }
        markAndSync();
    }

    private static void sendAmbientParticles(ServerLevel level, BlockPos pos, ParticleOptions particle, double yOffset) {
        level.sendParticles(particle, pos.getX() + 0.5, pos.getY() + yOffset, pos.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0.02);
    }

    // --- NBT & Sync ---

    public void applyPlacementNbt(CompoundTag tag) {
        CompoundTag migrated = TrialLegacyNbtMigrator.migrateVault(tag);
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
        if (tag.contains("vault_tag", Tag.TAG_STRING)) this.vaultTag = tag.getString("vault_tag");
        if (tag.contains("loot_table", Tag.TAG_STRING)) this.lootTable = tag.getString("loot_table");
        if (tag.contains("display_loot_table", Tag.TAG_STRING)) this.displayLootTable = tag.getString("display_loot_table");
        if (tag.contains("key_item", Tag.TAG_STRING)) this.keyItem = tag.getString("key_item");
        if (tag.contains("detection_range", Tag.TAG_DOUBLE)) this.detectionRangeOverride = tag.getDouble("detection_range");
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("format_version", TrialLegacyNbtMigrator.CURRENT_FORMAT_VERSION);
        if (!vaultTag.isEmpty()) tag.putString("vault_tag", vaultTag);
        if (!lootTable.isEmpty()) tag.putString("loot_table", lootTable);
        if (!displayLootTable.isEmpty()) tag.putString("display_loot_table", displayLootTable);
        if (!keyItem.isEmpty()) tag.putString("key_item", keyItem);
        if (detectionRangeOverride > 0) tag.putDouble("detection_range", detectionRangeOverride);

        TrialNbtHelper.writeUuidSet(tag, "rewarded_players", rewardedPlayers);
        saveDisplayItems(tag);
        lootEjector.save(tag);
    }

    @Override
    public void load(@NotNull CompoundTag rawTag) {
        super.load(rawTag);
        CompoundTag tag = TrialLegacyNbtMigrator.migrateVault(rawTag);
        loadConfigFields(tag);

        rewardedPlayers.clear();
        rewardedPlayers.addAll(TrialNbtHelper.readUuidSet(tag, "rewarded_players"));
        loadDisplayItems(tag);
        lootEjector.load(tag);
    }

    private void saveDisplayItems(CompoundTag tag) {
        ListTag list = new ListTag();
        for (ItemStack stack : displayItems) {
            CompoundTag itemTag = new CompoundTag();
            stack.save(itemTag);
            list.add(itemTag);
        }
        tag.put("display_items", list);
    }

    private void loadDisplayItems(CompoundTag tag) {
        displayItems.clear();
        ListTag list = tag.getList("display_items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = ItemStack.of(list.getCompound(i));
            if (!stack.isEmpty()) displayItems.add(stack);
        }
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveDisplayItems(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        loadDisplayItems(tag);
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

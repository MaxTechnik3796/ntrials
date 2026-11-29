package cz.maxtechnik.ntrials.block.trial;

import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class TrialNbtHelper {
    private TrialNbtHelper() {}

    @Nullable
    public static EntityType<?> parseEntityType(@Nullable String id) {
        if (id == null || id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null ? ForgeRegistries.ENTITY_TYPES.getValue(rl) : null;
    }

    @Nullable
    public static Item parseItem(@Nullable String id) {
        if (id == null || id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null ? ForgeRegistries.ITEMS.getValue(rl) : null;
    }

    public static LootTable resolveLootTable(ServerLevel level, @Nullable String path, String fallbackPath) {
        if (path != null && !path.isEmpty()) {
            ResourceLocation rl = ResourceLocation.tryParse(path);
            if (rl != null) {
                LootTable table = level.getServer().getLootData().getLootTable(rl);
                if (table != LootTable.EMPTY) return table;
            }
        }
        ResourceLocation fallback = ResourceLocation.tryParse(fallbackPath);
        if (fallback == null) return LootTable.EMPTY;
        return level.getServer().getLootData().getLootTable(fallback);
    }

    public static boolean isWrongKeyTag(ItemStack keyStack, @Nullable String requiredTag) {
        String keyTag = "";
        CompoundTag nbt = keyStack.getTag();
        if (nbt != null && nbt.contains("vault_tag", Tag.TAG_STRING)) {
            keyTag = nbt.getString("vault_tag");
        }
        if (requiredTag == null || requiredTag.isEmpty()) {
            return !keyTag.isEmpty();
        }
        return !requiredTag.equals(keyTag);
    }

    public static void applyRewardTag(List<ItemStack> items, @Nullable String rewardTag) {
        if (rewardTag == null || rewardTag.isEmpty()) return;
        for (ItemStack stack : items) {
            if (isTrialKey(stack)) {
                stack.getOrCreateTag().putString("vault_tag", rewardTag);
            }
        }
    }

    public static boolean isTrialKey(ItemStack stack) {
        Item item = stack.getItem();
        return item == NTrialsModItems.TRIAL_KEY.get()
                || item == NTrialsModItems.OMINOUS_TRIAL_KEY.get()
                || item == NTrialsModItems.BOSS_TRIAL_KEY.get();
    }

    public static boolean isEligibleTrialPlayer(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    public static boolean hasLineOfSight(Level level, BlockPos origin, Vec3 target) {
        Vec3 end = Vec3.atCenterOf(origin);
        BlockHitResult hit = level.clip(new ClipContext(
                target,
                end,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                null
        ));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(origin);
    }

    public static Set<UUID> readUuidSet(CompoundTag tag, String key) {
        Set<UUID> result = new HashSet<>();
        if (!tag.contains(key, Tag.TAG_LIST)) return result;
        ListTag list = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                result.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {}
        }
        return result;
    }

    public static void writeUuidSet(CompoundTag tag, String key, Set<UUID> uuids) {
        ListTag list = new ListTag();
        for (UUID uuid : uuids) {
            list.add(StringTag.valueOf(uuid.toString()));
        }
        tag.put(key, list);
    }

    public static String formatCooldown(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}

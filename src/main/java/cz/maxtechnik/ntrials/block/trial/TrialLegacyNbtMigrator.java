package cz.maxtechnik.ntrials.block.trial;

import cz.maxtechnik.ntrials.block.TrialSpawnerBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class TrialLegacyNbtMigrator {
    public static final int CURRENT_FORMAT_VERSION = 2;

    private TrialLegacyNbtMigrator() {}

    public static CompoundTag migrateSpawner(CompoundTag tag, TrialSpawnerBlock.SpawnerType type) {
        if (tag.getInt("format_version") >= CURRENT_FORMAT_VERSION) {
            return tag;
        }
        if (!tag.contains("SpawnEntity") && !tag.contains("BossMobType")) {
            return tag;
        }

        CompoundTag out = new CompoundTag();
        out.putInt("format_version", CURRENT_FORMAT_VERSION);

        String entityKey = type == TrialSpawnerBlock.SpawnerType.BOSS ? "BossMobType" : "SpawnEntity";
        if (tag.contains(entityKey, Tag.TAG_STRING)) {
            String entityId = tag.getString(entityKey);
            if (!entityId.isEmpty()) {
                out.putString("spawn_entity", entityId);
            }
        }
        return out;
    }

    public static CompoundTag migrateVault(CompoundTag tag) {
        if (tag.getInt("format_version") >= CURRENT_FORMAT_VERSION) {
            return tag;
        }
        if (!tag.contains("PlayersWhoOpened")) {
            return tag;
        }

        CompoundTag out = new CompoundTag();
        out.putInt("format_version", CURRENT_FORMAT_VERSION);
        out.put("rewarded_players", tag.getList("PlayersWhoOpened", Tag.TAG_STRING).copy());
        return out;
    }
}

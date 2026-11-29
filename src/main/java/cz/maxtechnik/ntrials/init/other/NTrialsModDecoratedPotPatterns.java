package cz.maxtechnik.ntrials.init.other;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

public final class NTrialsModDecoratedPotPatterns {
    public static final DeferredRegister<String> REGISTRY =
            DeferredRegister.create(Registries.DECORATED_POT_PATTERNS, NTrialsMod.MODID);

    public static final ResourceKey<String> FLOW = createKey("flow_pottery_pattern");
    public static final ResourceKey<String> GUSTER = createKey("guster_pottery_pattern");
    public static final ResourceKey<String> SCRAPE = createKey("scrape_pottery_pattern");

    static {
        REGISTRY.register("flow_pottery_pattern", () -> "flow_pottery_pattern");
        REGISTRY.register("guster_pottery_pattern", () -> "guster_pottery_pattern");
        REGISTRY.register("scrape_pottery_pattern", () -> "scrape_pottery_pattern");
    }

    private NTrialsModDecoratedPotPatterns() {}

    private static ResourceKey<String> createKey(String path) {
        return ResourceKey.create(Registries.DECORATED_POT_PATTERNS, ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, path));
    }

    @Nullable
    public static ResourceKey<String> getKeyForItem(Item item) {
        if (item == NTrialsModItems.FLOW_POTTERY_SHERD.get()) return FLOW;
        if (item == NTrialsModItems.GUSTER_POTTERY_SHERD.get()) return GUSTER;
        if (item == NTrialsModItems.SCRAPE_POTTERY_SHERD.get()) return SCRAPE;
        return null;
    }

    @Nullable
    public static ResourceLocation getSpriteLocation(ResourceKey<String> key) {
        if (FLOW.equals(key)) return ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, "entity/decorated_pot/flow_pottery_pattern");
        if (GUSTER.equals(key)) return ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, "entity/decorated_pot/guster_pottery_pattern");
        if (SCRAPE.equals(key)) return ResourceLocation.fromNamespaceAndPath(NTrialsMod.MODID, "entity/decorated_pot/scrape_pottery_pattern");
        return null;
    }
}

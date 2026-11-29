package cz.maxtechnik.ntrials.init.other;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.crafting.StrictNBTIngredient;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class NTrialsModPotions {
    public static final DeferredRegister<Potion> REGISTER = DeferredRegister.create(ForgeRegistries.POTIONS, NTrialsMod.MODID);

    // Base potions (3:00 = 3600 ticks, Vanilla 1.21 duration)
    public static final RegistryObject<Potion> INFESTED = REGISTER.register("infested",
            () -> new Potion("infested", new MobEffectInstance(NTrialsModMobEffects.INFESTED.get(), 3600)));
    public static final RegistryObject<Potion> OOZING = REGISTER.register("oozing",
            () -> new Potion("oozing", new MobEffectInstance(NTrialsModMobEffects.OOZING.get(), 3600)));
    public static final RegistryObject<Potion> WEAVING = REGISTER.register("weaving",
            () -> new Potion("weaving", new MobEffectInstance(NTrialsModMobEffects.WEAVING.get(), 3600)));
    public static final RegistryObject<Potion> WIND_CHARGED = REGISTER.register("wind_charged",
            () -> new Potion("wind_charged", new MobEffectInstance(NTrialsModMobEffects.WIND_CHARGED.get(), 3600)));

    // Redstone-extended potions (8:00 = 9600 ticks) — Splash, Lingering & Tipped Arrows work automatically
    public static final RegistryObject<Potion> LONG_INFESTED = REGISTER.register("long_infested",
            () -> new Potion("infested", new MobEffectInstance(NTrialsModMobEffects.INFESTED.get(), 9600)));
    public static final RegistryObject<Potion> LONG_OOZING = REGISTER.register("long_oozing",
            () -> new Potion("oozing", new MobEffectInstance(NTrialsModMobEffects.OOZING.get(), 9600)));
    public static final RegistryObject<Potion> LONG_WEAVING = REGISTER.register("long_weaving",
            () -> new Potion("weaving", new MobEffectInstance(NTrialsModMobEffects.WEAVING.get(), 9600)));
    public static final RegistryObject<Potion> LONG_WIND_CHARGED = REGISTER.register("long_wind_charged",
            () -> new Potion("wind_charged", new MobEffectInstance(NTrialsModMobEffects.WIND_CHARGED.get(), 9600)));

    public static void setupBrewingRecipes() {
        registerPair(Items.STONE, INFESTED.get(), LONG_INFESTED.get());
        registerPair(Items.SLIME_BLOCK, OOZING.get(), LONG_OOZING.get());
        registerPair(Blocks.COBWEB.asItem(), WEAVING.get(), LONG_WEAVING.get());
        registerPair(NTrialsModItems.BREEZE_ROD.get(), WIND_CHARGED.get(), LONG_WIND_CHARGED.get());
    }

    private static void registerPair(Item ingredient, Potion base, Potion extended) {
        // Awkward + ingredient -> Base (works for normal, splash & lingering containers)
        for (Item container : new Item[]{Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION}) {
            ItemStack awkward = PotionUtils.setPotion(new ItemStack(container), Potions.AWKWARD);
            ItemStack baseStack = PotionUtils.setPotion(new ItemStack(container), base);
            ItemStack longStack = PotionUtils.setPotion(new ItemStack(container), extended);

            BrewingRecipeRegistry.addRecipe(StrictNBTIngredient.of(awkward), Ingredient.of(ingredient), baseStack);
            BrewingRecipeRegistry.addRecipe(StrictNBTIngredient.of(baseStack), Ingredient.of(Items.REDSTONE), longStack);
        }
    }
}

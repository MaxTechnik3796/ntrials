package cz.maxtechnik.ntrials.item;

import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import cz.maxtechnik.ntrials.init.other.NTrialsModEnchantments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.NotNull;

public class MaceItem extends SwordItem {
    public static final EnchantmentCategory MACE = EnchantmentCategory.create("mace", item -> item instanceof MaceItem);

    public MaceItem() {
        super(Tiers.IRON, 3, -3.4F, new Properties().durability(500));
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return enchantment == NTrialsModEnchantments.DENSITY.get()
                || enchantment == NTrialsModEnchantments.BREACH.get()
                || enchantment == NTrialsModEnchantments.WIND_BURST.get()
                || enchantment == Enchantments.UNBREAKING
                || enchantment == Enchantments.MENDING
                || enchantment == Enchantments.VANISHING_CURSE
                || enchantment == Enchantments.FIRE_ASPECT
                || enchantment == Enchantments.BANE_OF_ARTHROPODS
                || enchantment == Enchantments.SMITE;
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public boolean isValidRepairItem(@NotNull ItemStack toRepair, @NotNull ItemStack repair) {
        return repair.is(NTrialsModItems.BREEZE_ROD.get());
    }
}

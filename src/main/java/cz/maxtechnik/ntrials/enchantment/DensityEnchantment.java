package cz.maxtechnik.ntrials.enchantment;

import cz.maxtechnik.ntrials.init.other.NTrialsModEnchantments;
import cz.maxtechnik.ntrials.item.MaceItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.DamageEnchantment;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.NotNull;

public class DensityEnchantment extends Enchantment {
    public DensityEnchantment() {
        super(Rarity.UNCOMMON, MaceItem.MACE, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
    }

    @Override
    public boolean canEnchant(@NotNull ItemStack stack) {
        return stack.getItem() instanceof MaceItem;
    }

    @Override
    public int getMinCost(int level) {
        return 5 + (level - 1) * 8;
    }

    @Override
    public int getMaxCost(int level) {
        return this.getMinCost(level) + 50;
    }

    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    protected boolean checkCompatibility(@NotNull Enchantment other) {
        return super.checkCompatibility(other)
                && other != NTrialsModEnchantments.BREACH.get()
                && !(other instanceof DamageEnchantment);
    }
}

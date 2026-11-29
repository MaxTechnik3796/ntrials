package cz.maxtechnik.ntrials.item;

import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class OminousBottleItem extends Item {
    public static final String TAG_AMPLIFIER = "ominous_bottle_amplifier";
    public static final int MAX_AMPLIFIER = 4; // Levels I (0) to V (4)
    private static final int EFFECT_DURATION = 120000; // 1:40:00

    public OminousBottleItem() {
        super(new Properties()
                .stacksTo(16)
                .rarity(Rarity.UNCOMMON)
                .food(new FoodProperties.Builder().nutrition(0).saturationMod(0).alwaysEat().build()));
    }

    public static int getAmplifier(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_AMPLIFIER)) {
            return Mth.clamp(tag.getInt(TAG_AMPLIFIER), 0, MAX_AMPLIFIER);
        }
        return 0;
    }

    public static ItemStack createWithAmplifier(int amplifier) {
        ItemStack stack = new ItemStack(NTrialsModItems.OMINOUS_BOTTLE.get());
        int clamped = Mth.clamp(amplifier, 0, MAX_AMPLIFIER);
        if (clamped > 0) {
            stack.getOrCreateTag().putInt(TAG_AMPLIFIER, clamped);
        }
        return stack;
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, Level level, @NotNull List<Component> list, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, level, list, flag);
        int amp = getAmplifier(stack);
        MutableComponent line = Component.translatable("effect.minecraft.bad_omen");
        if (amp > 0) {
            line = line.append(CommonComponents.SPACE).append(Component.translatable("potion.potency." + amp));
        }
        line = line.append(CommonComponents.SPACE).append(Component.literal("(1:40:00)"));
        list.add(line.withStyle(ChatFormatting.BLUE));
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        int amp = getAmplifier(stack);
        super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            MobEffectInstance existing = entity.getEffect(MobEffects.BAD_OMEN);
            int finalAmp = existing != null ? Math.max(amp, existing.getAmplifier()) : amp;
            entity.addEffect(new MobEffectInstance(MobEffects.BAD_OMEN, EFFECT_DURATION, Math.min(finalAmp, MAX_AMPLIFIER)));
        }

        ItemStack glassBottle = new ItemStack(Items.GLASS_BOTTLE);
        if (stack.isEmpty()) {
            return glassBottle;
        }
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            if (!player.getInventory().add(glassBottle)) {
                player.drop(glassBottle, false);
            }
        }
        return stack;
    }
}

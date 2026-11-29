package cz.maxtechnik.ntrials.init.other;

import cz.maxtechnik.ntrials.NTrialsMod;
import cz.maxtechnik.ntrials.potion.SimpleTrialMobEffect;
import cz.maxtechnik.ntrials.potion.TrialOmenMobEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class NTrialsModMobEffects {
    public static final DeferredRegister<MobEffect> REGISTER = DeferredRegister.create(Registries.MOB_EFFECT, NTrialsMod.MODID);

    public static final RegistryObject<MobEffect> TRIAL_OMEN = REGISTER.register("trial_omen", TrialOmenMobEffect::new);
    public static final RegistryObject<MobEffect> INFESTED = REGISTER.register("infested",
            () -> new SimpleTrialMobEffect(MobEffectCategory.HARMFUL, 0x8C9B8C, false));
    public static final RegistryObject<MobEffect> OOZING = REGISTER.register("oozing",
            () -> new SimpleTrialMobEffect(MobEffectCategory.HARMFUL, 0x99FFA3, false));
    public static final RegistryObject<MobEffect> WEAVING = REGISTER.register("weaving",
            () -> new SimpleTrialMobEffect(MobEffectCategory.HARMFUL, 0x78695A, true));
    public static final RegistryObject<MobEffect> WIND_CHARGED = REGISTER.register("wind_charged",
            () -> new SimpleTrialMobEffect(MobEffectCategory.HARMFUL, 0xBDC9FF, false));
}

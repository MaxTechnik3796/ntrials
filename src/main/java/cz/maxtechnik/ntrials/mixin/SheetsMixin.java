package cz.maxtechnik.ntrials.mixin;

import cz.maxtechnik.ntrials.init.other.NTrialsModDecoratedPotPatterns;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

@Mixin(Sheets.class)
public abstract class SheetsMixin {
    @Unique
    private static final Map<ResourceKey<String>, Material> NTRIALS_POT_MATERIALS = new HashMap<>();

    @Inject(method = "getDecoratedPotMaterial", at = @At("RETURN"), cancellable = true)
    private static void ntrials$getDecoratedPotMaterial(@Nullable ResourceKey<String> key, CallbackInfoReturnable<Material> cir) {
        if (cir.getReturnValue() != null || key == null) return;
        ResourceLocation sprite = NTrialsModDecoratedPotPatterns.getSpriteLocation(key);
        if (sprite != null) {
            Material material = NTRIALS_POT_MATERIALS.computeIfAbsent(key, k -> new Material(Sheets.DECORATED_POT_SHEET, sprite));
            cir.setReturnValue(material);
        }
    }
}

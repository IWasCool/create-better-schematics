package com.ourcreationstudios.create_better_schematics.mixin;

import com.ourcreationstudios.create_better_schematics.cannon.CannonFilters;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FilteringBehaviour.class, remap = false)
abstract class FilterMaterialRequirementMixin {
    @Shadow public abstract ItemStack getFilter();

    @Inject(method = "getRequiredItems", at = @At("HEAD"), cancellable = true, remap = false)
    private void betterSchematics$requireBaseFilter(CallbackInfoReturnable<ItemRequirement> cir) {
        ItemStack filter = getFilter();
        if (CannonFilters.isFilter(CannonFilters.id(filter)))
            cir.setReturnValue(CannonFilters.require(filter));
    }
}

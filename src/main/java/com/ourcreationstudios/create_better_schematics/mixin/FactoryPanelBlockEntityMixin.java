package com.ourcreationstudios.create_better_schematics.mixin;

import com.ourcreationstudios.create_better_schematics.factory.FactoryGaugeMount;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FactoryPanelBlockEntity.class, remap = false)
abstract class FactoryPanelBlockEntityMixin implements FactoryGaugeMount {
    @Unique
    private boolean betterSchematics$schematicMount;

    @Override
    public boolean betterSchematics$hasSchematicMount() {
        return betterSchematics$schematicMount;
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void betterSchematics$readMount(CompoundTag tag, HolderLookup.Provider registries,
            boolean clientPacket, CallbackInfo ci) {
        betterSchematics$schematicMount = tag.getBoolean(SCHEMATIC_MOUNT);
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void betterSchematics$writeMount(CompoundTag tag, HolderLookup.Provider registries,
            boolean clientPacket, CallbackInfo ci) {
        if (betterSchematics$schematicMount)
            tag.putBoolean(SCHEMATIC_MOUNT, true);
    }
}

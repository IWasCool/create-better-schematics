package com.ourcreationstudios.create_better_schematics.mixin;

import com.ourcreationstudios.create_better_schematics.storage.StorageSchematicPlacement;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ConnectivityHandler.class, remap = false)
abstract class StorageConnectivityMixin {
    @Inject(method = "formMulti(Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void betterSchematics$skipAutomaticFormationDuringPlacement(BlockEntity entity, CallbackInfo ci) {
        if (StorageSchematicPlacement.isPlacing(entity))
            ci.cancel();
    }
}

package com.ourcreationstudios.create_better_schematics.mixin;

import com.ourcreationstudios.create_better_schematics.factory.FactoryGaugeMount;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FactoryPanelBlock.class, remap = false)
abstract class FactoryPanelBlockMixin {
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void betterSchematics$allowSchematicMount(BlockState state, LevelReader world, BlockPos pos,
            CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof SchematicLevel
                || world.getBlockEntity(pos) instanceof FactoryGaugeMount gauge && gauge.betterSchematics$hasSchematicMount())
            cir.setReturnValue(true);
    }
}

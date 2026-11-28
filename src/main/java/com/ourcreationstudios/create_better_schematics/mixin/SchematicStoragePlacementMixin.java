package com.ourcreationstudios.create_better_schematics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ourcreationstudios.create_better_schematics.storage.StorageSchematicPlacement;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BlockHelper.class, remap = false)
abstract class SchematicStoragePlacementMixin {
    @WrapMethod(method = "placeSchematicBlock", remap = false)
    private static void betterSchematics$assembleStorage(Level level, BlockState state, BlockPos target,
            ItemStack stack, CompoundTag data, Operation<Void> original) {
        if (!StorageSchematicPlacement.place(level, state, target, data,
                () -> original.call(level, state, target, stack, null)))
            original.call(level, state, target, stack, data);
    }
}

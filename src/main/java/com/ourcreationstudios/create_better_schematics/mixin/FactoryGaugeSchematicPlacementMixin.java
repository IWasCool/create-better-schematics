package com.ourcreationstudios.create_better_schematics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ourcreationstudios.create_better_schematics.factory.FactoryGaugeMount;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BlockHelper.class, remap = false)
abstract class FactoryGaugeSchematicPlacementMixin {
    @WrapMethod(method = "placeSchematicBlock", remap = false)
    private static void betterSchematics$placeGaugeWithoutBacking(Level world, BlockState state, BlockPos target,
            ItemStack stack, CompoundTag data, Operation<Void> original) {
        boolean gauge = state.getBlock() instanceof FactoryPanelBlock;
        if (gauge && !FactoryPanelBlock.canAttachLenient(world, target,
                FactoryPanelBlock.connectedDirection(state).getOpposite())) {
            data = data == null ? new CompoundTag() : data.copy();
            data.putBoolean(FactoryGaugeMount.SCHEMATIC_MOUNT, true);
        }
        original.call(world, state, target, stack, data);
        if (gauge && world.getBlockEntity(target) instanceof FactoryPanelBlockEntity panel)
            panel.notifyUpdate();
    }
}

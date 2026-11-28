package com.ourcreationstudios.create_better_schematics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ourcreationstudios.create_better_schematics.compat.SchematicContents;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = BlockHelper.class, remap = false)
abstract class SchematicBlockPlacementMixin {
    @WrapMethod(method = "placeSchematicBlock", remap = false)
    private static void betterSchematics$refreshPlacedBlock(Level world, BlockState state, BlockPos target,
            ItemStack stack, CompoundTag data, Operation<Void> original) {
        if (!(world instanceof ServerLevel level)) {
            original.call(world, state, target, stack, data);
            return;
        }

        BlockState previous = level.getBlockState(target);
        DeployerBlockEntity existingDeployer = null;
        if (data != null && previous.is(state.getBlock())
                && level.getBlockEntity(target) instanceof DeployerBlockEntity deployer) {
            existingDeployer = deployer;
            // Create clears kinetic data on load. Detach first while the old shaft orientation is still available.
            if (deployer.hasSource() || deployer.hasNetwork()) {
                deployer.detachKinetics();
                deployer.removeSource();
            }
        }
        if (state.getBlock() instanceof PackagerBlock)
            state = state.setValue(PackagerBlock.POWERED, false);
        if (state.getBlock() instanceof DispenserBlock)
            state = state.setValue(BlockStateProperties.TRIGGERED, false);
        state = state.trySetValue(BlockStateProperties.HAS_BOOK, false)
                .trySetValue(BlockStateProperties.HAS_RECORD, false);

        original.call(level, state, target, stack, SchematicContents.copyWithoutContents(data));
        BlockState placed = level.getBlockState(target);
        if (placed.is(state.getBlock())) {
            // BlockHelper loads schematic NBT after onPlace. Read live inputs after that load.
            var blockEntity = level.getBlockEntity(target);
            if (blockEntity instanceof DeployerBlockEntity deployer) {
                if (deployer == existingDeployer)
                    deployer.updateSpeed = true;
                deployer.redstoneUpdate();
            }
            if (betterSchematics$needsRedstoneUpdate(placed) && placed.canSurvive(level, target))
                level.neighborChanged(target, placed.getBlock(), target);
            if (blockEntity instanceof PackagerBlockEntity packager && !packager.isRemoved()) {
                boolean powered = packager.getBlockState().getValue(PackagerBlock.POWERED);
                if (powered && !packager.redstonePowered)
                    packager.activate();
                else if (!powered && packager.redstonePowered) {
                    packager.redstonePowered = false;
                    packager.setChanged();
                }
            }
        }

        BlockState current = level.getBlockState(target);
        if (previous != current)
            betterSchematics$notifyRedstoneNeighbors(level, target, previous, current);
    }

    @Unique
    private static boolean betterSchematics$needsRedstoneUpdate(BlockState state) {
        return state.getBlock() instanceof RedstoneTorchBlock || state.getBlock() instanceof RedstoneLampBlock
                || state.hasProperty(BlockStateProperties.POWERED) || state.hasProperty(BlockStateProperties.TRIGGERED)
                || state.hasProperty(BlockStateProperties.POWER) || state.hasProperty(BlockStateProperties.ENABLED);
    }

    @Unique
    private static void betterSchematics$notifyRedstoneNeighbors(ServerLevel level, BlockPos target,
            BlockState previous, BlockState placed) {
        // Create suppresses neighbor notifications while placing schematic blocks.
        // A source may be printed after its receiver, including through a strongly powered solid block.
        if (previous.isSignalSource() || placed.isSignalSource()) {
            level.updateNeighborsAt(target, placed.getBlock());
            for (Direction direction : Direction.values()) {
                BlockPos adjacent = target.relative(direction);
                Direction towardSource = direction.getOpposite();
                if ((previous.getDirectSignal(level, target, towardSource) > 0
                        || placed.getDirectSignal(level, target, towardSource) > 0)
                        && level.getBlockState(adjacent).isRedstoneConductor(level, adjacent))
                    level.updateNeighborsAtExceptFromFacing(adjacent, placed.getBlock(), towardSource);
            }
        } else if (previous.isRedstoneConductor(level, target) != placed.isRedstoneConductor(level, target)
                && level.getDirectSignalTo(target) > 0) {
            level.updateNeighborsAt(target, placed.getBlock());
        }
    }
}

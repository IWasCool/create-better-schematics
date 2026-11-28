package com.ourcreationstudios.create_better_schematics.storage;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

public final class StorageSchematicPlacement {
    private static final ThreadLocal<Placement> PLACING = new ThreadLocal<>();

    private StorageSchematicPlacement() {}

    public static CompoundTag prepare(BlockEntity entity) {
        if (entity == null || !(entity.getLevel() instanceof SchematicLevel))
            return null;
        var storage = StorageLayout.storage(entity);
        if (storage == null)
            return null;
        var layout = StorageLayout.read(entity.getPersistentData(), storage.getMainConnectionAxis());
        return layout == null ? null : layout.write(new CompoundTag());
    }

    public static boolean isPlacing(BlockEntity entity) {
        Placement placement = PLACING.get();
        return placement != null && placement.level() == entity.getLevel()
                && placement.pos().equals(entity.getBlockPos());
    }

    public static boolean place(Level world, BlockState state, BlockPos pos, CompoundTag data, Runnable placeBlock) {
        if (!(world instanceof ServerLevel level))
            return false;
        var layout = StorageLayout.read(data, StorageLayout.axis(state));
        if (layout == null || !layout.contains(pos))
            return false;

        BlockEntity previous = level.getBlockEntity(pos);
        Placement outer = PLACING.get();
        PLACING.set(new Placement(level, pos.immutable()));
        try {
            placeBlock.run();
        } finally {
            if (outer == null)
                PLACING.remove();
            else
                PLACING.set(outer);
        }

        BlockEntity placed = level.getBlockEntity(pos);
        var part = StorageLayout.storage(placed);
        if (part == null || !placed.getBlockState().is(state.getBlock()))
            return true;
        if (placed == previous) {
            if (layout.equals(StorageLayout.read(placed.getPersistentData(), part.getMainConnectionAxis())))
                assemble(level, state, layout);
            return true;
        }

        part.preventConnectivityUpdate();
        part.setExtraData(layout.windows());
        layout.write(placed.getPersistentData());
        placed.setChanged();
        if (!assemble(level, state, layout))
            part.notifyMultiUpdated();
        return true;
    }

    private static boolean assemble(ServerLevel level, BlockState state, StorageLayout layout) {
        List<BlockEntity> members = new ArrayList<>(layout.volume());
        FluidStack contents = FluidStack.EMPTY;
        for (BlockPos pos : BlockPos.betweenClosed(layout.controller(), layout.end())) {
            if (!level.isLoaded(pos))
                return false;
            BlockEntity entity = level.getBlockEntity(pos);
            var part = StorageLayout.storage(entity);
            if (part == null || !entity.getBlockState().is(state.getBlock()) || !part.isController()
                    || part.getWidth() != 1 || part.getHeight() != 1
                    || !layout.equals(StorageLayout.read(entity.getPersistentData(), part.getMainConnectionAxis())))
                return false;
            members.add(entity);
            if (entity instanceof FluidTankBlockEntity tank) {
                FluidStack fluid = tank.getTankInventory().getFluid();
                if (fluid.isEmpty())
                    continue;
                if (contents.isEmpty())
                    contents = fluid.copy();
                else if (FluidStack.isSameFluidSameComponents(contents, fluid))
                    contents.grow(fluid.getAmount());
                else
                    return false;
            }
        }

        BlockEntity controller = level.getBlockEntity(layout.controller());
        if (controller instanceof FluidTankBlockEntity
                && contents.getAmount() > (long) layout.volume() * FluidTankBlockEntity.getCapacityMultiplier())
            return false;

        for (BlockEntity entity : members) {
            IMultiBlockEntityContainer part = StorageLayout.storage(entity);
            if (entity != controller && entity instanceof FluidTankBlockEntity tank)
                tank.getTankInventory().setFluid(FluidStack.EMPTY);
            part.setWidth(layout.width());
            part.setHeight(layout.length());
            part.setExtraData(layout.windows());
            part.preventConnectivityUpdate();
            if (entity != controller)
                part.setController(layout.controller());
            entity.getPersistentData().remove(StorageLayout.KEY);
        }
        if (controller instanceof FluidTankBlockEntity tank) {
            tank.setTankSize(0, layout.volume());
            tank.getTankInventory().setFluid(contents);
        }
        for (BlockEntity entity : members) {
            if (entity instanceof FluidTankBlockEntity && entity != controller) {
                // Only the controller should refresh windows, light and comparator values for the entire tank.
                int layer = entity.getBlockPos().getY() - layout.controller().getY();
                BlockState tankState = entity.getBlockState().setValue(FluidTankBlock.BOTTOM, layer == 0)
                        .setValue(FluidTankBlock.TOP, layer == layout.length() - 1);
                level.setBlock(entity.getBlockPos(), tankState, Block.UPDATE_CLIENTS);
            } else {
                StorageLayout.storage(entity).notifyMultiUpdated();
            }
            ((SmartBlockEntity) entity).notifyUpdate();
        }
        return true;
    }

    private record Placement(ServerLevel level, BlockPos pos) {}
}

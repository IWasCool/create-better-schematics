package com.ourcreationstudios.create_better_schematics.storage;

import com.simibubi.create.content.fluids.tank.CreativeFluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

record StorageLayout(BlockPos controller, Direction.Axis axis, int width, int length, boolean windows) {
    static final String KEY = "create_better_schematics:storage_layout";
    private static final ResourceLocation FLUID_TANK = ResourceLocation.fromNamespaceAndPath("create", "fluid_tank");

    static IMultiBlockEntityContainer storage(BlockEntity entity) {
        if (entity instanceof ItemVaultBlockEntity vault)
            return vault;
        if (entity instanceof FluidTankBlockEntity tank && !(tank instanceof CreativeFluidTankBlockEntity))
            return tank;
        return null;
    }

    static Direction.Axis axis(BlockState state) {
        if (state.getBlock() instanceof ItemVaultBlock)
            return ItemVaultBlock.getVaultBlockAxis(state);
        if (state.getBlock() instanceof FluidTankBlock
                && FLUID_TANK.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())))
            return Direction.Axis.Y;
        return null;
    }

    static StorageLayout read(CompoundTag parent, Direction.Axis axis) {
        if (axis == null || parent == null || !parent.contains(KEY, Tag.TAG_COMPOUND))
            return null;
        CompoundTag data = parent.getCompound(KEY);
        int width = data.getInt("Width");
        int length = data.getInt("Length");
        if (!validDimensions(axis, width, length))
            return null;
        return NbtUtils.readBlockPos(data, "Controller")
                .map(pos -> new StorageLayout(pos, axis, width, length, data.getBoolean("Windows")))
                .orElse(null);
    }

    static boolean validDimensions(Direction.Axis axis, int width, int length) {
        return width >= 1 && width <= 3 && length >= 1
                && length <= (axis == Direction.Axis.Y ? FluidTankBlockEntity.getMaxHeight() : ItemVaultBlockEntity.getMaxLength(width));
    }

    CompoundTag write(CompoundTag parent) {
        CompoundTag data = new CompoundTag();
        data.put("Controller", NbtUtils.writeBlockPos(controller));
        data.putInt("Width", width);
        data.putInt("Length", length);
        data.putBoolean("Windows", windows);
        parent.put(KEY, data);
        return parent;
    }

    BlockPos end() {
        return controller.offset(
                (axis == Direction.Axis.X ? length : width) - 1,
                (axis == Direction.Axis.Y ? length : width) - 1,
                (axis == Direction.Axis.Z ? length : width) - 1);
    }

    boolean contains(BlockPos pos) {
        BlockPos end = end();
        return pos.getX() >= controller.getX() && pos.getX() <= end.getX()
                && pos.getY() >= controller.getY() && pos.getY() <= end.getY()
                && pos.getZ() >= controller.getZ() && pos.getZ() <= end.getZ();
    }

    int volume() {
        return width * width * length;
    }
}

package com.ourcreationstudios.create_better_schematics.storage;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.MapCodec;
import com.ourcreationstudios.create_better_schematics.mixin.StructureTemplateAccessor;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class StorageSchematicProcessor extends StructureProcessor {
    private static final StructureProcessorType<StorageSchematicProcessor> TYPE =
            () -> MapCodec.unit(StorageSchematicProcessor::new);
    private StructureTemplate.Palette indexedPalette;
    private final Map<BlockPos, StorageLayout> layouts = new HashMap<>();
    private final Map<StorageLayout, Boolean> completeLayouts = new HashMap<>();

    public static CompoundTag exportLayout(BlockEntity entity, CompoundTag original, BlockPos origin) {
        var part = StorageLayout.storage(entity);
        if (part == null || StorageLayout.axis(entity.getBlockState()) == null)
            return original;
        var owner = part.getControllerBE();
        if (owner == null)
            return original;
        var layout = new StorageLayout(owner.getController().subtract(origin), owner.getMainConnectionAxis(),
                owner.getWidth(), owner.getHeight(), Boolean.TRUE.equals(owner.getExtraData()));
        CompoundTag clean = original.copy();
        for (String key : new String[] {"Inventory", "TankContent", "Boiler", "Luminosity", "NeoForgeData", "Uninitialized"})
            clean.remove(key);
        return layout.write(clean);
    }

    @Override
    public StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos pivot, StructureBlockInfo raw,
            StructureBlockInfo placed, StructurePlaceSettings settings, StructureTemplate template) {
        Direction.Axis axis = StorageLayout.axis(raw.state());
        if (axis == null)
            return placed;

        index(settings.getRandomPalette(((StructureTemplateAccessor) template).betterSchematics$getPalettes(), origin));
        StorageLayout layout = layouts.get(raw.pos());
        if (layout == null || !layout.contains(raw.pos())
                || !completeLayouts.computeIfAbsent(layout, this::hasAllMembers)) {
            boolean windows = layout != null ? layout.windows() : axis == Direction.Axis.Y
                    && raw.state().getValue(FluidTankBlock.SHAPE) != FluidTankBlock.Shape.PLAIN;
            layout = new StorageLayout(raw.pos(), axis, 1, 1, windows);
        }

        BlockPos first = StructureTemplate.calculateRelativePosition(settings, layout.controller()).offset(origin);
        BlockPos last = StructureTemplate.calculateRelativePosition(settings, layout.end()).offset(origin);
        BlockPos controller = new BlockPos(Math.min(first.getX(), last.getX()), Math.min(first.getY(), last.getY()),
                Math.min(first.getZ(), last.getZ()));
        Direction.Axis rotatedAxis = settings.getRotation().rotate(Direction.get(Direction.AxisDirection.POSITIVE, axis)).getAxis();
        var transformed = new StorageLayout(controller, rotatedAxis, layout.width(), layout.length(), layout.windows());

        CompoundTag data = new CompoundTag();
        data.put("LastKnownPos", NbtUtils.writeBlockPos(placed.pos()));
        if (placed.pos().equals(controller)) {
            data.putInt("Size", layout.width());
            data.putInt(axis == Direction.Axis.Y ? "Height" : "Length", layout.length());
            data.putBoolean("Window", layout.windows());
        } else {
            data.put("Controller", NbtUtils.writeBlockPos(controller));
        }
        data.put("NeoForgeData", transformed.write(new CompoundTag()));
        return new StructureBlockInfo(placed.pos(), placed.state(), data);
    }

    private void index(StructureTemplate.Palette palette) {
        if (indexedPalette == palette)
            return;
        indexedPalette = palette;
        layouts.clear();
        completeLayouts.clear();
        Map<BlockPos, StructureBlockInfo> parts = new HashMap<>();
        BlockPos legacyOrigin = null;
        for (StructureBlockInfo block : palette.blocks()) {
            if (StorageLayout.axis(block.state()) == null || block.nbt() == null)
                continue;
            parts.put(block.pos(), block);
            if (legacyOrigin == null) {
                BlockPos original = legacyPosition(block.nbt(), "LastKnownPos");
                if (original != null)
                    legacyOrigin = original.subtract(block.pos());
            }
        }

        for (StructureBlockInfo block : parts.values()) {
            Direction.Axis axis = StorageLayout.axis(block.state());
            StorageLayout layout = StorageLayout.read(block.nbt(), axis);
            if (layout == null)
                layout = readLegacy(block, axis, parts, legacyOrigin);
            if (layout != null)
                layouts.put(block.pos(), layout);
        }
    }

    private static StorageLayout readLegacy(StructureBlockInfo block, Direction.Axis axis,
            Map<BlockPos, StructureBlockInfo> parts, BlockPos origin) {
        BlockPos savedController = legacyPosition(block.nbt(), "Controller");
        BlockPos controller = block.pos();
        if (savedController != null) {
            BlockPos originalPart = legacyPosition(block.nbt(), "LastKnownPos");
            if (originalPart == null && origin != null)
                originalPart = origin.offset(block.pos());
            if (originalPart == null)
                return null;
            controller = block.pos().offset(savedController.subtract(originalPart));
        }
        StructureBlockInfo owner = parts.get(controller);
        if (owner == null || StorageLayout.axis(owner.state()) != axis || owner.nbt().contains("Controller"))
            return null;
        CompoundTag data = owner.nbt();
        int width = data.getInt("Size");
        int length = data.getInt(axis == Direction.Axis.Y ? "Height" : "Length");
        return StorageLayout.validDimensions(axis, width, length)
                ? new StorageLayout(controller, axis, width, length, data.getBoolean("Window")) : null;
    }

    private static BlockPos legacyPosition(CompoundTag data, String key) {
        if (data.contains(key, Tag.TAG_COMPOUND)) {
            CompoundTag pos = data.getCompound(key);
            if (pos.contains("X", Tag.TAG_INT) && pos.contains("Y", Tag.TAG_INT) && pos.contains("Z", Tag.TAG_INT))
                return new BlockPos(pos.getInt("X"), pos.getInt("Y"), pos.getInt("Z"));
        }
        return NbtUtils.readBlockPos(data, key).orElse(null);
    }

    private boolean hasAllMembers(StorageLayout layout) {
        for (BlockPos pos : BlockPos.betweenClosed(layout.controller(), layout.end())) {
            if (!layout.equals(layouts.get(pos)))
                return false;
        }
        return true;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE;
    }
}

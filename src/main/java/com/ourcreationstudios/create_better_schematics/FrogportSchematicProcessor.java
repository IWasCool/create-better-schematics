package com.ourcreationstudios.create_better_schematics;

import java.util.HashSet;
import java.util.Set;

import com.mojang.serialization.MapCodec;
import com.ourcreationstudios.create_better_schematics.mixin.StructureTemplateAccessor;
import com.simibubi.create.api.schematic.nbt.SafeNbtWriterRegistry;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlock;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget.ChainConveyorFrogportTarget;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlock;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import net.createmod.catnip.codecs.CatnipCodecUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class FrogportSchematicProcessor extends StructureProcessor {
    private static final String ADDRESS = "AddressFilter";
    private static final String ACCEPTS = "AcceptsPackages";
    private static final String TARGET = "Target";
    private static final StructureProcessorType<FrogportSchematicProcessor> TYPE =
            () -> MapCodec.unit(FrogportSchematicProcessor::new);

    private StructureTemplate.Palette indexedPalette;
    private final Set<BlockPos> conveyors = new HashSet<>();

    public static void registerSafeWriter() {
        var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("create", "package_frogport"));
        SafeNbtWriterRegistry.REGISTRY.register(type,
                (entity, data, registries) -> writeConfiguration((FrogportBlockEntity) entity, data, registries));
    }

    public static CompoundTag exportConfiguration(FrogportBlockEntity port, CompoundTag original,
            HolderLookup.Provider registries, BoundingBox selection) {
        CompoundTag data = new CompoundTag();
        data.putString("id", original.getString("id"));
        writeConfiguration(port, data, registries);
        if (port.target instanceof ChainConveyorFrogportTarget target) {
            BlockPos conveyor = port.getBlockPos().offset(target.relativePos);
            if (!selection.isInside(conveyor)
                    || (target.connection != null && !selection.isInside(conveyor.offset(target.connection))))
                data.remove(TARGET);
        }
        return data;
    }

    private static void writeConfiguration(FrogportBlockEntity port, CompoundTag data, HolderLookup.Provider registries) {
        data.putString(ADDRESS, port.addressFilter);
        data.putBoolean(ACCEPTS, port.acceptsPackages);
        if (port.target instanceof ChainConveyorFrogportTarget target)
            writeTarget(data, registries, target);
    }

    private static void writeTarget(CompoundTag data, HolderLookup.Provider registries, ChainConveyorFrogportTarget target) {
        CatnipCodecUtils.encode(PackagePortTarget.CODEC, registries, target).ifPresent(tag -> data.put(TARGET, tag));
    }

    @Override
    public StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos pivot, StructureBlockInfo raw,
            StructureBlockInfo placed, StructurePlaceSettings settings, StructureTemplate template) {
        if (!(raw.state().getBlock() instanceof FrogportBlock) || raw.nbt() == null)
            return placed;

        CompoundTag saved = raw.nbt();
        CompoundTag data = new CompoundTag();
        if (saved.contains(ADDRESS, Tag.TAG_STRING))
            data.putString(ADDRESS, saved.getString(ADDRESS));
        // Older templates may omit the mode. Use Create's default receive mode in that case.
        data.putBoolean(ACCEPTS, !saved.contains(ACCEPTS, Tag.TAG_ANY_NUMERIC) || saved.getBoolean(ACCEPTS));

        if (saved.contains(TARGET, Tag.TAG_COMPOUND)
                && CatnipCodecUtils.decodeOrNull(PackagePortTarget.CODEC, world.registryAccess(),
                        saved.getCompound(TARGET)) instanceof ChainConveyorFrogportTarget target
                && Float.isFinite(target.chainPos)) {
            indexConveyors(settings.getRandomPalette(((StructureTemplateAccessor) template).betterSchematics$getPalettes(), origin));
            BlockPos conveyor = raw.pos().offset(target.relativePos);
            BlockPos end = target.connection == null ? null : conveyor.offset(target.connection);
            if (conveyors.contains(conveyor) && (end == null || conveyors.contains(end))) {
                BlockPos transformed = StructureTemplate.calculateRelativePosition(settings, conveyor);
                BlockPos relative = transformed.offset(origin).subtract(placed.pos());
                BlockPos connection = end == null ? null
                        : StructureTemplate.calculateRelativePosition(settings, end).subtract(transformed);
                float chainPos = connection == null ? transformLoopAngle(target.chainPos, settings) : target.chainPos;
                writeTarget(data, world.registryAccess(),
                        new ChainConveyorFrogportTarget(relative, chainPos, connection, target.flipped));
            }
        }
        return new StructureBlockInfo(placed.pos(), placed.state(), data);
    }

    private void indexConveyors(StructureTemplate.Palette palette) {
        if (indexedPalette == palette)
            return;
        indexedPalette = palette;
        conveyors.clear();
        for (StructureBlockInfo block : palette.blocks())
            if (block.state().getBlock() instanceof ChainConveyorBlock)
                conveyors.add(block.pos());
    }

    private static float transformLoopAngle(float angle, StructurePlaceSettings settings) {
        // Create measures loop positions in degrees from south towards east.
        float mirrored = switch (settings.getMirror()) {
            case FRONT_BACK -> -angle;
            case LEFT_RIGHT -> 180 - angle;
            case NONE -> angle;
        };
        return Mth.positiveModulo(mirrored - 90 * settings.getRotation().ordinal(), 360);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE;
    }
}

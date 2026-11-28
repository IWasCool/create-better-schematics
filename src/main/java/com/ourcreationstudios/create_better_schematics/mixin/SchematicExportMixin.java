package com.ourcreationstudios.create_better_schematics.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.ourcreationstudios.create_better_schematics.FrogportSchematicProcessor;
import com.ourcreationstudios.create_better_schematics.SchematicDataCompatibility;
import com.ourcreationstudios.create_better_schematics.storage.StorageSchematicProcessor;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.schematics.SchematicExport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = SchematicExport.class, remap = false)
abstract class SchematicExportMixin {
    @ModifyArg(method = "saveSchematic", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/nbt/NbtIo;writeCompressed(Lnet/minecraft/nbt/CompoundTag;Ljava/io/OutputStream;)V"), index = 0, remap = false)
    private static CompoundTag betterSchematics$writePortableConfiguration(CompoundTag data,
            @Local(argsOnly = true) Level world, @Local(argsOnly = true, ordinal = 0) BlockPos first,
            @Local(argsOnly = true, ordinal = 1) BlockPos second) {
        BoundingBox selection = BoundingBox.fromCorners(first, second);
        BlockPos origin = new BlockPos(selection.minX(), selection.minY(), selection.minZ());
        for (Tag entry : data.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) entry;
            if (!block.contains("nbt", Tag.TAG_COMPOUND))
                continue;
            ListTag relative = block.getList("pos", Tag.TAG_INT);
            if (relative.size() != 3)
                continue;
            BlockPos pos = origin.offset(relative.getInt(0), relative.getInt(1), relative.getInt(2));
            var blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof FrogportBlockEntity port)
                block.put("nbt", FrogportSchematicProcessor.exportConfiguration(port, block.getCompound("nbt"),
                        world.registryAccess(), selection));
            else
                block.put("nbt", StorageSchematicProcessor.exportLayout(blockEntity, block.getCompound("nbt"), origin));
        }
        return SchematicDataCompatibility.exportSchematic(data);
    }
}

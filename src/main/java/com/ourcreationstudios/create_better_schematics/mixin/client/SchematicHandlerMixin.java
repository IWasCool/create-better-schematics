package com.ourcreationstudios.create_better_schematics.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ourcreationstudios.create_better_schematics.factory.FactoryGaugeSchematicProcessor;
import com.simibubi.create.content.schematics.client.SchematicHandler;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SchematicHandler.class, remap = false)
abstract class SchematicHandlerMixin {
    @ModifyExpressionValue(method = "setupRenderer", at = @At(value = "NEW",
            target = "net/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings"))
    private StructurePlaceSettings betterSchematics$relocatePreviewConnections(StructurePlaceSettings settings) {
        return settings.addProcessor(new FactoryGaugeSchematicProcessor());
    }
}

package com.ourcreationstudios.create_better_schematics.compat;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Removes stored contents while retaining machine settings and ghost item references. */
public final class SchematicContents {
    private static final Set<String> STORAGE_FIELDS = Set.of(
            "items", "inventory", "inventories", "iteminventory", "itemhandler", "storeditems",
            "inputinventory", "outputinventory", "helditem", "heldbox", "insertedbox", "queuedexitingpackages",
            "overflow", "outputbuffer", "inputbuffer", "recorditem", "book", "front_item", "back_item",
            "tank", "tanks", "tankcontent", "fluidinventory", "fluidhandler", "fluidtanks", "storedfluid",
            "inputtank", "outputtank", "itemcontents", "fluidcontents",
            "minecraft:container", "minecraft:bundle_contents", "minecraft:charged_projectiles");
    private static final Set<String> GHOST_FIELDS = Set.of(
            "config", "filtering", "filters", "slotfilteritems", "slotfilterstacks", "craft",
            "camo", "camouflage", "materialitem", "material", "firstmaterial", "secondmaterial");

    private SchematicContents() {}

    public static void stripBlockContents(CompoundTag schematic) {
        for (Tag entry : schematic.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) entry;
            if (block.contains("nbt", Tag.TAG_COMPOUND))
                strip(block.getCompound("nbt"));
        }
    }

    public static CompoundTag copyWithoutContents(CompoundTag data) {
        if (data == null)
            return null;
        CompoundTag clean = data.copy();
        strip(clean);
        return clean;
    }

    private static void strip(CompoundTag data) {
        for (String key : new ArrayList<>(data.getAllKeys())) {
            String name = key.toLowerCase(Locale.ROOT);
            Tag value = data.get(key);
            if (name.equals("loottable") || name.equals("loottableseed")
                    || ((value instanceof CompoundTag || value instanceof ListTag) && STORAGE_FIELDS.contains(name))) {
                data.remove(key);
            } else if (name.equals("drawers") && value instanceof ListTag drawers) {
                // Storage Drawers saves the remembered item and the stock count separately.
                for (Tag entry : drawers) {
                    if (entry instanceof CompoundTag drawer) {
                        drawer.remove("Count");
                        strip(drawer);
                    }
                }
            } else if (!isConfiguredReference(name) && stripNested(value)) {
                data.remove(key);
            }
        }
    }

    private static boolean isConfiguredReference(String name) {
        return name.endsWith("filter") || name.startsWith("frequency") || GHOST_FIELDS.contains(name);
    }

    private static boolean stripNested(Tag value) {
        if (value instanceof CompoundTag compound) {
            if (isStack(compound))
                return true;
            strip(compound);
        } else if (value instanceof ListTag list) {
            for (int i = list.size() - 1; i >= 0; i--) {
                if (stripNested(list.get(i)))
                    list.remove(i);
            }
        }
        return false;
    }

    private static boolean isStack(CompoundTag tag) {
        if (tag.contains("id", Tag.TAG_STRING)
                && (tag.contains("count", Tag.TAG_ANY_NUMERIC) || tag.contains("Count", Tag.TAG_ANY_NUMERIC)
                        || tag.contains("components", Tag.TAG_COMPOUND) || tag.contains("tag", Tag.TAG_COMPOUND)))
            return true;
        return (tag.contains("amount", Tag.TAG_ANY_NUMERIC) || tag.contains("Amount", Tag.TAG_ANY_NUMERIC))
                && (tag.contains("id", Tag.TAG_STRING) || tag.contains("FluidName", Tag.TAG_STRING)
                        || tag.contains("fluid", Tag.TAG_STRING) || tag.contains("fluidName", Tag.TAG_STRING));
    }
}

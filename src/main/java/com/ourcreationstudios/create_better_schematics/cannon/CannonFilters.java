package com.ourcreationstudios.create_better_schematics.cannon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CannonFilters {
    private static final ResourceLocation LIST = ResourceLocation.parse("create:filter");
    private static final ResourceLocation ATTRIBUTE = ResourceLocation.parse("create:attribute_filter");
    private static final ThreadLocal<CannonSkipSettings> ACTIVE = new ThreadLocal<>();

    private CannonFilters() {}

    public static boolean isFilter(ResourceLocation id) {
        return LIST.equals(id) || ATTRIBUTE.equals(id);
    }

    public static ResourceLocation id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    public static boolean isSkipped(ResourceLocation id) {
        var settings = ACTIVE.get();
        return settings != null && settings.skipsFilter(id);
    }

    public static ItemRequirement require(ItemStack filter) {
        return isSkipped(id(filter)) ? ItemRequirement.NONE
                : new ItemRequirement(new FilterRequirement(filter.getItem(), 1));
    }

    public static ItemRequirement combine(ItemRequirement requirement) {
        if (requirement.isEmpty() || requirement.isInvalid()
                || requirement.getRequiredItems().stream().noneMatch(FilterRequirement.class::isInstance))
            return requirement;

        var filters = new LinkedHashMap<Item, Integer>();
        var required = new ArrayList<StackRequirement>();
        for (var entry : requirement.getRequiredItems()) {
            if (entry instanceof FilterRequirement)
                filters.merge(entry.stack.getItem(), entry.stack.getCount(), Integer::sum);
            else
                required.add(entry);
        }
        // The cannon simulates each requirement independently. Check all same-type slots together.
        filters.forEach((item, count) -> required.add(new FilterRequirement(item, count)));
        return new ItemRequirement(required);
    }

    public static void withSkips(CannonSkipSettings settings, Runnable action) {
        var previous = ACTIVE.get();
        ACTIVE.set(settings);
        try {
            action.run();
        } finally {
            if (previous == null)
                ACTIVE.remove();
            else
                ACTIVE.set(previous);
        }
    }

    public static void count(CompoundTag data, Map<ResourceLocation, Integer> counts) {
        if (data == null)
            return;
        forEachSlot(data, slot -> {
            ResourceLocation id = slotId(slot);
            if (isFilter(id))
                counts.merge(id, 1, Integer::sum);
        });
    }

    public static CompoundTag omitSkipped(CompoundTag data) {
        if (data == null || (!isSkipped(LIST) && !isSkipped(ATTRIBUTE)))
            return data;
        CompoundTag result = data.copy();
        forEachSlot(result, slot -> {
            if (isSkipped(slotId(slot)))
                slot.put("Filter", new CompoundTag());
        });
        return result;
    }

    private static ResourceLocation slotId(CompoundTag slot) {
        return ResourceLocation.tryParse(slot.getCompound("Filter").getString("id"));
    }

    private static void forEachSlot(CompoundTag data, Consumer<CompoundTag> visitor) {
        visitor.accept(data);
        for (Tag tag : data.getList("Filters", Tag.TAG_COMPOUND))
            visitor.accept((CompoundTag) tag);
    }

    private static final class FilterRequirement extends StackRequirement {
        private FilterRequirement(Item item, int count) {
            super(new ItemStack(item, count), ItemUseType.CONSUME);
        }
    }
}

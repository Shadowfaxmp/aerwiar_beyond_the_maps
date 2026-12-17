package com.micah.aerwiar.entity.thwap;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

public final class ThwapBundleItem extends Item {
    static final int CAPACITY = 16;
    private static final String THWAPS = "Thwaps";

    public ThwapBundleItem() {
        super(new Properties().stacksTo(1));
    }

    @Override public boolean canFitInsideContainerItems() { return false; }

    static ListTag contents(ItemStack sack) {
        var data = sack.get(DataComponents.BUCKET_ENTITY_DATA);
        if (data == null) return new ListTag();
        var tag = data.copyTag();
        if (tag.contains(THWAPS)) return tag.getList(THWAPS, Tag.TAG_COMPOUND);

        // Older sacks stored one entity directly.
        var single = new ListTag();
        single.add(tag);
        return single;
    }

    static ItemStack withContents(ItemStack sack, ListTag thwaps) {
        if (thwaps.isEmpty()) {
            var empty = sack.transmuteCopy(Aerwiar.BURLAP_SACK.get());
            empty.remove(DataComponents.BUCKET_ENTITY_DATA);
            return empty;
        }
        var tag = new CompoundTag();
        tag.put(THWAPS, thwaps);
        var filled = sack.transmuteCopy(Aerwiar.THWAP_BUNDLE.get());
        filled.set(DataComponents.BUCKET_ENTITY_DATA, CustomData.of(tag));
        return filled;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.aerwiar.thwap_bundle.count", contents(stack).size(), CAPACITY)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        var thwaps = contents(stack);
        var pos = context.getClickedPos().relative(context.getClickedFace());
        if (player == null || player.isSpectator() || thwaps.isEmpty()
                || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) return InteractionResult.FAIL;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.mayInteract(player, pos)) return InteractionResult.FAIL;

        var thwap = ModEntities.GARDEN_THWAP.get().create(level);
        if (thwap == null) return InteractionResult.FAIL;
        int last = thwaps.size() - 1;
        thwap.load(thwaps.getCompound(last));
        thwap.moveTo(pos, player.getYRot(), 0);
        thwap.setDeltaMovement(Vec3.ZERO);
        thwap.fallDistance = 0;
        thwap.setPersistenceRequired();
        if (!level.noCollision(thwap) || !level.addFreshEntity(thwap)) return InteractionResult.FAIL;

        thwaps.remove(last);
        player.setItemInHand(context.getHand(), withContents(stack, thwaps));
        thwap.playSound(SoundEvents.BUNDLE_REMOVE_ONE);
        return InteractionResult.CONSUME;
    }
}

package com.micah.aerwiar;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class TotatoItem extends Item {
    public TotatoItem() {
        super(new Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (TotatoVineBlock.isSoil(level.getBlockState(pos))) {
            pos = pos.above();
        }
        BlockState bars = level.getBlockState(pos);
        if (!TotatoVineBlock.canPlantOn(bars) || !TotatoVineBlock.isSoil(level.getBlockState(pos.below()))) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide && level.setBlockAndUpdate(pos, Aerwiar.TOTATO_VINE.get().withPropertiesOf(bars))) {
            context.getItemInHand().consume(1, context.getPlayer());
            level.gameEvent(context.getPlayer(), net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

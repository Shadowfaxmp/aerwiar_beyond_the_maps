package com.micah.aerwiar;

import com.micah.aerwiar.entity.fang.AbstractFang;
import com.micah.aerwiar.entity.fang.infantry.Fang;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;

final class MaggotloafItem extends BlockItem {
    MaggotloafItem(MaggotloafBlock block) {
        super(block, new Properties());
    }

    // Only the Fang pickup goal starts item use. Players place the block normally.
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return entity instanceof AbstractFang ? 32 : 0;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof AbstractFang) {
            stack.shrink(1);
            entity.gameEvent(GameEvent.EAT);
            if (entity instanceof Fang fang && EventHooks.canEntityGrief(level, fang)) leaveScraps(level, fang);
        }
        return stack;
    }

    private void leaveScraps(Level level, Fang fang) {
        var loaf = Aerwiar.MAGGOTLOAF_BLOCK.get().freshLoaf(level.random, fang.getDirection());
        int bites = loaf.getValue(MaggotloafBlock.FANG_LIMIT);
        if (bites == 6) return;
        var remains = loaf.setValue(MaggotloafBlock.BITES, bites);
        for (BlockPos pos : BlockPos.withinManhattan(fang.blockPosition(), 1, 1, 1)) {
            if (level.isEmptyBlock(pos) && remains.canSurvive(level, pos) && level.isUnobstructed(remains, pos,
                    CollisionContext.empty()) && level.setBlockAndUpdate(pos, remains)) {
                level.gameEvent(fang, GameEvent.BLOCK_PLACE, pos);
                return;
            }
        }
    }
}

package com.micah.aerwiar.entity.thwap;

import com.micah.aerwiar.Aerwiar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

@EventBusSubscriber(modid = Aerwiar.MODID)
public final class BurrowBlock extends CarpetBlock {
    public BurrowBlock() {
        super(Properties.of().noCollission().noOcclusion().noLootTable().sound(SoundType.GRASS));
    }

    @SubscribeEvent
    static void digHole(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK
                || event.getFace() == Direction.DOWN || !event.getItemStack().is(ItemTags.PICKAXES)) return;

        var player = event.getPlayer();
        var level = event.getLevel();
        var pos = event.getPos();
        var ground = level.getBlockState(pos);
        var above = pos.above();
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos)
                || !(ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT)) || !level.isEmptyBlock(above) || !level.mayInteract(player, above)) return;

        if (!level.isClientSide) {
            var hole = Aerwiar.THWAP_HOLE.get().defaultBlockState();
            if (!level.setBlockAndUpdate(above, hole)) return;
            level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1, 1);
            level.gameEvent(GameEvent.BLOCK_PLACE, above, GameEvent.Context.of(player, hole));
            event.getItemStack().hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
        }
        event.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide));
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        level.scheduleTick(pos, this, 20);
    }

    // Also clean up after death, teleportation or a chunk reload.
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getEntitiesOfClass(GardenThwap.class, new AABB(pos), mob -> mob.occupies(pos)).isEmpty()) {
            level.removeBlock(pos, false);
        } else {
            level.scheduleTick(pos, this, 20);
        }
    }
}

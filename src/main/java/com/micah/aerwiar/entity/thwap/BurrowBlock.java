package com.micah.aerwiar.entity.thwap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class BurrowBlock extends Block {
    public BurrowBlock() {
        super(Properties.of().noCollission().noOcclusion().noLootTable().sound(SoundType.GRASS));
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

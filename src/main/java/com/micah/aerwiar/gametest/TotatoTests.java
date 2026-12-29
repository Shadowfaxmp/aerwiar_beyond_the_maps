package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.TotatoVineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class TotatoTests {
    @GameTest(template = "gametest/pasture")
    public static void totatoClimbsOnlyBarsAndRegrows(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Aerwiar.TOTATO.get()));
        var hit = new BlockHitResult(Vec3.atCenterOf(base), Direction.UP, base, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        level.setBlockAndUpdate(base.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(base, Blocks.OAK_FENCE.defaultBlockState());
        helper.assertTrue(!Aerwiar.TOTATO.get().useOn(context).consumesAction(), "Planted on a fence");
        level.setBlockAndUpdate(base, Blocks.IRON_BARS.defaultBlockState());
        level.setBlockAndUpdate(base.above(), Blocks.OAK_FENCE.defaultBlockState());
        Aerwiar.TOTATO.get().useOn(context);
        var vine = Aerwiar.TOTATO_VINE.get();
        helper.assertTrue(level.getBlockState(base).is(vine) && player.getMainHandItem().isEmpty(), "Planting failed");
        for (int i = 0; i < 7; i++) vine.performBonemeal(level, level.random, base, level.getBlockState(base));
        helper.assertTrue(level.getBlockState(base.above()).is(Blocks.OAK_FENCE), "Climbed a fence");
        for (int i = 1; i <= 3; i++) level.setBlockAndUpdate(base.above(i), Blocks.IRON_BARS.defaultBlockState());
        for (int i = 0; i < 10; i++) vine.performBonemeal(level, level.random, base, level.getBlockState(base));
        helper.assertTrue(level.getBlockState(base.above(2)).is(vine)
                && level.getBlockState(base.above(3)).is(Blocks.IRON_BARS), "Wrong vine height");
        level.getBlockState(base).useWithoutItem(level, player, hit);
        helper.assertTrue(level.getBlockState(base).getValue(TotatoVineBlock.AGE) == 4, "Harvest failed");
        level.removeBlock(base.below(), false);
        helper.runAfterDelay(6, () -> {
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(level.getBlockState(base.above(i)).is(Blocks.IRON_BARS), "Lost trellis");
            }
            helper.succeed();
        });
    }
}

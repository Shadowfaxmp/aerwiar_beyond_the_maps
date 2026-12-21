package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class PonkfinTests {
    @GameTest(template = "gametest/pasture")
    public void dropsPoisonousPonkfin(GameTestHelper helper) {
        var fish = helper.spawn(ModEntities.PONKFIN.get(), 6, 2, 6);
        fish.hurt(fish.damageSources().genericKill(), Float.MAX_VALUE);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, fish.getBoundingBox().inflate(1));
        helper.assertTrue(drops.size() == 1, "Expected a single drop");
        var stack = drops.getFirst().getItem();
        helper.assertTrue(stack.is(Aerwiar.PONKFIN.get()) && stack.getCount() == 1, "Expected one Ponkfin");
        helper.assertTrue(Foods.PUFFERFISH.equals(stack.get(DataComponents.FOOD)), "Expected pufferfish food effects");
        helper.succeed();
    }

    @GameTest(template = "gametest/pasture", skyAccess = true, timeoutTicks = 80)
    public void oneSeagrassTossMakesThePackJump(GameTestHelper helper) {
        for (int x = 3; x <= 13; x++) {
            for (int z = 3; z <= 13; z++) {
                // Clear the pasture template ceiling so the toss and jumps cross the surface.
                helper.setBlock(x, 7, z, Blocks.AIR);
                for (int y = 2; y <= 6; y++) helper.setBlock(x, y, z, Blocks.WATER);
            }
        }
        var first = helper.spawn(ModEntities.PONKFIN.get(), 6, 2, 8);
        var second = helper.spawn(ModEntities.PONKFIN.get(), 10, 3, 8);
        var toss = helper.absoluteVec(new net.minecraft.world.phys.Vec3(8, 8, 8));
        var grass = new ItemEntity(helper.getLevel(), toss.x, toss.y, toss.z, new ItemStack(Items.SEAGRASS));
        grass.setDeltaMovement(0, -0.1, 0);
        grass.setDefaultPickUpDelay();
        helper.getLevel().addFreshEntity(grass);
        double surface = toss.y - 1;
        helper.succeedWhen(() -> {
            for (var fish : java.util.List.of(first, second)) {
                helper.assertTrue(fish.isPlayingLargeJump(), "Both Ponkfins should play dolphin_jump");
                helper.assertTrue(fish.getY() > surface, "Both Ponkfins should breach the surface");
            }
        });
    }
}

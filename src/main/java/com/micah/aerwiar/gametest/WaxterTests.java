package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class WaxterTests {
    @GameTest(template = "gametest/pasture")
    public void mushroomFieldsHaveLargerMoreFrequentGroups(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : java.util.List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.MUSHROOM_FIELDS)) {
            var entries = biomes.getHolderOrThrow(key).value().getMobSettings().getMobs(MobCategory.CREATURE).unwrap();
            boolean mushrooms = key.equals(Biomes.MUSHROOM_FIELDS);
            helper.assertTrue(entries.stream().anyMatch(data -> data.type == ModEntities.WAXTER.get()
                    && data.minCount == (mushrooms ? 5 : 4) && data.maxCount == (mushrooms ? 8 : 4)
                    && data.getWeight().asInt() == (mushrooms ? 40 : 8)), "Wrong Waxter group in " + key);
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 260)
    public void fleeHideAndEmerge(GameTestHelper helper) {
        var mob = helper.spawn(ModEntities.WAXTER.get(), 6, 2, 6);
        var attacker = helper.spawn(EntityType.COW, 4, 2, 6);
        attacker.setNoAi(true);
        helper.runAfterDelay(5, () -> mob.hurt(mob.damageSources().mobAttack(attacker), 1));
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(mob.distanceTo(attacker) > 4, "Waxter did not flee");
            helper.assertTrue(mob.isDisguised(), "Expected a mushroom disguise");
            var hidingSpot = mob.position();
            helper.runAfterDelay(80, () -> helper.assertTrue(mob.isDisguised()
                    && mob.position().distanceTo(hidingSpot) < 0.1, "Disguised Waxter wandered"));
        });
        helper.runAfterDelay(230, () -> {
            helper.assertTrue(mob.isDisguised(), "Waxter emerged while its attacker was visible");
            for (int y = 2; y <= 4; y++) {
                for (int d = -1; d <= 1; d++) {
                    helper.setBlock(3, y, 6 + d, Blocks.STONE);
                    helper.setBlock(5, y, 6 + d, Blocks.STONE);
                    helper.setBlock(4 + d, y, 5, Blocks.STONE);
                    helper.setBlock(4 + d, y, 7, Blocks.STONE);
                }
            }
        });
        helper.runAfterDelay(235, () -> {
            helper.assertTrue(!mob.isDisguised(), "Waxter never emerged");
            mob.hurt(mob.damageSources().generic(), 100);
            helper.assertTrue(!helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    mob.getBoundingBox().inflate(1), e -> e.getItem().is(Items.RED_MUSHROOM)).isEmpty(),
                    "Expected red mushrooms");
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 150)
    public void hideOnlyOnMushroomSupportAndReactToAnotherHit(GameTestHelper helper) {
        helper.setBlock(6, 1, 6, Blocks.GLASS);
        var mob = helper.spawn(ModEntities.WAXTER.get(), 6, 2, 6);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        var attacker = helper.spawn(EntityType.COW, 4, 2, 6);
        attacker.setNoAi(true);
        helper.runAfterDelay(5, () -> mob.hurt(mob.damageSources().mobAttack(attacker), 1));
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(!mob.isDisguised(), "Waxter hid on glass");
            helper.setBlock(6, 1, 6, Blocks.OAK_LOG);
            mob.hurt(mob.damageSources().mobAttack(attacker), 1);
        });
        helper.runAfterDelay(125, () -> {
            helper.assertTrue(mob.isDisguised(), "Waxter did not hide on a log");
            mob.hurt(mob.damageSources().mobAttack(attacker), 1);
            helper.assertTrue(!mob.isDisguised(), "Another hit did not break the disguise");
            helper.succeed();
        });
    }
}

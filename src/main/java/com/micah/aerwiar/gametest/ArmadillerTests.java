package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class ArmadillerTests {
    @GameTest(template = "gametest/pasture", timeoutTicks = 120)
    public void onlyCocoaOpensTheShell(GameTestHelper helper) {
        var mob = helper.spawn(ModEntities.ARMADILLER.get(), 6, 2, 6);
        var zombie = helper.spawn(EntityType.ZOMBIE, 8, 2, 6);
        zombie.setNoAi(true);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(mob.isCurled(), "Expected curling near a zombie");
            zombie.discard();
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(mob.isCurled() && !mob.hurt(mob.damageSources().generic(), 50),
                    "Shell must stay closed and block damage after danger leaves");
            var bean = new ItemEntity(helper.getLevel(), mob.getX() + 2, mob.getY(), mob.getZ(),
                    new ItemStack(Items.COCOA_BEANS), 0, 0, 0);
            helper.getLevel().addFreshEntity(bean);
            helper.succeedWhen(() -> {
                helper.assertTrue(!bean.isAlive() && !mob.isCurled(),
                        "Expected the armadiller to open and eat the bean");
                mob.hurt(mob.damageSources().generic(), 50);
                helper.assertTrue(!mob.isAlive(), "Expected vulnerability while eating");
                helper.assertTrue(!helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                        mob.getBoundingBox().inflate(1), e -> e.getItem().is(Aerwiar.ARMADILLER_MEAT.get())).isEmpty(),
                        "Expected armadiller meat");
            });
        });
    }
}

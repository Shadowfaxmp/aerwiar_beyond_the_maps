package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.fang.FangSpear;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.micah.aerwiar.entity.fang.FangSquadronLeader.Action.*;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class FangTests {
    @GameTest(template = "gametest/pasture", timeoutTicks = 70)
    public void spearLeavesHandAndHitsAtRange(GameTestHelper h) {
        var leader = h.spawn(ModEntities.FANG_SQUADRON_LEADER.get(), 4, 2, 4);
        var target = h.spawn(EntityType.RAVAGER, 13, 2, 4);
        target.setNoAi(true);
        leader.setTarget(target);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(leader.holdingSpear(), "No windup"))
                .thenWaitUntil(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(FangSpear.class,
                        leader.getBoundingBox().inflate(5), spear -> spear.getOwner() == leader).isEmpty(), "No spear"))
                .thenExecute(() -> h.assertTrue(!leader.holdingSpear() && target.getHealth() == target.getMaxHealth(),
                        "Spear still held or damage applied before impact"))
                .thenWaitUntil(() -> h.assertTrue(target.getHealth() < target.getMaxHealth(), "Spear missed"))
                .thenSucceed();
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 70)
    public void drawBeforeSwipe(GameTestHelper h) {
        var leader = h.spawn(ModEntities.FANG_SQUADRON_LEADER.get(), 4, 2, 4);
        var target = h.spawn(EntityType.RAVAGER, 6, 2, 4);
        target.setNoAi(true);
        leader.setTarget(target);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(leader.action() == DRAW && leader.holdingSword(), "No draw"))
                .thenWaitUntil(() -> h.assertTrue(leader.action() == SWIPE, "No swipe"))
                .thenExecute(() -> h.assertTrue(target.getHealth() == target.getMaxHealth(), "Early hit"))
                .thenWaitUntil(() -> h.assertTrue(target.getHealth() < target.getMaxHealth(), "No contact"))
                .thenExecute(() -> h.assertTrue(leader.holdingSword(), "Missing sword"))
                .thenSucceed();
    }
}

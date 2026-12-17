package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.micah.aerwiar.entity.ModEntities.GARGON_ROCKROACH;
import static com.micah.aerwiar.entity.ModEntities.TOOTHY_COW;
import static com.micah.aerwiar.entity.rockroach.GargonRockroach.Action.*;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class RockroachTests {
    private static final String FIELD = "gametest/pasture";

    @GameTest(template = FIELD, timeoutTicks = 100)
    public void survivalPlayerAloneTriggersAndSustainsSpray(GameTestHelper h) {
        var mob = h.spawn(GARGON_ROCKROACH.get(), 5, 2, 4);
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "exposed"));
        player.moveTo(mob.getX() + 7, mob.getY(), mob.getZ());
        h.getLevel().addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mob.action() == SPRAY_LOOP, "No spray loop"))
                .thenExecute(() -> {
                    h.assertTrue(player.hasEffect(MobEffects.CONFUSION) && player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                            && player.hasEffect(MobEffects.WEAKNESS) && player.hasEffect(MobEffects.POISON), "Missing spray effects");
                    h.assertTrue(player.getEffect(MobEffects.CONFUSION).getDuration() == 160
                            && player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() == 100
                            && player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 1
                            && player.getEffect(MobEffects.WEAKNESS).getDuration() == 100
                            && player.getEffect(MobEffects.POISON).getDuration() == 100, "Wrong effect timing or strength");
                })
                .thenExecuteAfter(25, () -> {
                    h.assertTrue(mob.action() == SPRAY_LOOP, "Player did not sustain spray past minimum duration");
                    h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                })
                .thenWaitUntil(1, () -> h.assertTrue(mob.action() == SPRAY_END, "Spray continued after player left"))
                .thenSucceed();
    }

    @GameTest(template = FIELD, timeoutTicks = 150)
    public void sprayFollowsRemainingPreyAndRespectsCover(GameTestHelper h) {
        var mob = h.spawn(GARGON_ROCKROACH.get(), 7, 2, 4);
        var first = h.spawnWithNoFreeWill(EntityType.PIG, 10, 2, 4);
        var second = h.spawnWithNoFreeWill(EntityType.PIG, 15, 2, 4);
        var covered = h.spawnWithNoFreeWill(EntityType.PIG, 2, 2, 4);
        h.setBlock(4, 2, 4, Blocks.STONE);
        h.setBlock(4, 3, 4, Blocks.STONE);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mob.action() == SPRAY_LOOP, "No spray loop"))
                .thenExecute(() -> {
                    h.assertTrue(first.hasEffect(MobEffects.POISON) && second.hasEffect(MobEffects.POISON),
                            "Expected exposure at both range boundaries");
                    first.discard();
                })
                .thenWaitUntil(80, () -> h.assertTrue(mob.action() == SPRAY_END, "Spray exceeded maximum"))
                .thenExecute(() -> {
                    h.assertTrue(!covered.hasEffect(MobEffects.POISON), "Sprayed through a wall");
                    h.assertTrue(second.getEffect(MobEffects.POISON).getDuration() < 25, "Poison refreshed throughout loop");
                })
                .thenSucceed();
    }

    @GameTest(template = FIELD, timeoutTicks = 320)
    public void closeRangeBiteThenStingAndEat(GameTestHelper h) {
        var mob = h.spawn(GARGON_ROCKROACH.get(), 6, 2, 4);
        var cow = h.spawnWithNoFreeWill(TOOTHY_COW.get(), 8, 2, 4);
        cow.setHealth(10);
        // Keep the cow in melee range instead of knocking it into the spray zone.
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mob.action() == BITE, "Expected bite"))
                .thenWaitUntil(7, () -> h.assertTrue(cow.getHealth() == 5, "Bite missed contact"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == STING, "Expected sting after bite"))
                .thenWaitUntil(8, () -> h.assertTrue(!cow.isAlive(), "Sting missed contact"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == EAT, "Ignored the cow's beef"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == FREE && h.getLevel().getEntitiesOfClass(
                        ItemEntity.class, cow.getBoundingBox().inflate(5), item -> item.getItem().is(Items.BEEF)).isEmpty(),
                        "Did not finish eating the beef"))
                .thenExecute(() -> {
                    var beef = new ItemEntity(h.getLevel(), mob.getX() + 1, mob.getY(), mob.getZ(),
                            Items.BEEF.getDefaultInstance());
                    beef.setPickUpDelay(40);
                    h.getLevel().addFreshEntity(beef);
                })
                .thenWaitUntil(() -> h.assertTrue(mob.action() == EAT, "Ignored dropped beef"))
                .thenExecute(() -> {
                    h.assertTrue(mob.mouthFood().is(Items.BEEF) && h.getLevel().getEntitiesOfClass(ItemEntity.class,
                            mob.getBoundingBox().inflate(6), item -> item.getItem().is(Items.BEEF)).isEmpty(),
                            "Beef should be in the mouth only when eating starts");
                    mob.kill();
                    var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(6),
                            item -> item.getItem().is(Items.BEEF));
                    h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                            "Death during eating should return exactly one beef");
                })
                .thenSucceed();
    }
}

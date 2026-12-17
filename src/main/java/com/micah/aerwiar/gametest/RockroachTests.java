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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.micah.aerwiar.entity.ModEntities.GARGON_ROCKROACH;
import static com.micah.aerwiar.entity.rockroach.GargonRockroach.Action.*;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class RockroachTests {
    private static final String FIELD = "gametest/pasture";

    @GameTest(template = FIELD, timeoutTicks = 100)
    public void sprayExposesPlayersButOnlyPassivesSustainIt(GameTestHelper h) {
        var mob = h.spawn(GARGON_ROCKROACH.get(), 5, 2, 4);
        var pig = h.spawnWithNoFreeWill(EntityType.PIG, 10, 2, 4);
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "exposed"));
        player.moveTo(mob.getX() + 7, mob.getY(), mob.getZ());
        h.getLevel().addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mob.action() == SPRAY_LOOP, "No spray loop"))
                .thenExecute(() -> {
                    h.assertTrue(pig.hasEffect(MobEffects.POISON), "Missed the passive target");
                    h.assertTrue(player.hasEffect(MobEffects.CONFUSION) && player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                            && player.hasEffect(MobEffects.WEAKNESS) && player.hasEffect(MobEffects.POISON), "Missing spray effects");
                    h.assertTrue(player.getEffect(MobEffects.CONFUSION).getDuration() == 160
                            && player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() == 100
                            && player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 1
                            && player.getEffect(MobEffects.WEAKNESS).getDuration() == 100
                            && player.getEffect(MobEffects.POISON).getDuration() == 100, "Wrong effect timing or strength");
                    pig.discard();
                })
                .thenWaitUntil(20, () -> h.assertTrue(mob.action() == SPRAY_END, "Player sustained the spray"))
                .thenExecute(() -> h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED))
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

    @GameTest(template = FIELD, timeoutTicks = 100)
    public void closeRangeBiteThenSting(GameTestHelper h) {
        var mob = h.spawn(GARGON_ROCKROACH.get(), 6, 2, 4);
        var pig = h.spawnWithNoFreeWill(EntityType.PIG, 8, 2, 4);
        // Keep the pig in melee range instead of knocking it into the spray zone.
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mob.action() == BITE, "Expected bite"))
                .thenWaitUntil(7, () -> h.assertTrue(pig.getHealth() == 5, "Bite missed contact"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == STING, "Expected sting after bite"))
                .thenWaitUntil(8, () -> h.assertTrue(!pig.isAlive(), "Sting missed contact"))
                .thenSucceed();
    }
}

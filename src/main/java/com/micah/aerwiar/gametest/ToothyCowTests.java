package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.toothycow.CowState;
import com.micah.aerwiar.entity.toothycow.ToothyCow;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.micah.aerwiar.entity.ModEntities.*;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class ToothyCowTests {
    private static final String FIELD = "gametest/pasture";

    @GameTest(template = FIELD)
    public void cowDrops(GameTestHelper h) {
        for (boolean burning : new boolean[]{false, true}) {
            ToothyCow cow = spawnCow(h, burning ? 14 : 6);
            if (burning) cow.igniteForSeconds(5);
            cow.hurt(cow.damageSources().generic(), 40);

            int beef = 0;
            int leather = 0;
            for (ItemEntity drop : h.getLevel().getEntitiesOfClass(ItemEntity.class, cow.getBoundingBox().inflate(1))) {
                ItemStack stack = drop.getItem();
                if (stack.is(burning ? Items.COOKED_BEEF : Items.BEEF)) beef += stack.getCount();
                else if (stack.is(Items.LEATHER)) leather += stack.getCount();
                else h.fail("Unexpected cow drop " + stack);
            }
            h.assertTrue(beef >= 1 && beef <= 3 && leather <= 2, "Incorrect beef or leather count");
        }
        h.succeed();
    }

    @GameTest(template = FIELD, skyAccess = true)
    public void pastureSpawns(GameTestHelper h) {
        var level = h.getLevel();
        var type = TOOTHY_COW.get();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : java.util.List.of(Biomes.PLAINS, Biomes.MEADOW)) {
            var entries = biomes.getHolderOrThrow(key).value().getMobSettings().getMobs(MobCategory.CREATURE).unwrap();
            h.assertTrue(entries.stream().anyMatch(data -> data.type == type && data.minCount == 3
                    && data.maxCount == 6 && data.getWeight().asInt() == 2), "Missing herd in " + key);
        }
        BlockPos pos = h.absolutePos(new BlockPos(6, 2, 4));
        h.runAfterDelay(5, () -> {
            h.assertTrue(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, level.random),
                    "Open grass rejected");
            h.setBlock(6, 1, 4, Blocks.STONE);
            h.assertTrue(!SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, level.random),
                    "Stone accepted");
            h.setBlock(6, 1, 4, Blocks.GRASS_BLOCK);
            h.setBlock(6, 3, 4, Blocks.STONE);
            h.assertTrue(!SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, level.random),
                    "Obstructed spawn accepted");
            h.succeed();
        });
    }

    @GameTest(template = FIELD)
    public void limitedHerdAlarm(GameTestHelper h) {
        ToothyCow victim = h.spawn(TOOTHY_COW.get(), 2, 2, 4);
        ToothyCow distant = h.spawn(TOOTHY_COW.get(), 17, 2, 4);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, 5, 2, 4);
        var neighbours = new java.util.ArrayList<ToothyCow>();
        for (int x = 7; x <= 11; x++) {
            for (int z = 2; z <= 6; z++) neighbours.add(h.spawn(TOOTHY_COW.get(), x, 2, z));
        }
        victim.getRandom().setSeed(43);
        victim.hurt(victim.damageSources().mobAttack(pig), 1);
        long joined = neighbours.stream().filter(c -> c.getTarget() == pig).count();
        h.assertTrue(joined > 0 && joined < neighbours.size(), "Expected only part of the herd to join");
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(pig.position());
        victim.invulnerableTime = 0;
        victim.hurt(victim.damageSources().playerAttack(player), 1);
        h.assertTrue(victim.getTarget() == player && neighbours.stream().allMatch(c -> c.getTarget() == player),
                "The whole local herd should switch to the attacking player");
        h.assertTrue(distant.getTarget() == null, "Herd alert spread beyond the victim's radius");
        h.succeed();
    }

    @GameTest(template = FIELD, timeoutTicks = 240)
    public void looseHerd(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 4);
        ToothyCow neighbour = h.spawnWithNoFreeWill(TOOTHY_COW.get(), 15, 2, 4);
        h.succeedWhen(() -> h.assertTrue(cow.getTarget() == null && cow.state() == CowState.WALKING
                && cow.distanceTo(neighbour) < 8, "Separated cow did not walk back to herd"));
    }

    @GameTest(template = FIELD, timeoutTicks = 160)
    public void unreachableTarget(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 12);
        h.runAfterDelay(5, () -> {
            for (int z = 0; z < 9; z++) {
                for (int y = 2; y <= 5; y++) h.setBlock(7, y, z, Blocks.STONE);
            }
        });
        h.runAfterDelay(130, () -> {
            h.assertTrue(cow.getTarget() == null && !cow.isAggressive() && pig.getHealth() == 10, "Stuck at wall");
            h.succeed();
        });
    }

    @GameTest(template = FIELD)
    public void summonAndEgg(GameTestHelper h) {
        var level = h.getLevel();
        var source = level.getServer().createCommandSourceStack().withLevel(level)
                .withPosition(h.absoluteVec(new Vec3(5.5, 2, 4.5)));
        level.getServer().getCommands().performPrefixedCommand(source, "summon aerwiar:toothy_cow");
        ToothyCow cow = h.findOneEntity(TOOTHY_COW.get());
        h.assertTrue(cow.getHealth() == 30 && cow.getTarget() == null, "Bad initial health or target");
        BlockPos floor = h.absolutePos(new BlockPos(10, 1, 4));
        ItemStack egg = TOOTHY_COW_EGG.get().getDefaultInstance();
        var hit = new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false);
        egg.useOn(new UseOnContext(level, null, InteractionHand.MAIN_HAND, egg, hit));
        h.assertTrue(egg.isEmpty() && level.getEntitiesOfClass(ToothyCow.class, h.getBounds()).size() == 2,
                "Egg did not spawn exactly one cow");
        h.succeed();
    }

    private ToothyCow spawnCow(GameTestHelper h, int x) {
        ToothyCow cow = h.spawn(TOOTHY_COW.get(), x, 2, 4);
        // Keep ambient strolls reproducible while the test entities land.
        cow.getRandom().setSeed(42);
        return cow;
    }

    private Pig provoke(GameTestHelper h, ToothyCow cow, int x) {
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, x, 2, 4);
        h.runAfterDelay(4, () -> {
            cow.hurt(cow.damageSources().mobAttack(pig), 1);
            h.assertTrue(cow.getTarget() == pig, "Attack did not cause immediate retaliation");
        });
        return pig;
    }

    @GameTest(template = FIELD)
    public void biteAtJawClosure(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 4);
        h.onEachTick(() -> {
            if (cow.state() != CowState.BITING) return;
            int age = cow.stateAge();
            if (age < 8) h.assertTrue(pig.getHealth() == 10, "Early bite");
            if (age >= 9) h.assertTrue(pig.getHealth() == 4, "Bite missed or dealt incorrect damage");
            if (age == 12) h.runAfterDelay(15, () -> {
                h.assertTrue(pig.getHealth() == 4, "Duplicate bite during cooldown");
                h.succeed();
            });
        });
    }

    @GameTest(template = FIELD)
    public void dodgeBite(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 4);
        h.onEachTick(() -> {
            if (cow.state() == CowState.BITING && cow.stateAge() == 4) {
                h.moveTo(pig, 7, 2, 4);
                h.runAfterDelay(12, () -> {
                    h.assertTrue(pig.getHealth() == 10 && cow.state() != CowState.BITING, "Bite followed escaping target");
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = FIELD, skyAccess = true, timeoutTicks = 140)
    public void chargeOnce(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 12);
        Pig bystander = h.spawnWithNoFreeWill(EntityType.PIG, 8, 2, 4);
        h.onEachTick(() -> {
            if (cow.state() == CowState.CHARGE_WINDUP) h.assertTrue(pig.getHealth() == 10, "Early charge");
            // The provoking hit pushes the cow back. Set the range once it has stopped moving.
            if (cow.state() == CowState.CHARGE_WINDUP && cow.stateAge() == 18) {
                pig.moveTo(cow.getX() + 14, cow.getY(), cow.getZ());
            }
            if (cow.state() == CowState.RECOVERING && cow.stateAge() == 15) {
                double rise = pig.getY() - cow.getY();
                h.assertTrue(Math.abs(rise - 10) < 0.3, "Full rush should toss target ten blocks, got " + rise);
                h.assertTrue(pig.getHealth() == 2, "Charge damage was not exactly eight");
                h.assertTrue(bystander.getHealth() == 10, "Charge damaged a bystander");
                h.assertTrue(pig.getX() > h.absolutePos(new BlockPos(18, 2, 4)).getX(), "Missing knockback");
                h.succeed();
            }
        });
    }

    @GameTest(template = FIELD)
    public void interruptedBite(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 4);
        Pig newcomer = h.spawnWithNoFreeWill(EntityType.PIG, 7, 2, 4);
        h.onEachTick(() -> {
            if (cow.state() == CowState.BITING && cow.stateAge() == 5) {
                cow.hurt(cow.damageSources().mobAttack(newcomer), 2);
                h.runAfterDelay(8, () -> {
                    h.assertTrue(cow.getTarget() == newcomer && pig.getHealth() == 10 && newcomer.getHealth() == 10,
                            "Interrupted bite hit the old or replacement target");
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = FIELD)
    public void aimDuringWindup(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 12);
        h.onEachTick(() -> {
            if (cow.state() == CowState.CHARGE_WINDUP && cow.stateAge() == 3) h.moveTo(pig, 12, 2, 7);
            if (cow.state() == CowState.CHARGING) {
                Vec3 toPig = pig.position().subtract(cow.position()).multiply(1, 0, 1).normalize();
                h.assertTrue(Vec3.directionFromRotation(0, cow.getYRot()).dot(toPig) > 0.999,
                        "Launched at the old position");
                h.succeed();
            }
        });
    }

    @GameTest(template = FIELD)
    public void steerDuringCharge(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 12);
        h.onEachTick(() -> {
            if (cow.state() == CowState.CHARGING) {
                if (cow.stateAge() == 3) h.moveTo(pig, 12, 2, 7);
                h.assertTrue(Math.abs(Mth.wrapDegrees(cow.getYRot() - cow.yRotO)) <= 5.01F, "Snapped to target");
            }
            h.assertTrue(cow.state() != CowState.CHARGE_TURN, "Small correction caused a full pivot");
            if (cow.state() == CowState.RECOVERING) {
                h.assertTrue(pig.getHealth() == 2 && cow.getZ() > h.absolutePos(new BlockPos(0, 2, 6)).getZ(),
                        "Failed to curve toward a sidestepping target");
                h.succeed();
            }
        });
    }

    @GameTest(template = FIELD, timeoutTicks = 130)
    public void pivotAndChargeAgain(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 7);
        Pig pig = provoke(h, cow, 16);
        var seen = java.util.EnumSet.noneOf(CowState.class);
        h.onEachTick(() -> {
            seen.add(cow.state());
            if (cow.state() == CowState.CHARGING && cow.stateAge() == 10 && !seen.contains(CowState.CHARGE_TURN)) {
                h.moveTo(pig, 3, 2, 4);
            }
            if (cow.state() == CowState.CHARGE_TURN) {
                h.assertTrue(cow.getDeltaMovement().horizontalDistanceSqr() < 0.001 && pig.getHealth() == 10,
                        "Did not brake safely to turn");
                h.assertTrue(Math.abs(Mth.wrapDegrees(cow.getYRot() - cow.yRotO)) <= 12.01F, "Pivot snapped");
            }
            if (cow.state() == CowState.CHARGING && seen.contains(CowState.CHARGE_TURN)) {
                h.assertTrue(cow.getForward().x < -0.95, "Relaunched before facing target");
            }
            if (cow.state() == CowState.RECOVERING) {
                h.assertTrue(seen.contains(CowState.CHARGE_TURN) && pig.getHealth() == 2, "Failed to turn and hit once");
                h.succeed();
            }
        });
    }

    @GameTest(template = FIELD, timeoutTicks = 150)
    public void sustainedCharge(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 1);
        Pig pig = provoke(h, cow, 11);
        h.onEachTick(() -> {
            if (cow.state() == CowState.CHARGING && cow.stateAge() == 4) h.moveTo(pig, 20.25F, 2, 4.5F);
            if (cow.state() == CowState.RECOVERING) {
                h.assertTrue(pig.getHealth() == 2 && cow.getX() > h.absolutePos(new BlockPos(18, 2, 4)).getX(),
                        "Charge expired before reaching the fleeing target");
                h.succeed();
            }
        });
    }

    @GameTest(template = FIELD)
    public void wallDuringCharge(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 13);
        h.onEachTick(() -> {
            if (cow.state() == CowState.CHARGING && cow.stateAge() == 2) {
                h.setBlock(7, 2, 4, Blocks.STONE);
                h.setBlock(7, 3, 4, Blocks.STONE);
            }
            if (cow.state() == CowState.RECOVERING && cow.stateAge() == 2) {
                h.assertTrue(cow.getX() < h.absolutePos(new BlockPos(7, 2, 4)).getX() && pig.getHealth() == 10, "Wall failed");
                h.runAfterDelay(20, () -> {
                    h.assertTrue(cow.state() == CowState.PURSUING, "Stuck after hitting wall");
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = FIELD)
    public void removalDuringCharge(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 3);
        Pig pig = provoke(h, cow, 11);
        h.onEachTick(() -> {
            if (cow.state() == CowState.CHARGING && cow.stateAge() == 4) {
                pig.discard();
                h.runAfterDelay(4, () -> {
                    h.assertTrue(cow.getTarget() == null && !cow.isAggressive() && cow.state() != CowState.CHARGING,
                            "Target loss left a live charge");
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = FIELD)
    public void protectedPlayers(GameTestHelper h) {
        for (GameType mode : new GameType[]{GameType.CREATIVE, GameType.SPECTATOR}) {
            ToothyCow cow = h.spawn(TOOTHY_COW.get(), 3 + mode.getId(), 2, 4);
            cow.hurt(cow.damageSources().playerAttack(h.makeMockPlayer(mode)), 1);
            h.assertTrue(cow.getTarget() == null, "Retaliated against " + mode);
        }
        h.succeed();
    }

    @GameTest(template = FIELD, timeoutTicks = 160)
    public void chargeBeforeBitingPlayer(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 9);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(cow.getX() + 1.2, cow.getY(), cow.getZ());
        h.runAfterDelay(4, () -> cow.hurt(cow.damageSources().playerAttack(player), 1));
        var seen = java.util.EnumSet.noneOf(CowState.class);
        h.onEachTick(() -> {
            seen.add(cow.state());
            if (cow.state() == CowState.CHARGING) {
                h.assertTrue(seen.contains(CowState.BACKING_UP) && seen.contains(CowState.CHARGE_WINDUP),
                        "Missing run-up or warning");
            }
            if (cow.state() == CowState.RECOVERING) {
                h.assertTrue(player.getHealth() == 12, "Opening charge did not deal eight damage");
                // The stationary mock player is not ticked by the level.
                player.invulnerableTime = 0;
            }
            if (cow.state() == CowState.BITING) {
                h.assertTrue(seen.contains(CowState.CHARGING) && seen.contains(CowState.RECOVERING),
                        "Bite before charge and recovery");
                if (cow.stateAge() >= 9) {
                    h.assertTrue(player.getHealth() == 6, "Missing follow-up bite");
                    h.succeed();
                }
            }
        });
    }

    @GameTest(template = FIELD)
    public void chargeWhenCornered(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 5);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(cow.getX() + 1.2, cow.getY(), cow.getZ());
        player.setYRot(90);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 6; i++) player.tick();
        player.moveTo(cow.getX() + 1.2, cow.getY(), cow.getZ());
        h.assertTrue(player.isBlocking(), "Shield was not raised");
        h.setBlock(4, 2, 4, Blocks.STONE);
        h.setBlock(4, 3, 4, Blocks.STONE);
        h.runAfterDelay(4, () -> cow.hurt(cow.damageSources().playerAttack(player), 1));
        var seen = java.util.EnumSet.noneOf(CowState.class);
        h.onEachTick(() -> {
            seen.add(cow.state());
            if (cow.state() == CowState.RECOVERING) {
                h.assertTrue(!seen.contains(CowState.BACKING_UP) && seen.contains(CowState.CHARGE_WINDUP)
                        && seen.contains(CowState.CHARGING) && player.getHealth() == 12, "Missing short charge");
                double speed = player.getDeltaMovement().y;
                h.assertTrue(speed > 0.78 && speed < 0.82 && player.hurtMarked, "Missing four-block shield launch");
                h.succeed();
            }
        });
    }

    @GameTest(template = FIELD, timeoutTicks = 320)
    public void playerBehindWall(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 4);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(cow.getX() + 9, cow.getY(), cow.getZ());
        for (int z = 0; z < 9; z++) {
            for (int y = 2; y <= 5; y++) h.setBlock(9, y, z, Blocks.STONE);
        }
        cow.hurt(cow.damageSources().playerAttack(player), 1);
        h.runAfterDelay(260, () -> {
            h.assertTrue(cow.getTarget() == player && cow.isAggressive(), "Forgot player behind a wall");
            h.assertTrue(player.getHealth() == 20, "Attack went through the wall");
            player.setHealth(0);
        });
        h.runAfterDelay(265, () -> {
            CompoundTag tag = cow.saveWithoutId(new CompoundTag());
            h.assertTrue(cow.getTarget() == null && !cow.isAggressive() && !tag.contains("ToothyCowAnger"),
                    "Still angry after player death");
            h.succeed();
        });
    }

    @GameTest(template = FIELD)
    public void rememberReturningPlayer(GameTestHelper h) {
        var level = h.getLevel();
        ToothyCow cow = spawnCow(h, 5);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "returning"));
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(cow.getX() + 6, cow.getY(), cow.getZ());
        cow.hurt(cow.damageSources().playerAttack(player), 1);
        CompoundTag saved = cow.saveWithoutId(new CompoundTag());
        CompoundTag grudge = saved.getList("ToothyCowAnger", Tag.TAG_COMPOUND).getCompound(0);
        h.assertTrue(grudge.getUUID("Player").equals(player.getUUID())
                && grudge.getLong("Until") == level.getGameTime() + 24000, "Incorrect player or anger deadline");
        // Simulate a chunk reload in the last 40 ticks of the day.
        grudge.putLong("Until", level.getGameTime() + 40);
        cow.discard();
        ToothyCow reloaded = spawnCow(h, 5);
        reloaded.readAdditionalSaveData(saved);
        h.runAfterDelay(12, () -> {
            h.assertTrue(reloaded.getTarget() == null, "Pursuing an absent player");
            level.addNewPlayer(player);
        });
        h.runAfterDelay(26, () -> h.assertTrue(reloaded.getTarget() == player, "Forgot returning player"));
        h.runAfterDelay(44, () -> {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            h.assertTrue(reloaded.getTarget() == null && !reloaded.isAggressive(), "Reacquisition renewed anger");
            h.succeed();
        });
    }

    @GameTest(template = FIELD, timeoutTicks = 220)
    public void restCycle(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 6);
        h.runAfterDelay(4, () -> cow.tickCount += 3100);
        h.onEachTick(() -> {
            if (cow.state() == CowState.RESTING && cow.stateAge() == 4) {
                h.assertTrue(cow.getEyeHeight() < 1 && cow.getBbHeight() < 1.2F, "Standing hitbox while resting");
                cow.push(0.2, 0, 0);
                h.runAfterDelay(6, () -> h.assertTrue(cow.state() == CowState.STANDING_UP, "Did not wake up"));
                h.runAfterDelay(50, () -> {
                    h.assertTrue(cow.state() != CowState.STANDING_UP && cow.getTarget() == null
                            && cow.getEyeHeight() > 1.3F && cow.getBbHeight() > 1.5F, "Stuck standing up");
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = FIELD, timeoutTicks = 180)
    public void attackInterruptsRest(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 6);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, 9, 2, 4);
        h.runAfterDelay(4, () -> cow.tickCount += 3100);
        h.onEachTick(() -> {
            if (cow.state() == CowState.RESTING) {
                cow.hurt(cow.damageSources().mobAttack(pig), 1);
                h.assertTrue(cow.state() == CowState.PURSUING && cow.getTarget() == pig, "Rest blocked retaliation");
            }
            if (cow.state() == CowState.BITING && pig.getHealth() == 4) h.succeed();
        });
    }

    @GameTest(template = FIELD, timeoutTicks = 160)
    public void ambientGesture(GameTestHelper h) {
        ToothyCow cow = spawnCow(h, 6);
        h.runAfterDelay(4, () -> cow.tickCount += 610);
        h.onEachTick(() -> {
            if ((cow.state() == CowState.LOOKING || cow.state() == CowState.ANGRY) && cow.stateAge() == 3) {
                CowState gesture = cow.state();
                int duration = gesture == CowState.LOOKING ? 60 : 30;
                h.runAfterDelay(duration - 6, () -> h.assertTrue(cow.state() == gesture && !cow.isAggressive(),
                        "Interrupted idle gesture"));
                h.runAfterDelay(duration, () -> {
                    h.assertTrue(cow.getTarget() == null && cow.state() != gesture, "Gesture replayed or provoked attack");
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = FIELD)
    public void spontaneousWarning(GameTestHelper h) {
        var level = h.getLevel();
        ToothyCow cow = spawnCow(h, 5);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "nearby"));
        player.moveTo(cow.getX() + 5, cow.getY(), cow.getZ());
        level.addNewPlayer(player);
        try {
            player.setGameMode(GameType.SURVIVAL);
            // Fast-forward the check interval, leaving the production roll and target filters in place.
            cow.getRandom().setSeed(42);
            for (int i = 0; i < 300 && cow.getTarget() == null; i++) {
                cow.tickCount += 241;
                cow.tick();
            }
            h.assertTrue(cow.getTarget() == player && cow.state() == CowState.WARNING, "Missing spontaneous warning");
        } finally {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }
}

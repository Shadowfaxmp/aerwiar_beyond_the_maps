package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.MaggotloafBlock;
import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.fang.infantry.Fang;
import com.micah.aerwiar.entity.fang.infantry.FangArrow;
import com.micah.aerwiar.entity.fang.FangSpear;
import com.micah.aerwiar.entity.fang.FangSquadronSpawner;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.micah.aerwiar.entity.fang.squadronleader.FangSquadronLeader.Action.*;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class FangTests {
    @GameTest(template = "gametest/pasture", skyAccess = true, timeoutTicks = 120)
    public void infantryClimbsLadderAndWall(GameTestHelper h) {
        for (int y = 2; y < 6; y++) {
            h.setBlock(7, y, 2, Blocks.STONE);
            h.setBlock(7, y, 6, Blocks.STONE);
            h.setBlock(6, y, 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        }
        var ladder = infantry(h, Fang.Role.SWORD, 3, 2);
        var wall = infantry(h, Fang.Role.SWORD, 3, 6);
        ladder.removeAllGoals(goal -> true);
        wall.removeAllGoals(goal -> true);
        h.runAfterDelay(2, () -> {
            climb(h, ladder, 2);
            climb(h, wall, 6);
        });
        h.succeedWhen(() -> {
            h.assertTrue(ladder.onGround() && ladder.blockPosition().equals(h.absolutePos(new BlockPos(7, 6, 2))),
                    "Infantry didn't reach the ladder landing");
            h.assertTrue(wall.onGround() && wall.blockPosition().equals(h.absolutePos(new BlockPos(7, 6, 6))),
                    "Infantry didn't reach the wall top");
        });
    }

    private static void climb(GameTestHelper h, Fang fang, int z) {
        var path = fang.getNavigation().createPath(h.absolutePos(new BlockPos(7, 6, z)), 0);
        h.assertTrue(path != null && path.canReach(), "No ascent to the platform at z=" + z);
        h.assertTrue(java.util.stream.IntStream.range(0, path.getNodeCount())
                .anyMatch(i -> path.getNodePos(i).equals(h.absolutePos(new BlockPos(6, 4, z)))),
                "Path missed the climbing face at z=" + z);
        fang.getNavigation().moveTo(path, 1);
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 100)
    public void infantryOpensAndPassesDoor(GameTestHelper h) {
        for (int z = 1; z <= 7; z++) {
            for (int y = 2; y <= 4; y++) h.setBlock(6, y, z, Blocks.STONE);
        }
        var door = h.absolutePos(new BlockPos(6, 2, 4));
        var oak = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        h.getLevel().setBlock(door, oak, 2);
        h.getLevel().setBlock(door.above(), oak.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
        var fang = infantry(h, Fang.Role.SWORD, 3, 4);
        var destination = h.absolutePos(new BlockPos(9, 2, 4));
        h.runAfterDelay(2, () -> {
            var path = fang.getNavigation().createPath(destination, 0);
            h.assertTrue(path != null && path.canReach() && java.util.stream.IntStream.range(0, path.getNodeCount())
                    .anyMatch(i -> path.getNodePos(i).equals(door)), "Infantry should route through the closed door");
            fang.getNavigation().moveTo(path, 1);
        });
        h.succeedWhen(() -> {
            h.assertTrue(h.getLevel().getBlockState(door).getValue(DoorBlock.OPEN), "Door is still closed");
            h.assertTrue(destination.closerToCenterThan(fang.position(), 1.5), "Infantry hasn't passed through");
        });
    }

    @GameTest(template = "gametest/pasture", skyAccess = true, batch = "squad_camp", timeoutTicks = 360)
    public void fangSquadronSpawnsTogether(GameTestHelper h) {
        var level = h.getLevel();
        var center = h.absolutePos(new BlockPos(10, 2, 4));
        int count = FangSquadronSpawner.spawnAt(level, center);
        var area = new AABB(center).inflate(5, 12, 5);
        var leaders = level.getEntities(ModEntities.FANG_SQUADRON_LEADER.get(), area, entity -> true);
        var infantry = level.getEntities(ModEntities.FANG.get(), area, entity -> true);
        h.assertTrue(leaders.size() == 1, "Expected one squadron leader");
        h.assertTrue(infantry.size() >= 5 && infantry.size() <= 15 && infantry.size() == count - 1,
                "Expected the entire squad of 5-15 infantry");
        long before = level.getDayTime();
        leaders.getFirst().setPersistenceRequired();
        infantry.forEach(fang -> fang.setPersistenceRequired());
        level.setDayTime(18000);
        h.runAfterDelay(160, () -> {
            var leader = leaders.getFirst();
            long fires = BlockPos.betweenClosedStream(leader.blockPosition().offset(-12, -3, -12),
                    leader.blockPosition().offset(12, 3, 12)).filter(p -> level.getBlockState(p).is(Blocks.CAMPFIRE)).count();
            h.assertTrue(fires == 1, "Expected one fire for the squad, found " + fires);
            h.assertTrue(infantry.stream().filter(Fang::buildsCamp).count() == 1, "Expected a single camp builder");
            h.assertTrue(infantry.stream().anyMatch(fang -> fang.isAggressive() && fang.getTarget() == null
                    && fang.weaponVisible() && !fang.isSeated()), "Expected an armed lookout");
            var chicken = h.spawn(EntityType.CHICKEN, 7, 2, 4);
            chicken.setNoAi(true);
            chicken.moveTo(leader.getX() + 3, leader.getY(), leader.getZ());
            h.startSequence().thenWaitUntil(() -> {
                long hunters = infantry.stream().filter(fang -> fang.getTarget() == chicken).count();
                h.assertTrue(hunters > 0, "Expected a hunter to pursue the chicken");
                h.assertTrue(hunters <= 3 && leader.getTarget() == null, "Hunt alerted the squad");
            }).thenExecute(() -> level.setDayTime(before)).thenSucceed();
        });
    }

    @GameTest(template = "gametest/pasture")
    public void fangRemembersReturningPlayer(GameTestHelper h) {
        var level = h.getLevel();
        var fang = infantry(h, Fang.Role.SWORD, 4, 4);
        var profile = new GameProfile(UUID.randomUUID(), "provoker");
        var player = new FakePlayer(level, profile);
        player.moveTo(fang.getX() + 4, fang.getY(), fang.getZ());
        level.addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        fang.setTarget(player);
        player.discard();
        h.runAfterDelay(5, () -> {
            var saved = fang.saveWithoutId(new CompoundTag());
            fang.discard();
            var restored = ModEntities.FANG.get().create(level);
            restored.load(saved);
            level.addFreshEntity(restored);
            h.runAfterDelay(5, () -> {
                var returning = new FakePlayer(level, profile);
                returning.moveTo(player.position());
                level.addNewPlayer(returning);
                returning.setGameMode(GameType.SURVIVAL);
                h.succeedWhen(() -> {
                    h.assertTrue(restored.getTarget() == returning, "Fang forgot the returning player");
                    returning.discard();
                });
            });
        });
    }

    @GameTest(template = "gametest/pasture", batch = "fang_loaf", timeoutTicks = 170)
    public void squadSurroundsThenAttacksEater(GameTestHelper h) {
        var level = h.getLevel();
        var fang = infantry(h, Fang.Role.SWORD, 14, 4);
        var leader = h.spawn(ModEntities.FANG_SQUADRON_LEADER.get(), 2, 2, 4);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "loaf_holder"));
        player.moveTo(h.absolutePos(new BlockPos(8, 2, 4)), 0, 0);
        level.addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().setItem(10, Aerwiar.MAGGOTLOAF.get().getDefaultInstance());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(fang.distanceTo(player) < 5 && leader.distanceTo(player) < 5,
                        "Squad ignored stowed loaf"))
                .thenExecute(() -> player.setItemInHand(InteractionHand.OFF_HAND, player.getInventory().removeItem(10, 1)))
                .thenWaitUntil(() -> h.assertTrue(fang.distanceTo(player) < 3.5 && leader.distanceTo(player) < 3.5
                        && fang.distanceTo(leader) > 4, "Squad did not encircle holder"))
                .thenExecute(() -> {
                    h.assertTrue(fang.getTarget() == null && leader.getTarget() == null, "Attacked before eating");
                    var pos = player.blockPosition().north();
                    player.getFoodData().setFoodLevel(16);
                    var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos.below(), false);
                    player.getOffhandItem().useOn(new UseOnContext(player, InteractionHand.OFF_HAND, hit));
                    level.getBlockState(pos).useWithoutItem(level, player, hit.withPosition(pos));
                    h.assertTrue(player.getFoodData().getFoodLevel() == 18
                            && level.getBlockState(pos).getValue(MaggotloafBlock.BITES) == 1, "Missing player bite");
                })
                .thenWaitUntil(() -> h.assertTrue(player.getOffhandItem().isEmpty()
                        && fang.getTarget() == player && leader.getTarget() == player, "Squad ignored eater"))
                .thenExecute(player::discard)
                .thenSucceed();
    }

    @GameTest(template = "gametest/pasture", batch = "fang_leftovers", timeoutTicks = 220)
    public void infantryShareOneLoafLimit(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(8, 2, 4));
        var loaf = Aerwiar.MAGGOTLOAF_BLOCK.get().defaultBlockState().setValue(MaggotloafBlock.FANG_LIMIT, 3);
        h.getLevel().setBlockAndUpdate(pos, loaf);
        infantry(h, Fang.Role.SWORD, 3, 4);
        infantry(h, Fang.Role.BOW, 13, 4);
        var leftovers = loaf.setValue(MaggotloafBlock.BITES, 3);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(h.getLevel().getBlockState(pos) == leftovers, "Did not reach three bites"))
                .thenExecuteAfter(80, () -> h.assertTrue(h.getLevel().getBlockState(pos) == leftovers,
                        "Another Fang ate past the shared limit"))
                .thenSucceed();
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 80)
    public void infantryRetaliatesAndCallsLeader(GameTestHelper h) {
        var fang = infantry(h, Fang.Role.SWORD, 4, 4);
        var leader = h.spawn(ModEntities.FANG_SQUADRON_LEADER.get(), 8, 2, 4);
        leader.setNoAi(true);
        var attacker = h.spawn(EntityType.RAVAGER, 5, 2, 4);
        attacker.setNoAi(true);
        h.runAfterDelay(3, () -> fang.hurt(fang.damageSources().mobAttack(attacker), 1));
        h.succeedWhen(() -> {
            h.assertTrue(leader.getTarget() == attacker, "Leader did not assist");
            h.assertTrue(attacker.getHealth() < attacker.getMaxHealth(), "Infantry did not strike");
        });
    }

    @GameTest(template = "gametest/pasture")
    public void rangedInfantryJoinRetaliation(GameTestHelper h) {
        var bow = infantry(h, Fang.Role.BOW, 3, 2);
        var spear = infantry(h, Fang.Role.SPEAR, 3, 6);
        var attacker = h.spawn(EntityType.RAVAGER, 11, 2, 4);
        attacker.setNoAi(true);
        h.assertTrue(!bow.weaponVisible() && !spear.weaponVisible(), "Armed before provocation");
        h.runAfterDelay(3, () -> bow.hurt(bow.damageSources().mobAttack(attacker), 1));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(bow.weaponVisible() && spear.weaponVisible()
                        && spear.getTarget() == attacker, "Squad did not draw together"))
                .thenWaitUntil(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(FangSpear.class,
                        spear.getBoundingBox().inflate(5), s -> s.getOwner() == spear).isEmpty(), "No spear"))
                .thenWaitUntil(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(FangArrow.class,
                        bow.getBoundingBox().inflate(5), a -> a.getOwner() == bow).isEmpty(), "No arrow"))
                .thenWaitUntil(() -> h.assertTrue(attacker.getHealth() < attacker.getMaxHealth(), "Missed"))
                .thenSucceed();
    }

    @GameTest(template = "gametest/pasture", batch = "fang_night", timeoutTicks = 800)
    public void squadSharesFireUntilDawn(GameTestHelper h) {
        var level = h.getLevel();
        long before = level.getDayTime();
        level.setDayTime(1000);
        var fang = infantry(h, Fang.Role.SWORD, 5, 4);
        // Distant players from other test batches can despawn monsters before their first tick.
        fang.setPersistenceRequired();
        float health = fang.getMaxHealth();
        double speed = fang.getAttributeValue(Attributes.MOVEMENT_SPEED);
        fang.setHealth(health / 2);
        var supply = new ItemEntity(level, fang.getX(), fang.getY(), fang.getZ(),
                new net.minecraft.world.item.ItemStack(Items.ROTTEN_FLESH, 2));
        level.addFreshEntity(supply);
        level.setDayTime(18000);
        var leader = h.spawn(ModEntities.FANG_SQUADRON_LEADER.get(), 8, 2, 4);
        leader.setPersistenceRequired();
        h.runAfterDelay(110, () -> {
            var fires = BlockPos.betweenClosedStream(fang.blockPosition().offset(-6, -1, -6),
                    fang.blockPosition().offset(6, 1, 6)).filter(p -> level.getBlockState(p).is(Blocks.CAMPFIRE))
                    .map(BlockPos::immutable).toList();
            level.setDayTime(before);
            h.assertTrue(fires.size() == 1, "Expected one shared fire");
            h.assertTrue(fang.getMaxHealth() < health && fang.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed
                    && fang.getHealth() == fang.getMaxHealth() / 2, "Expected nighttime weakness at half health");
            var fire = fires.getFirst();
            h.assertTrue(!supply.isAlive() && fang.cookingFlesh().getCount() == 1,
                    "Expected infantry to collect two pieces and spend one");
            h.assertTrue(level.getBlockEntity(fire) instanceof CampfireBlockEntity campfire
                    && campfire.getItems().stream().filter(stack -> stack.is(Items.ROTTEN_FLESH)).count() == 2,
                    "Expected both Fangs to cook one portion at the shared fire");
            level.setDayTime(18000);
            level.setBlockAndUpdate(fire, level.getBlockState(fire).setValue(CampfireBlock.LIT, false));
            h.runAfterDelay(5, () -> h.assertTrue(level.getBlockState(fire).getValue(CampfireBlock.LIT),
                    "Fire stayed out"));
        });
        h.runAfterDelay(140, () -> fang.setItemInHand(InteractionHand.OFF_HAND,
                Aerwiar.MAGGOTLOAF.get().getDefaultInstance()));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(fang.activity() == Fang.Activity.SNIFF, "No sniff near cooking flesh"))
                .thenWaitUntil(() -> h.assertTrue(fang.activity() == (fang.isSeated()
                        ? Fang.Activity.SIT_EAT_START : Fang.Activity.EAT_START), "Missing eating start"))
                .thenWaitUntil(() -> h.assertTrue(fang.activity() == (fang.isSeated()
                        ? Fang.Activity.SIT_EAT : Fang.Activity.EAT), "Missing chewing"))
                .thenWaitUntil(() -> h.assertTrue(fang.activity() == (fang.isSeated()
                        ? Fang.Activity.SIT_EAT_END : Fang.Activity.EAT_END), "Missing eating end"))
                .thenWaitUntil(() -> h.assertTrue(fang.activity() == Fang.Activity.WIPE, "No wipe after eating"))
                .thenWaitUntil(() -> h.assertTrue(fang.getUseItem().is(Aerwiar.MAGGOTLOAF.get())
                || leader.getUseItem().is(Aerwiar.MAGGOTLOAF.get()), "No Fang started eating"))
                .thenWaitUntil(() -> {
            var drops = level.getEntitiesOfClass(ItemEntity.class,
                    new AABB(h.absolutePos(new BlockPos(5, 2, 4))).inflate(8));
            h.assertTrue(drops.stream().noneMatch(item -> item.getItem().is(Aerwiar.MAGGOTLOAF.get()))
                    && fang.getOffhandItem().isEmpty() && leader.getOffhandItem().isEmpty(), "Uneaten Maggotloaf");
        }).thenExecute(() -> {
            var zombie = h.spawn(EntityType.ZOMBIE, 6, 2, 6);
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
        }).thenWaitUntil(() -> h.assertTrue(fang.getTarget() instanceof net.minecraft.world.entity.monster.Zombie zombie
                && zombie.getHealth() < zombie.getMaxHealth() && leader.getTarget() == null,
                "Expected infantry to hunt a zombie without calling the leader"))
                .thenExecute(() -> level.setDayTime(1000)).thenExecuteAfter(40, () -> {
            level.setDayTime(before);
            h.assertTrue(fang.getTarget() == null && !fang.isSeated() && !leader.isSeated() && fang.getMaxHealth() == health
                    && fang.getHealth() == health / 2 && fang.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed,
                    "Expected daytime recovery");
        }).thenSucceed();
    }

    private static Fang infantry(GameTestHelper h, Fang.Role role, int x, int z) {
        // Choose the role before adding the entity so its UUID stays stable in the level.
        Fang fang;
        do {
            fang = ModEntities.FANG.get().create(h.getLevel());
        } while (fang.role() != role);
        fang.moveTo(h.absolutePos(new BlockPos(x, 2, z)), 0, 0);
        h.getLevel().addFreshEntity(fang);
        return fang;
    }

    @GameTest(template = "gametest/pasture")
    public void leaderAlertsInfantry(GameTestHelper h) {
        var leader = h.spawn(ModEntities.FANG_SQUADRON_LEADER.get(), 4, 2, 4);
        var fang = h.spawn(ModEntities.FANG.get(), 8, 2, 4);
        var target = h.spawn(EntityType.RAVAGER, 6, 2, 4);
        h.assertTrue(!fang.canAttack(leader) && !leader.canAttack(fang), "Friendly target");
        leader.setTarget(target);
        h.assertTrue(fang.getTarget() == target, "Infantry did not assist");
        h.succeed();
    }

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

    // Nearby squad alerts can redirect the leader during the draw.
    @GameTest(template = "gametest/pasture", batch = "fang_swipe", timeoutTicks = 70)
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

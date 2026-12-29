package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.TotatoVineBlock;
import com.micah.aerwiar.entity.thwap.ThrownTotato;
import net.minecraft.world.damagesource.DamageSource;
import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.thwap.GardenThwap;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.entity.MobSpawnType;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.micah.aerwiar.entity.thwap.GardenThwap.Action.*;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class ThwapTests {
    @GameTest(template = "gametest/pasture")
    public void burlapSackRoundTrip(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "catcher"));
        player.setGameMode(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var mob = h.spawn(ModEntities.GARDEN_THWAP.get(), 7, 2, 5);
        mob.setCustomName(Component.literal("Pip"));
        mob.setHealth(3);
        var input = CraftingInput.of(2, 2, List.of(new ItemStack(Items.STRING), new ItemStack(Items.WHEAT),
                new ItemStack(Items.WHEAT), new ItemStack(Items.STRING)));
        var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel()).orElseThrow();
        var sack = recipe.value().assemble(input, h.getLevel().registryAccess());
        h.assertTrue(sack.is(Aerwiar.BURLAP_SACK.get()), "Wrong sack recipe result");
        player.setItemInHand(hand, sack);
        mob.interact(player, hand);
        h.assertTrue(mob.isRemoved(), "Capture failed");
        for (int i = 2; i <= 16; i++) {
            var next = h.spawn(ModEntities.GARDEN_THWAP.get(), 7, 2, 5);
            next.setCustomName(Component.literal("Thwap " + i));
            next.interact(player, hand);
            h.assertTrue(next.isRemoved(), "Capture failed at " + i);
        }
        var filled = player.getItemInHand(hand);
        var extra = h.spawn(ModEntities.GARDEN_THWAP.get(), 7, 2, 5);
        extra.interact(player, hand);
        h.assertTrue(extra.isAlive() && player.getItemInHand(hand) == filled, "Captured a seventeenth Thwap");
        var ground = h.absolutePos(new BlockPos(5, 1, 5));
        var hit = new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false);
        h.setBlock(5, 2, 5, Blocks.STONE);
        filled.useOn(new UseOnContext(player, hand, hit));
        h.assertTrue(player.getItemInHand(hand) == filled, "Lost Thwap on blocked release");
        h.setBlock(5, 2, 5, Blocks.AIR);
        for (int i = 16; i >= 2; i--) {
            player.getItemInHand(hand).useOn(new UseOnContext(player, hand, hit));
            var batch = h.getLevel().getEntitiesOfClass(GardenThwap.class, new AABB(ground.above()));
            h.assertTrue(batch.size() == 1 && batch.getFirst().getName().getString().equals("Thwap " + i),
                    "Wrong release at " + i);
            batch.getFirst().discard();
        }
        player.getItemInHand(hand).useOn(new UseOnContext(player, hand, hit));
        var released = h.getLevel().getEntitiesOfClass(GardenThwap.class, new AABB(ground.above()));
        h.assertTrue(ItemStack.matches(player.getItemInHand(hand), sack), "Sack not restored");
        h.assertTrue(released.size() == 1 && released.getFirst().getHealth() == 3
                && mob.getCustomName().equals(released.getFirst().getCustomName()), "Thwap state lost");
        h.succeed();
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 120)
    public void wandersWithoutGarden(GameTestHelper h) {
        var mob = h.spawn(ModEntities.GARDEN_THWAP.get(), 7, 2, 5);
        var start = mob.position();
        h.succeedWhen(() -> h.assertTrue(mob.action() == FREE
                && mob.position().subtract(start).horizontalDistanceSqr() > 1, "Thwap never roamed"));
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 120)
    public void raidsGarden(GameTestHelper h) {
        var soil = new BlockPos(7, 1, 5);
        h.setBlock(soil, Blocks.FARMLAND);
        h.setBlock(soil.above(), ((CropBlock) Blocks.CARROTS).getStateForAge(7));
        h.assertTrue(GardenThwap.canSpawn(ModEntities.GARDEN_THWAP.get(), h.getLevel(), MobSpawnType.NATURAL,
                h.absolutePos(new BlockPos(4, 2, 5)), h.getLevel().random), "Garden rejected for spawning");
        var mob = h.spawn(ModEntities.GARDEN_THWAP.get(), 4, 2, 5);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mob.action() == JUMP, "Never jumped on farmland"))
                .thenExecute(() -> h.assertBlockPresent(Blocks.FARMLAND, soil))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == EAT, "Never ate"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.DIRT, soil);
                    h.assertBlockPresent(Blocks.AIR, soil.above());
                }).thenSucceed();
    }

    @GameTest(template = "gametest/pasture", timeoutTicks = 360)
    public void stealsThrowsAndHides(GameTestHelper h) {
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 9; z++) h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
        }
        var mob = h.spawn(ModEntities.GARDEN_THWAP.get(), 7, 2, 5);
        var vine = new BlockPos(10, 2, 5);
        var ripe = Aerwiar.TOTATO_VINE.get().defaultBlockState().setValue(TotatoVineBlock.AGE, 7);
        h.setBlock(vine, ripe);
        h.setBlock(vine.above(), ripe.setValue(TotatoVineBlock.ROOT, false));
        h.setBlock(vine.above(2), ripe.setValue(TotatoVineBlock.ROOT, false));
        h.spawn(ModEntities.GARDEN_THWAP.get(), 5, 2, 3);
        h.spawn(ModEntities.GARDEN_THWAP.get(), 5, 2, 7);
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "gardener")) {
            int hits;
            @Override public boolean hurt(DamageSource source, float amount) {
                if (source.getDirectEntity() instanceof ThrownTotato && source.getEntity() == mob) {
                    h.assertTrue(amount == 1, "Expected half a heart of damage");
                    hits++;
                }
                return true;
            }
        };
        player.moveTo(mob.getX() - 3, mob.getY(), mob.getZ());
        h.getLevel().addNewPlayer(player);
        player.setGameMode(GameType.CREATIVE);
        h.assertTrue(player.isCreative(), "Test player is not creative");
        h.startSequence()
                .thenWaitUntil(() -> {
                    for (int i = 0; i < 3; i++) {
                        h.assertTrue(!TotatoVineBlock.isRipe(h.getBlockState(vine.above(i))),
                                "Never picked totato at height " + (i + 1) + " during " + mob.action() + " at " + mob.position());
                    }
                })
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.GRASS_BLOCK, vine.below());
                    // The first thief can wander while its companions finish picking.
                    mob.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 2, 5))));
                    player.moveTo(mob.getX() - 3, mob.getY(), mob.getZ());
                    player.setGameMode(GameType.SURVIVAL);
                })
                .thenWaitUntil(() -> h.assertTrue(mob.action() == RUN, "Did not flee"))
                .thenWaitUntil(() -> h.assertTrue(player.hits == 1, "Expected one totato hit"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == BURROW, "Did not dig"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == HIDDEN, "Did not hide"))
                .thenExecute(() -> {
                    h.assertTrue(h.getLevel().getBlockState(mob.blockPosition()).is(Aerwiar.THWAP_BURROW_GRASS.get()), "Missing burrow");
                    h.assertTrue(player.hits == 1, "Reused stolen totato");
                    h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                })
                .thenWaitUntil(() -> h.assertTrue(mob.action() == PEEK, "Did not peek"))
                .thenWaitUntil(() -> h.assertTrue(mob.action() == FREE, "Did not emerge"))
                .thenExecute(() -> {
                    h.assertTrue(h.getLevel().isEmptyBlock(mob.blockPosition()), "Burrow remained");
                    h.assertTrue(h.getLevel().getBlockState(mob.blockPosition().below()).is(Blocks.GRASS_BLOCK), "Grass damaged");
                }).thenSucceed();
    }
}

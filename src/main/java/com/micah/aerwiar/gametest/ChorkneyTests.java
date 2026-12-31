package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.chorkney.Chorkney;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class ChorkneyTests {
    // Capture the impulses that the riding client would apply to the vehicle.
    private static final class RiderConnection extends ServerGamePacketListenerImpl {
        Vec3 impulse = Vec3.ZERO;

        RiderConnection(ServerPlayer player) {
            super(player.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override public void send(Packet<?> packet) {
            if (packet instanceof ClientboundSetEntityMotionPacket motion) {
                impulse = new Vec3(motion.getXa(), motion.getYa(), motion.getZa());
            }
        }
    }

    private static Chorkney mount(GameTestHelper h, ItemStack food) {
        var profile = new GameProfile(UUID.randomUUID(), "rider");
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        new RiderConnection(player);
        var mob = h.spawn(ModEntities.CHORKNEY.get(), 5, 2, 5);
        mob.setAge(0);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(Items.HAY_BLOCK));
        player.interactOn(mob, hand);
        h.assertTrue(!mob.isTamed() && !player.getItemInHand(hand).isEmpty(), "Hay must not bypass taming");
        for (int fed = 1; fed <= 12 && !mob.isTamed(); fed++) {
            player.setItemInHand(hand, food.copy());
            player.interactOn(mob, hand);
            h.assertTrue(player.getItemInHand(hand).isEmpty(), "Each feeding should consume one fish");
            h.assertTrue(fed >= 5 || !mob.isTamed(), "Taming requires at least five fish");
        }
        h.assertTrue(mob.isTamed(), "Twelve fish should always tame a Chorkney");
        player.interactOn(mob, hand);
        h.assertTrue(!mob.isVehicle(), "Missing saddle");
        mob.setHealth(mob.getMaxHealth() - 1);
        player.setItemInHand(hand, new ItemStack(Aerwiar.PONKFIN.get()));
        player.interactOn(mob, hand);
        h.assertTrue(mob.getHealth() == mob.getMaxHealth() && player.getItemInHand(hand).isEmpty(),
                "A tamed Chorkney should eat Ponkfin to heal");
        player.setItemInHand(hand, new ItemStack(Items.SADDLE));
        player.interactOn(mob, hand);
        h.assertTrue(mob.isSaddled() && player.getItemInHand(hand).isEmpty() && !mob.isVehicle(),
                "Using a saddle should equip it without mounting");
        player.interactOn(mob, hand);
        h.assertTrue(mob.getControllingPassenger() == player, "Saddled rider should steer");
        return mob;
    }

    @GameTest(template = "gametest/pasture")
    public void waterRunEndsWhenForwardReleased(GameTestHelper h) {
        for (int x = 4; x <= 6; x++) {
            for (int z = 4; z <= 6; z++) h.setBlock(x, 2, z, Blocks.WATER);
        }
        var mob = mount(h, new ItemStack(Aerwiar.PONKFIN.get()));
        mob.setPos(mob.position().add(0, 0.5, 0));
        double surface = mob.getY();
        var rider = (ServerPlayer)mob.getControllingPassenger();
        rider.setPlayerInput(0, 1, false, false);
        rider.setKnownMovement(new Vec3(0, 0, 0.7));
        float walk = mob.getRiddenSpeed(rider);
        h.assertTrue(mob.canSprint() && !mob.canStandOnFluid(Fluids.WATER.defaultFluidState()),
                "Forward alone should walk even with leftover momentum");
        rider.setSprinting(true);
        h.assertTrue(walk > 0 && walk < mob.getRiddenSpeed(rider), "Sprinting should increase ridden speed");
        h.runAfterDelay(3, () -> {
            h.assertTrue(mob.isInWater() && mob.isVehicle() && mob.canStandOnFluid(Fluids.WATER.defaultFluidState()),
                    "Forward run should support mount on water");
            rider.setPlayerInput(0, 0, false, false);
            h.runAfterDelay(2, () -> {
                h.assertTrue(!mob.isVehicle() && mob.isSaddled() && mob.getY() < surface,
                        "Stopping must sink the mount and eject only the rider");
                h.succeed();
            });
        });
    }

    @GameTest(template = "gametest/pasture")
    public void heldGlide(GameTestHelper h) {
        var mob = mount(h, new ItemStack(Items.COD));
        h.setBlock(5, 5, 5, Blocks.STONE);
        mob.setPos(mob.position().add(0, 4, 0));
        h.runAfterDelay(2, () -> {
            mob.setPos(mob.position().add(3, -0.5, 0));
            var rider = (ServerPlayer)mob.getControllingPassenger();
            rider.setPlayerInput(0, 1, true, false);
            mob.handleStartJump(100);
            var flap = ((RiderConnection)rider.connection).impulse;
            h.assertTrue(flap.horizontalDistance() > 0 && flap.y > 0, "Forward air jump should boost and lift");
            h.runAfterDelay(9, () -> {
                h.assertTrue(mob.motion() == Chorkney.Motion.GLIDE, "Holding jump should glide even near takeoff");
                mob.handleStopJump();
                mob.setPos(mob.position().add(0, -2, 0));
                h.runAfterDelay(2, () -> {
                    h.assertTrue(mob.motion() == Chorkney.Motion.AIR, "Release should close wings even below the ledge");
                    mob.ejectPassengers();
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "gametest/pasture")
    public void repeatedAirJumps(GameTestHelper h) {
        h.setBlock(5, 1, 5, Blocks.STONE);
        var mob = mount(h, new ItemStack(Items.COD));
        mob.handleStartJump(100);
        h.assertTrue(mob.motion() == Chorkney.Motion.JUMP_START, "Ground jump");
        var connection = (RiderConnection)((ServerPlayer)mob.getControllingPassenger()).connection;
        double launch = connection.impulse.y;
        // Simulate the vehicle positions normally sent by the riding client.
        mob.setPos(mob.position().add(0, 2, 0));
        mob.handleStopJump();
        h.runAfterDelay(8, () -> {
            float available = mob.boost();
            mob.handleStartJump(100);
            mob.handleStopJump();
            double first = connection.impulse.y;
            h.assertTrue(first > 0 && first < launch && Math.abs(first - launch * available) < 0.001,
                    "Air jump should match the reduced boost meter");
            h.runAfterDelay(7, () -> {
                float before = mob.boost();
                connection.impulse = Vec3.ZERO;
                mob.handleStartJump(100);
                mob.handleStopJump();
                h.assertTrue(connection.impulse == Vec3.ZERO && mob.boost() == before,
                        "Pressing jump during a closed-wing flap must neither lift nor spend boost");
            });
            h.runAfterDelay(8, () -> {
                mob.handleStartJump(100);
                mob.handleStopJump();
                h.assertTrue(mob.motion() == Chorkney.Motion.FLAP_CLOSED && connection.impulse.y > 0
                        && connection.impulse.y < first, "Next flap should lift as soon as the previous one ends");
                h.runAfterDelay(48, () -> {
                    h.assertTrue(mob.boost() == 1F, "Boost should recover in midair");
                    mob.handleStartJump(100);
                    h.assertTrue(connection.impulse.y == launch, "Recovered jump should have full power");
                    mob.ejectPassengers();
                    h.succeed();
                });
            });
        });
    }
}

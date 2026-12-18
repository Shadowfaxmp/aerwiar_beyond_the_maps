package com.micah.aerwiar.entity.fang;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Comparator;
import java.util.EnumSet;

@EventBusSubscriber(modid = Aerwiar.MODID)
public final class FangLoafGoal extends Goal {
    private final AbstractFang fang;
    private Player carrier;
    private Vec3 offset;
    private long expires;
    private ItemEntity drop;
    private int nextSearch;
    private int nextPath;
    private boolean running;

    FangLoafGoal(AbstractFang fang) {
        this.fang = fang;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 10 != 0) return;
        for (Player player : level.players()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
            boolean held = player.isHolding(Aerwiar.MAGGOTLOAF.get());
            if (held || player.getInventory().contains(stack -> stack.is(Aerwiar.MAGGOTLOAF.get()))) {
                react(player, held, false);
            }
        }
    }

    public static void onBite(Player player) {
        if (!player.isCreative() && !player.isSpectator()) react(player, true, true);
    }

    private static void react(Player player, boolean held, boolean eaten) {
        double radius = Math.max(MobConfigs.FANG.get().behavior().maggotloaf().noticeRadiusBlocks(),
                MobConfigs.FANG_SQUADRON_LEADER.get().behavior().maggotloaf().noticeRadiusBlocks());
        var group = player.level().getEntitiesOfClass(AbstractFang.class, player.getBoundingBox().inflate(radius),
                fang -> {
                    var settings = fang.loafSettings();
                    if (!fang.canAttack(player) || fang.isNoAi() || !fang.closerThan(player, settings.noticeRadiusBlocks())) return false;
                    if (eaten) return settings.attackEaters();
                    return fang.getTarget() == null && (held ? settings.surroundHolders() : settings.approachCarriers());
                });
        // One witness draws the whole nearby squad. A stowed loaf attracts only direct observers.
        if (held && group.stream().noneMatch(fang -> fang.hasLineOfSight(player))) return;
        group.sort(Comparator.comparingInt(AbstractFang::getId));
        for (int i = 0; i < group.size(); i++) {
            var fang = group.get(i);
            if (eaten) {
                fang.assignTarget(player);
                continue;
            }
            var goal = fang.loafGoal;
            if (!held && (!fang.hasLineOfSight(player) || goal.hasCarrier() && goal.offset != null)) continue;
            double angle = 2 * Math.PI * i / group.size();
            goal.offset = held ? new Vec3(Math.cos(angle), 0, Math.sin(angle)).scale(fang.loafSettings().circleRadiusBlocks()) : null;
            goal.carrier = player;
            goal.expires = player.level().getGameTime() + 10;
        }
    }

    private boolean hasCarrier() {
        return carrier != null && fang.level().getGameTime() < expires && carrier.level() == fang.level()
                && carrier.isAlive() && fang.canAttack(carrier);
    }

    boolean isRunning() { return running; }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public boolean canUse() {
        if (!fang.canCamp()) return false;
        if (hasCarrier()) return true;
        if (!fang.loafSettings().eatEnabled()) return false;
        if (!fang.getOffhandItem().isEmpty()) return fang.getOffhandItem().is(Aerwiar.MAGGOTLOAF.get())
                && !(fang.eatsSeated() && fang.isSeated());
        if (fang.tickCount < nextSearch) return false;
        nextSearch = fang.tickCount + 10;
        double radius = fang.loafSettings().searchRadiusBlocks();
        drop = fang.level().getEntitiesOfClass(ItemEntity.class, fang.getBoundingBox().inflate(radius),
                item -> item.isAlive() && item.getItem().is(Aerwiar.MAGGOTLOAF.get())
                        && fang.closerThan(item, radius) && fang.hasLineOfSight(item))
                .stream().min(Comparator.comparingDouble(fang::distanceToSqr)).orElse(null);
        return drop != null && !canEatInPlace();
    }

    private boolean canEatInPlace() {
        return fang.isSeated() && fang.eatsSeated() && drop != null && drop.isAlive()
                && drop.getItem().is(Aerwiar.MAGGOTLOAF.get())
                && fang.closerThan(drop, fang.loafSettings().pickupRangeBlocks());
    }

    void eatAtCamp() {
        if (!fang.loafSettings().eatEnabled() || fang.isUsingItem()) return;
        if (fang.getOffhandItem().is(Aerwiar.MAGGOTLOAF.get())) {
            fang.startUsingItem(InteractionHand.OFF_HAND);
        } else if (fang.getOffhandItem().isEmpty() && canEatInPlace() && fang.hasLineOfSight(drop)) {
            takeLoaf();
        }
    }

    void stopEating() {
        if (fang.getUseItem().is(Aerwiar.MAGGOTLOAF.get())) fang.stopUsingItem();
    }

    private void takeLoaf() {
        fang.take(drop, 1);
        var stack = drop.getItem().copy();
        fang.setItemInHand(InteractionHand.OFF_HAND, stack.split(1));
        if (stack.isEmpty()) drop.discard();
        else drop.setItem(stack);
        drop = null;
        fang.getNavigation().stop();
        fang.startUsingItem(InteractionHand.OFF_HAND);
    }

    @Override
    public boolean canContinueToUse() {
        return fang.canCamp() && (hasCarrier() || fang.loafSettings().eatEnabled()
                && (fang.getOffhandItem().is(Aerwiar.MAGGOTLOAF.get())
                || drop != null && drop.isAlive() && drop.getItem().is(Aerwiar.MAGGOTLOAF.get())
                && fang.closerThan(drop, fang.loafSettings().searchRadiusBlocks()) && fang.hasLineOfSight(drop)));
    }

    @Override public void start() {
        running = true;
        nextPath = fang.tickCount;
    }

    @Override
    public void stop() {
        running = false;
        drop = null;
        carrier = null;
        fang.getNavigation().stop();
        stopEating();
    }

    @Override
    public void tick() {
        var settings = fang.loafSettings();
        if (fang.getOffhandItem().is(Aerwiar.MAGGOTLOAF.get()) && settings.eatEnabled()) {
            fang.getNavigation().stop();
            if (!fang.isUsingItem()) fang.startUsingItem(InteractionHand.OFF_HAND);
        } else if (hasCarrier()) {
            drop = null;
            fang.getLookControl().setLookAt(carrier, 30, 30);
            Vec3 dest = offset == null ? carrier.position() : carrier.position().add(offset);
            double tolerance = offset == null ? settings.circleRadiusBlocks() : 0.85;
            if (fang.position().subtract(dest).horizontalDistanceSqr() <= tolerance * tolerance) fang.getNavigation().stop();
            else if (fang.tickCount >= nextPath) {
                nextPath = fang.tickCount + 10;
                var path = fang.getNavigation().createPath(BlockPos.containing(dest), 0);
                fang.getNavigation().moveTo(path, settings.speedMultiplier());
            }
        } else if (drop != null && drop.isAlive() && fang.getOffhandItem().isEmpty()) {
            fang.getLookControl().setLookAt(drop);
            if (fang.closerThan(drop, settings.pickupRangeBlocks())) {
                takeLoaf();
            } else if (fang.tickCount >= nextPath) {
                nextPath = fang.tickCount + 10;
                fang.getNavigation().moveTo(drop, settings.speedMultiplier());
            }
        }
    }
}

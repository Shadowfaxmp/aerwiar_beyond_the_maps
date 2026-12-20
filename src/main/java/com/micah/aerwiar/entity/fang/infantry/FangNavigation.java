package com.micah.aerwiar.entity.fang.infantry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

final class FangNavigation extends GroundPathNavigation {
    private final Fang fang;
    private boolean climbing;

    FangNavigation(Fang fang, Level level) {
        super(fang, level);
        this.fang = fang;
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new ClimbEvaluator();
        nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }

    private static Direction support(BlockGetter level, BlockPos feet, FangInfantryConfig.Behavior behavior) {
        var state = level.getBlockState(feet);
        if (state.getBlock() instanceof LadderBlock) {
            return behavior.climbLadders() ? state.getValue(LadderBlock.FACING).getOpposite() : null;
        }
        if (!behavior.climbWalls()) return null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var wall = feet.relative(direction);
            if (level.getBlockState(wall).isFaceSturdy(level, wall, direction.getOpposite())) return direction;
        }
        return null;
    }

    private static final class ClimbEvaluator extends WalkNodeEvaluator {
        @Override
        public int getNeighbors(Node[] neighbors, Node from) {
            int count = super.getNeighbors(neighbors, from);
            var type = getCachedPathType(from.x, from.y + 1, from.z);
            if (type != PathType.OPEN && type != PathType.WALKABLE) return count;
            var feet = from.asBlockPos();
            if (support(currentContext.level(), feet, ((Fang) mob).behavior()) == null) return count;
            // Vanilla counts the ladder below as a floor and tries to jump diagonally off it.
            if (currentContext.level().getBlockState(feet).is(BlockTags.CLIMBABLE)) {
                for (int i = count - 1; i >= 0; i--) {
                    if (neighbors[i].y > from.y) neighbors[i] = neighbors[--count];
                }
            }
            var up = getNode(feet.above());
            if (!up.closed) {
                up.type = type;
                up.costMalus = mob.getPathfindingMalus(type);
                neighbors[count++] = up;
            }
            return count;
        }
    }

    private boolean verticalStep() {
        if (isDone()) return false;
        int i = path.getNextNodeIndex();
        return i > 0 && path.getNodePos(i - 1).above().equals(path.getNextNodePos());
    }

    @Override
    protected boolean canUpdatePath() {
        return climbing || super.canUpdatePath();
    }

    @Override
    protected void followThePath() {
        // Ground navigation accepts nearly a block of vertical error, too early to clear a ledge.
        if (verticalStep()) {
            if (fang.getY() >= path.getNextNodePos().getY()) path.advance();
            doStuckDetection(getTempMobPos());
        } else {
            super.followThePath();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (verticalStep()) {
            var next = path.getNextNodePos();
            var direction = support(level, next.below(), fang.behavior());
            if (direction == null || !next.below().closerToCenterThan(fang.position(), 1.25)) {
                stop();
                return;
            }
            climbing = true;
            fang.setClimbing(true);
            fang.resetFallDistance();
            fang.setYRot(direction.toYRot());
            fang.setYBodyRot(fang.getYRot());
            // Cancel the ground controller's jump and keep the body centered in the shaft.
            fang.getMoveControl().setWantedPosition(fang.getX(), fang.getY(), fang.getZ(), 0);
            double speed = fang.behavior().climbSpeedBlocksPerTick();
            fang.setDeltaMovement(Mth.clamp(next.getX() + 0.5 - fang.getX(), -speed, speed),
                    Math.min(speed, next.getY() - fang.getY()),
                    Mth.clamp(next.getZ() + 0.5 - fang.getZ(), -speed, speed));
        } else if (climbing) {
            // Stay level while the ground controller moves the feet over the lip.
            var below = fang.blockPosition().below();
            if (!isDone() && !fang.onGround() && path.getNextNodePos().getY() == fang.getY()
                    && !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                fang.setDeltaMovement(fang.getDeltaMovement().with(Direction.Axis.Y, 0));
            } else {
                finishClimb();
            }
        }
    }

    private void finishClimb() {
        climbing = false;
        fang.setClimbing(false);
    }

    @Override
    public void stop() {
        super.stop();
        finishClimb();
    }
}

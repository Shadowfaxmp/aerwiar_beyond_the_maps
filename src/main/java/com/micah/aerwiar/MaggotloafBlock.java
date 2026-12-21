package com.micah.aerwiar;

import com.micah.aerwiar.entity.fang.FangLoafGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MaggotloafBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty BITES = IntegerProperty.create("bites", 0, 5);
    public static final IntegerProperty FANG_LIMIT = IntegerProperty.create("fang_limit", 1, 6);
    // The unrotated models have their bitten edge on the south side.
    private static final VoxelShape[] SOUTH_SHAPES = {
            Shapes.or(box(1, 0, 3, 15, 6, 13),
                    box(0, 6, 4, 15, 8, 12)),
            Shapes.or(box(1, 0, 3, 15, 6, 13),
                    box(0, 6, 4, 15, 8, 7),
                    box(0, 6, 7, 4, 8, 12),
                    box(11, 6, 7, 15, 8, 12)),
            Shapes.or(box(1, 0, 3, 15, 4, 13),
                    box(1, 4, 3, 15, 5, 8),
                    box(1, 4, 8, 4, 5, 13),
                    box(10, 4, 8, 15, 6, 13),
                    box(10, 5, 3, 15, 6, 8)),
            Shapes.or(box(1, 0, 3, 15, 3, 13),
                    box(1, 3, 3, 7, 4, 7),
                    box(11, 3, 3, 15, 5, 10),
                    box(7, 3, 3, 11, 4, 5)),
            Shapes.or(box(1, 0, 3, 15, 2, 13),
                    box(1, 2, 3, 5, 3, 9),
                    box(5, 2, 3, 15, 3, 6),
                    box(12, 3, 3, 15, 4, 6)),
            Shapes.or(box(1, 0, 3, 15, 1, 13),
                    box(1, 1, 3, 5, 2, 7),
                    box(11, 1, 3, 15, 2, 6))
    };

    private static final VoxelShape[][] SHAPES = buildShapes();

    private static VoxelShape[][] buildShapes() {
        VoxelShape[][] shapes = new VoxelShape[4][];
        shapes[Direction.SOUTH.get2DDataValue()] = SOUTH_SHAPES;
        Direction facing = Direction.SOUTH;
        for (int turn = 1; turn < 4; turn++) {
            VoxelShape[] previous = shapes[facing.get2DDataValue()];
            facing = facing.getClockWise();
            VoxelShape[] rotated = new VoxelShape[previous.length];
            for (int i = 0; i < previous.length; i++) {
                VoxelShape shape = Shapes.empty();
                for (var box : previous[i].toAabbs()) {
                    shape = Shapes.or(shape, Shapes.box(1 - box.maxZ, box.minY, box.minX,
                            1 - box.minZ, box.maxY, box.maxX));
                }
                rotated[i] = shape;
            }
            shapes[facing.get2DDataValue()] = rotated;
        }
        return shapes;
    }

    public MaggotloafBlock() {
        super(Properties.ofFullCopy(Blocks.CAKE).noLootTable());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(BITES, 0).setValue(FANG_LIMIT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BITES, FANG_LIMIT);
    }

    public BlockState freshLoaf(RandomSource random, Direction placerDirection) {
        // The higher of two rolls gives stages 1..6 weights 1, 3, 5, 7, 9, 11.
        int limit = 1 + Math.max(random.nextInt(6), random.nextInt(6));
        return defaultBlockState().setValue(FANG_LIMIT, limit).setValue(FACING, placerDirection.getOpposite());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return freshLoaf(context.getLevel().getRandom(), context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()][state.getValue(BITES)];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isSolid();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.canEat(false)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            player.getFoodData().eat(2, 0.1F);
            for (var effect : Foods.ROTTEN_FLESH.effects()) {
                if (player.getRandom().nextFloat() < effect.probability()) {
                    player.addEffect(effect.effect());
                }
            }
            player.awardStat(Stats.EAT_CAKE_SLICE);
            bite(level, pos, state, player);
            FangLoafGoal.onBite(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void bite(Level level, BlockPos pos, BlockState state, LivingEntity eater) {
        level.gameEvent(eater, GameEvent.EAT, pos);
        level.playSound(null, pos, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 0.7F, 1F);
        if (state.getValue(BITES) == 5) {
            level.removeBlock(pos, false);
            level.gameEvent(eater, GameEvent.BLOCK_DESTROY, pos);
        } else {
            level.setBlockAndUpdate(pos, state.cycle(BITES));
        }
    }
}

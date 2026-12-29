package com.micah.aerwiar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.CommonHooks;

public final class TotatoVineBlock extends IronBarsBlock implements BonemealableBlock {
    public static final MapCodec<TotatoVineBlock> CODEC = simpleCodec(TotatoVineBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_7;
    public static final BooleanProperty ROOT = BooleanProperty.create("root");
    private static final int FLOWERING = 4;
    private static final int RIPE = 7;
    private static final int MAX_HEIGHT = 3;

    public TotatoVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ROOT, true).setValue(AGE, 0));
    }

    @Override
    public MapCodec<TotatoVineBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AGE, ROOT);
    }

    static boolean isSoil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.FARMLAND);
    }

    static boolean canPlantOn(BlockState state) {
        return state.is(Blocks.IRON_BARS) && !state.getValue(WATERLOGGED);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return state.getValue(ROOT) ? isSoil(below) : below.is(this);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            level.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            if (state.getValue(ROOT) || state.getValue(AGE) == RIPE) {
                popResource(level, pos, new ItemStack(Aerwiar.TOTATO.get()));
            }
            level.setBlockAndUpdate(pos, Blocks.IRON_BARS.withPropertiesOf(state));
        }
    }

    private boolean canClimb(LevelReader level, BlockPos pos) {
        return canPlantOn(level.getBlockState(pos.above())) && !level.getBlockState(pos.below(MAX_HEIGHT - 1)).is(this);
    }

    private void climb(ServerLevel level, BlockPos pos) {
        BlockPos above = pos.above();
        level.setBlockAndUpdate(above, withPropertiesOf(level.getBlockState(above))
                .setValue(ROOT, false).setValue(AGE, FLOWERING));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos, 0) < 9 || !state.canSurvive(level, pos)) return;
        int age = state.getValue(AGE);
        if (age < RIPE && CommonHooks.canCropGrow(level, pos, state, random.nextInt(4) == 0)) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
        if (age >= FLOWERING && canClimb(level, pos) && random.nextFloat() < 0.3F) {
            climb(level, pos);
        }
    }

    // Bone meal applied to a ripe section feeds the next growing tip.
    private BlockPos growthTarget(LevelReader level, BlockPos pos) {
        for (int i = 0; i < MAX_HEIGHT; i++, pos = pos.above()) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(this) || !state.canSurvive(level, pos)) break;
            if (state.getValue(AGE) < RIPE || canClimb(level, pos)) return pos;
        }
        return null;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return growthTarget(level, pos) != null;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockPos target = growthTarget(level, pos);
        if (target == null) return;
        BlockState vine = level.getBlockState(target);
        int age = vine.getValue(AGE);
        if (age == RIPE) {
            climb(level, target);
        } else {
            level.setBlockAndUpdate(target, vine.setValue(AGE, Math.min(RIPE, age + 1 + random.nextInt(2))));
        }
    }

    public static BlockPos firstRipeSection(LevelReader level, BlockPos base) {
        for (int i = 0; i < MAX_HEIGHT; i++) {
            BlockPos pos = base.above(i);
            BlockState section = level.getBlockState(pos);
            if (!section.is(Aerwiar.TOTATO_VINE.get())) break;
            if (isRipe(section)) return pos;
        }
        return null;
    }

    public static boolean isRipe(BlockState state) {
        return state.is(Aerwiar.TOTATO_VINE.get()) && state.getValue(AGE) == RIPE;
    }

    public static boolean pick(ServerLevel level, BlockPos pos, Entity picker) {
        BlockState state = level.getBlockState(pos);
        if (!isRipe(state) || !level.setBlockAndUpdate(pos, state.setValue(AGE, FLOWERING))) return false;
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 1);
        level.gameEvent(picker, GameEvent.BLOCK_CHANGE, pos);
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isRipe(state)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && pick(server, pos, player)) {
            popResource(level, pos, new ItemStack(Aerwiar.TOTATO.get(), 1 + level.random.nextInt(2)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

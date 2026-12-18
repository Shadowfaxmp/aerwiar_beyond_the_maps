package com.micah.aerwiar.entity.fang;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.fang.infantry.Fang;
import com.micah.aerwiar.entity.fang.squadronleader.FangSquadronLeader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ModifyCustomSpawnersEvent;

import java.util.ArrayList;

@EventBusSubscriber(modid = Aerwiar.MODID)
public final class FangSquadronSpawner implements CustomSpawner {
    private int nextTick;

    @SubscribeEvent
    public static void register(ModifyCustomSpawnersEvent event) {
        if (event.getLevel().dimension() == Level.OVERWORLD) {
            event.addCustomSpawner(new FangSquadronSpawner());
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Aerwiar.MODID).requires(source -> source.hasPermission(2))
                .then(Commands.literal("spawn_fang_squadron").executes(context -> testSpawn(context.getSource()))));
    }

    private static int testSpawn(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = player.serverLevel();
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            source.sendFailure(Component.literal("Fangs cannot spawn on Peaceful."));
            return 0;
        }
        for (int attempt = 0; attempt < 16; attempt++) {
            var center = patrolCenter(player.blockPosition(), level.random);
            int count = spawnAt(level, center);
            if (count > 0) {
                var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center);
                source.sendSuccess(() -> Component.literal("Spawned 1 Fang Squadron Leader and " + (count - 1)
                        + " infantry at " + pos.toShortString()), true);
                return count;
            }
        }
        source.sendFailure(Component.literal("No room for a squadron. Try open ground in a patrol biome."));
        return 0;
    }

    @Override
    public int tick(ServerLevel level, boolean spawnEnemies, boolean spawnFriendlies) {
        var settings = MobConfigs.FANG_SQUADRON_LEADER.get().spawning();
        if (!spawnEnemies || !settings.enabled() || !level.getGameRules().getBoolean(GameRules.RULE_DO_PATROL_SPAWNING)
                || --nextTick > 0) return 0;

        var random = level.random;
        nextTick = random.nextIntBetweenInclusive(settings.minIntervalTicks(), settings.maxIntervalTicks());
        if (level.getDayTime() / 24000L < settings.firstDay() || !level.isDay()
                || random.nextDouble() >= settings.chance() * DifficultyConfig.current().spawnFrequency()
                || level.players().isEmpty()) return 0;

        var player = level.players().get(random.nextInt(level.players().size()));
        if (player.isSpectator() || level.isCloseToVillage(player.blockPosition(), 2)) return 0;
        return spawnAt(level, patrolCenter(player.blockPosition(), random));
    }

    private static BlockPos patrolCenter(BlockPos origin, RandomSource random) {
        return origin.offset(offset(random), 0, offset(random));
    }

    private static int offset(RandomSource random) {
        return (24 + random.nextInt(24)) * (random.nextBoolean() ? -1 : 1);
    }

    public static int spawnAt(ServerLevel level, BlockPos center) {
        if (!level.hasChunksAt(center.getX() - 10, center.getZ() - 10, center.getX() + 10, center.getZ() + 10)
                || level.getBiome(center).is(BiomeTags.WITHOUT_PATROL_SPAWNS)) return 0;

        var settings = MobConfigs.FANG_SQUADRON_LEADER.get().spawning();
        int size = 1 + level.random.nextIntBetweenInclusive(settings.minInfantry(), settings.maxInfantry());
        var squad = new ArrayList<AbstractFang>(size);
        // Reserve the whole group before adding anyone. The leader is wider than one block.
        for (var column : BlockPos.spiralAround(center, 8, Direction.EAST, Direction.SOUTH)) {
            boolean leader = squad.isEmpty();
            var type = leader ? ModEntities.FANG_SQUADRON_LEADER.get() : ModEntities.FANG.get();
            var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            var state = level.getBlockState(pos);
            if (!level.getWorldBorder().isWithinBounds(pos) || level.getBiome(pos).is(BiomeTags.WITHOUT_PATROL_SPAWNS)
                    || level.getBrightness(LightLayer.BLOCK, pos) > 8
                    || !NaturalSpawner.isValidEmptySpawnBlock(level, pos, state, state.getFluidState(), type)
                    || !Monster.checkAnyLightMonsterSpawnRules(type, level, MobSpawnType.PATROL, pos, level.random)) {
                if (leader) return 0;
                continue;
            }
            var box = type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            if (!level.noCollision(box) || level.containsAnyLiquid(box)
                    || squad.stream().anyMatch(member -> member.getBoundingBox().intersects(box))) {
                if (leader) return 0;
                continue;
            }
            var fang = type.create(level);
            if (fang == null) return 0;
            fang.moveTo(pos, level.random.nextFloat() * 360, 0);
            squad.add(fang);
            if (squad.size() == size) break;
        }
        if (squad.size() < size) return 0;

        for (var fang : squad) {
            if (fang instanceof Fang member) member.joinSquad((FangSquadronLeader) squad.getFirst());
            fang.finalizeSpawn(level, level.getCurrentDifficultyAt(fang.blockPosition()), MobSpawnType.PATROL, null);
            if (!level.addFreshEntity(fang)) {
                squad.forEach(AbstractFang::discard);
                return 0;
            }
        }
        return size;
    }
}

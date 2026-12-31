package com.micah.aerwiar.config;

import com.micah.aerwiar.Aerwiar;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The datapack selects habitats. The server supplies the single source of pack sizes and weights. */
record ConfiguredSpawns(HolderSet<Biome> biomes, EntityType<?> entity) implements BiomeModifier {
    private static final MapCodec<ConfiguredSpawns> CODEC = RecordCodecBuilder.mapCodec(builder -> builder.group(
            Biome.LIST_CODEC.fieldOf("biomes").forGetter(ConfiguredSpawns::biomes),
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(ConfiguredSpawns::entity)
    ).apply(builder, ConfiguredSpawns::new));

    static void register(IEventBus bus) {
        DeferredRegister<MapCodec<? extends BiomeModifier>> types =
                DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Aerwiar.MODID);
        types.register("configured_spawns", () -> CODEC);
        types.register(bus);
    }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || !biomes.contains(biome)) return;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(entity);
        var group = MobConfigs.spawnGroup(id.getPath(), biome);
        if (!id.getNamespace().equals(Aerwiar.MODID) || group == null) {
            Aerwiar.LOGGER.error("Missing Aerwiar spawn settings for {}", id);
            return;
        }
        int weight = DifficultyConfig.current().spawnWeight(group.weight());
        if (group.enabled() && weight > 0) {
            builder.getMobSpawnSettings().addSpawn(entity.getCategory(),
                    new MobSpawnSettings.SpawnerData(entity, weight, group.minGroupSize(), group.maxGroupSize()));
        }
    }

    @Override public MapCodec<? extends BiomeModifier> codec() { return CODEC; }
}

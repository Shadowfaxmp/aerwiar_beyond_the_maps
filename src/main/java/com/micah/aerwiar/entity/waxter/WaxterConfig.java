package com.micah.aerwiar.entity.waxter;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import static com.micah.aerwiar.config.MobSettings.range;

public record WaxterConfig(MobAttributes attributes, Behavior behavior, Spawning spawning,
                           Animations animations) implements MobSettings {
    private static final TagKey<Biome> MUSHROOM_FIELDS = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, "waxter_mushroom_fields"));

    public record Behavior(boolean wanderEnabled, double wanderSpeed, boolean fleeEnabled, double fleeSpeed,
                           int fleeRadiusBlocks, int fleeTicks, boolean hideEnabled) {}
    public record Spawning(SpawnGroup group, SpawnGroup mushroomGroup) {}
    public record Animations(float walkSpeed, float runSpeed, int hurtTicks, int hideTicks, int popUpTicks) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group(); }

    @Override public SpawnGroup spawnGroup(Holder<Biome> biome) {
        return biome.is(MUSHROOM_FIELDS) ? spawning.mushroomGroup() : spawnGroup();
    }

    @Override public void validate() {
        attributes.validate();
        spawnGroup().validate();
        spawning.mushroomGroup().validate("spawning.mushroom_group");
        range("behavior.wander_speed", behavior.wanderSpeed(), 0.1, 4);
        range("behavior.flee_speed", behavior.fleeSpeed(), 0.1, 4);
        range("behavior.flee_radius_blocks", behavior.fleeRadiusBlocks(), 2, 32);
        range("behavior.flee_ticks", behavior.fleeTicks(), 1, 1200);
        range("animations.walk_speed", animations.walkSpeed(), 0.1, 5);
        range("animations.run_speed", animations.runSpeed(), 0.1, 5);
        range("animations.hurt_ticks", animations.hurtTicks(), 1, 100);
        range("animations.hide_ticks", animations.hideTicks(), 1, 100);
        range("animations.pop_up_ticks", animations.popUpTicks(), 1, 100);
    }
}

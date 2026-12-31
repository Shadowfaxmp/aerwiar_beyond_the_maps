package com.micah.aerwiar.config;

import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/** Immutable settings for one species. Only natural spawners need a group. */
public interface MobSettings {
    void validate();

    @Nullable
    default SpawnGroup spawnGroup() {
        return null;
    }

    @Nullable
    default SpawnGroup spawnGroup(Holder<Biome> biome) { return spawnGroup(); }

    record SpawnGroup(boolean enabled, int weight, int minGroupSize, int maxGroupSize) {
        public void validate() { validate("spawning.group"); }

        public void validate(String path) {
            range(path + ".weight", weight, 1, 10000);
            range(path + ".min_group_size", minGroupSize, 1, 64);
            range(path + ".max_group_size", maxGroupSize, minGroupSize, 64);
        }
    }

    static void range(String path, double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(path + " must be in [" + min + ", " + max + "], got " + value);
        }
    }
}

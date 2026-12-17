package com.micah.aerwiar.config;

import com.micah.aerwiar.Aerwiar;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class DifficultyConfig {
    public enum Preset { EASY, NORMAL, HARD, CUSTOM }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.EnumValue<Preset> PRESET = BUILDER
            .comment("Aerwiar difficulty. Only CUSTOM uses the multipliers below.")
            .defineEnum("preset", Preset.NORMAL);
    private static final ModConfigSpec.DoubleValue HEALTH = multiplier("health", 0.1);
    private static final ModConfigSpec.DoubleValue DAMAGE = multiplier("damage", 0);
    private static final ModConfigSpec.DoubleValue SPEED = multiplier("movement_speed", 0.1);
    private static final ModConfigSpec.DoubleValue FREQUENCY = BUILDER
            .comment("Natural spawn weight. Reopen the world for changes to biome lists.")
            .defineInRange("spawn_frequency", 1.0, 0, 10);
    private static final ModConfigSpec.DoubleValue AGGRESSION = multiplier("aggression", 0);
    private static final ModConfigSpec.DoubleValue COOLDOWN = multiplier("attack_cooldown", 0.1);
    private static final ModConfigSpec.DoubleValue EFFECT = multiplier("status_effect_duration", 0);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private static volatile Difficulty current = Difficulty.NORMAL;

    private static ModConfigSpec.DoubleValue multiplier(String name, double min) {
        return BUILDER.defineInRange(name, 1.0, min, 10.0);
    }

    public static Difficulty current() {
        return current;
    }

    static void refresh() {
        current = switch (PRESET.get()) {
            case EASY -> Difficulty.EASY;
            case NORMAL -> Difficulty.NORMAL;
            case HARD -> Difficulty.HARD;
            case CUSTOM -> new Difficulty(value(HEALTH), value(DAMAGE), value(SPEED), value(FREQUENCY),
                    value(AGGRESSION), value(COOLDOWN), value(EFFECT));
        };
    }

    private static double value(ModConfigSpec.DoubleValue setting) {
        double value = setting.getAsDouble();
        if (Double.isFinite(value)) return value;
        Aerwiar.LOGGER.error("Non-finite difficulty multiplier {}. Using 1.0.", setting.getPath());
        return 1;
    }

    private DifficultyConfig() {}
}

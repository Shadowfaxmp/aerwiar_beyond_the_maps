package com.micah.aerwiar.config;

/** Multipliers, independent of Minecraft's world difficulty. */
public record Difficulty(double health, double damage, double movementSpeed, double spawnFrequency,
                         double aggression, double attackCooldown, double statusEffectDuration) {
    public static final Difficulty EASY = new Difficulty(0.8, 0.75, 0.9, 0.5, 0.5, 1.25, 0.75);
    public static final Difficulty NORMAL = new Difficulty(1, 1, 1, 1, 1, 1, 1);
    public static final Difficulty HARD = new Difficulty(1.25, 1.25, 1.1, 1.5, 1.5, 0.8, 1.25);

    public double aggressionChance(double chance) {
        return Math.min(1, aggression * chance);
    }

    public int spawnWeight(int weight) {
        return spawnFrequency == 0 ? 0 : Math.max(1, (int)Math.round(weight * spawnFrequency));
    }

    public int cooldownTicks(int ticks) {
        return Math.max(1, (int)Math.round(ticks * attackCooldown));
    }

    public int effectTicks(int ticks) {
        return statusEffectDuration == 0 ? 0 : Math.max(1, (int)Math.round(ticks * statusEffectDuration));
    }
}

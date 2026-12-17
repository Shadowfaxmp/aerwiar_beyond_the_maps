package com.micah.aerwiar.entity.toothycow;

import net.minecraft.world.level.Level;

/** Distances in blocks, time in server ticks (20 per second). */
final class CowTuning {
    static final double HEALTH = 30, SPEED = 0.22, FOLLOW_RANGE = 24, KNOCKBACK_RESISTANCE = 0.2;
    static final double WANDER_SPEED = 1.0, PURSUIT_SPEED = 1.05;
    static final int HERD_RADIUS = 12, HERD_SPACING = 6;
    static final float HERD_CHANCE = 0.16F;
    static final int HERD_ALERT_COOLDOWN = 200;
    // One roll per cow every 8-12 seconds, mean wait of four minutes with an eligible player.
    static final int CHECK_MIN = 160, CHECK_MAX = 240, NOTICE_RANGE = 12;
    static final float RANDOM_CHANCE = 1F / 24;
    static final int WARNING_TICKS = 18, UNREACHABLE_TICKS = 200, UNSEEN_TICKS = 100;
    static final long PLAYER_ANGER_TICKS = Level.TICKS_PER_DAY;
    static final double PLAYER_PURSUIT_MULTIPLIER = 2.0;

    static final double BITE_REACH = 1.45;
    static final float BITE_DAMAGE = 6;
    static final int BITE_CONTACT = 8, BITE_DURATION = 14, BITE_COOLDOWN = 36;
    // Range for starting a charge. Once running, the cow steers until contact or an obstruction.
    static final double CHARGE_MIN = 5, CHARGE_MAX = 14;
    static final double BACKSTEP_SPEED = 0.16;
    static final int BACKSTEP_LIMIT = 24;
    static final double CHARGE_SPEED = 2.3, CHARGE_KNOCKBACK = 1.15;
    static final float CHARGE_DAMAGE = 8;
    static final int WINDUP = 20, CHARGE_COOLDOWN = 160, RECOVERY = 18;
    // Degrees per tick while moving and while planted, and heading error that triggers a pivot.
    static final float CHARGE_TURN_RATE = 5, PIVOT_TURN_RATE = 12, PIVOT_ANGLE = 75;

    static final int REST_INTERVAL_MIN = 1200, REST_INTERVAL_MAX = 3000;
    static final int REST_MIN = 200, REST_MAX = 500, CHANGE_POSTURE = 40;
    static final int SCAN_DURATION = 60, SHAKE_DURATION = 30;
    static final int FIDGET_MIN = 240, FIDGET_MAX = 600;
    static final float SHAKE_CHANCE = 0.3F;

    private CowTuning() {}
}

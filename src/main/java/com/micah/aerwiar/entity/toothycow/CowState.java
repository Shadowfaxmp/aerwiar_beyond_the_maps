package com.micah.aerwiar.entity.toothycow;

import software.bernie.geckolib.animation.RawAnimation;

public enum CowState {
    IDLE("idle", true),
    WALKING("walk", true),
    LOOKING("look_around", false),
    ALERT("idle", true),
    WARNING("idle", true),
    ANGRY("angry", false),
    LYING_DOWN("lay_down", false),
    RESTING("resting", true),
    STANDING_UP("stand_up", false),
    PURSUING("walk", true),
    BACKING_UP("walk", true),
    CHARGE_WINDUP("angry", false),
    CHARGING("charge", true),
    CHARGE_TURN("walk", true),
    BITING("bite", false),
    RECOVERING("idle", true);

    static final CowState[] BY_ID = values();
    final RawAnimation animation;
    final boolean loop;

    CowState(String clip, boolean loop) {
        String name = "animation.toothy_cow." + clip;
        this.loop = loop;
        this.animation = loop ? RawAnimation.begin().thenLoop(name) : RawAnimation.begin().thenPlayAndHold(name);
    }

    public boolean tracksHead() {
        return this == IDLE || this == WALKING || this == ALERT || this == WARNING || this == PURSUING || this == RECOVERING;
    }

    public float warningPose(float age, int actionTicks) {
        return switch (this) {
            case WARNING -> Math.clamp(age / 4, 0, 1);
            case CHARGE_WINDUP -> Math.clamp((age - actionTicks + 5) / 5, 0, 1);
            default -> 0;
        };
    }

    boolean ambient() {
        return this == IDLE || this == WALKING || this == ALERT;
    }
}

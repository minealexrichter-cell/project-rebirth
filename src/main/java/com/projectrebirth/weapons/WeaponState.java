package com.projectrebirth.weapons;

/** One player's trigger, aim and reload, kept by the server. */
public class WeaponState {
    private static final int NO_RELOAD = -1;
    static final long NONE = -1L;

    boolean triggerHeld;
    boolean aiming;
    /** The game time of the next allowed shot; it stays with the player, so changing weapons does not fire faster. */
    long nextShotTime;
    /** Degrees added to the weapon's spread by the shots of a burst. */
    float extraSpread;
    long reloadEndTime;
    /** The game time from which "too heavy" may be said again. */
    long nextHeavyHint;
    /** The empty click of this press has been heard. */
    boolean clickedEmpty;
    int reloadSlot = NO_RELOAD;
    /** 1.10.0: the kind of rounds the running reload loads. */
    AmmoKind reloadKind = AmmoKind.STANDARD;
    /** 1.10.0: the weapon the spin, charge and swing belong to; another one in hand starts them over. */
    net.minecraft.world.item.Item lastItem;
    /** 1.10.0, SPIN_UP: how far the barrels have spun up, in ticks of a held trigger. */
    float spin;
    /** 1.10.0, CHARGE: the game time the charge began, or NONE. */
    long chargeStart = NONE;
    /** 1.10.0, MELEE: the game time the blow of the swing lands, or NONE. */
    long blowTime = NONE;
    /** 1.10.0, MELEE: the game time of the last blow, and how many blows of a series came before this one. */
    long lastBlowTime = NONE;
    int combo;
    /** 1.10.0: the mount the last weapon was taken from; the next swap starts after it. */
    int lastMount = -1;
    /** 1.10.0, block C: the creature the aim rests on, and for how many ticks; locked on once it is the weapon's lock_ticks. */
    net.minecraft.world.entity.Entity lockTarget;
    int lockTicks;
    /** The game time from which a stream roars again. */
    long nextRoar;
    /** 1.10.0, block G: the game time from which mutants hear this player's shots again (once a second is enough). */
    long nextHeardShot;
    /** 1.10.0, block G: the game time from which the underbarrel launcher fires again. */
    long nextUnderbarrelShot;
    /** 1.10.0, block G: where the light of a weapon flashlight stands, or null. */
    net.minecraft.core.BlockPos flashlight;
    /** The progress last shown on the armor, so that it is sent only when it changes. */
    float shownProgress;

    boolean isReloading() {
        return reloadSlot != NO_RELOAD;
    }

    void stopReload() {
        reloadSlot = NO_RELOAD;
    }

    boolean isCharging() {
        return chargeStart != NONE;
    }

    /** Stops everything a weapon in the hands was doing; the next one starts fresh. */
    void reset() {
        triggerHeld = false;
        aiming = false;
        stopReload();
        extraSpread = 0.0f;
        spin = 0.0f;
        chargeStart = NONE;
        blowTime = NONE;
        lockTarget = null;
        lockTicks = 0;
    }

    /** Nothing to do for this player until the next input. */
    boolean isIdle() {
        return !triggerHeld && !aiming && !isReloading() && extraSpread <= 0.0f && spin <= 0.0f && !isCharging() && blowTime == NONE
                && shownProgress == 0.0f;
    }
}

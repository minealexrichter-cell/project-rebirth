package com.projectrebirth.weapons;

/**
 * The weapon mounts of a power armor (1.10.0, block A): a weapon hangs on the back, and the swap key changes it for the
 * one in the hands. The thigh mount of the first builds was taken out (owner, 2026-11-30; PowerArmorEntity moves its weapon
 * onto the back). Saved by name; new mounts go to the end.
 */
public enum WeaponMount {
    BACK("back");

    public final String id;

    WeaponMount(String id) {
        this.id = id;
    }

    public String translationKey() {
        return "weapon.projectrebirth.mount." + id;
    }

    public static WeaponMount byId(String id) {
        for (WeaponMount mount : values()) {
            if (mount.id.equals(id)) {
                return mount;
            }
        }
        return null;
    }
}

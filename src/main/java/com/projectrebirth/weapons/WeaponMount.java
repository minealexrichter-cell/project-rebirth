package com.projectrebirth.weapons;

/**
 * The two weapon mounts of a power armor (1.10.0, block A): a weapon hangs on the back and one on the right thigh, and
 * the swap key takes the next one into the hands. Saved by name; new mounts go to the end.
 */
public enum WeaponMount {
    BACK("back"),
    THIGH("thigh");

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

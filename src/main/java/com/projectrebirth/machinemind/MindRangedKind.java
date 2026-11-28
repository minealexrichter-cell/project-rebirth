package com.projectrebirth.machinemind;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Factory profiles for ranged frames. */
public enum MindRangedKind {
    ARCHER("mind_archer", 20, 0.28, 0, 20, 2, 5, 1, 1, 28, 18),
    CROSSBOW("mind_crossbow", 24, 0.26, 2, 24, 3, 3, 1, 1, 40, 24),
    RIFLE("mind_rifleman", 30, 0.26, 3, 34, 7, 1, 1, 1, 32, 12),
    AUTOMATIC("mind_automatic", 34, 0.27, 4, 28, 4, 4, 5, 3, 28, 8),
    GATLING("mind_gatling", 62, 0.18, 12, 32, 5, 5, 14, 2, 44, 32),
    STRIDER("mind_strider", 92, 0.37, 10, 34, 5, 2.5, 4, 3, 30, 12);

    private final String id;
    private final Defaults defaults;
    private Settings settings;

    MindRangedKind(String id, double health, double speed, double armor, double range, double damage,
                   double spread, int burst, int interval, int pause, int windup) {
        this.id = id;
        defaults = new Defaults(health, speed, armor, range, damage, spread, burst, interval, pause, windup);
    }

    public String id() {
        return id;
    }

    Settings settings() {
        return settings;
    }

    public static void configure(ModConfigSpec.Builder builder) {
        for (MindRangedKind kind : values()) {
            builder.push(kind.id);
            Defaults d = kind.defaults;
            kind.settings = new Settings(
                    builder.defineInRange("health", d.health, 1.0, 1024.0),
                    builder.defineInRange("speed", d.speed, 0.01, 1.0),
                    builder.defineInRange("armor", d.armor, 0.0, 30.0),
                    builder.defineInRange("range", d.range, 4.0, 64.0),
                    builder.defineInRange("damage", d.damage, 0.0, 100.0),
                    builder.defineInRange("spread", d.spread, 0.0, 30.0),
                    builder.defineInRange("burst", d.burst, 1, 64),
                    builder.defineInRange("intervalTicks", d.interval, 0, 1200),
                    builder.defineInRange("pauseTicks", d.pause, 1, 1200),
                    builder.defineInRange("windupTicks", d.windup, 0, 1200));
            builder.pop();
        }
    }

    private record Defaults(double health, double speed, double armor, double range, double damage, double spread,
                            int burst, int interval, int pause, int windup) {}

    record Settings(ModConfigSpec.DoubleValue health, ModConfigSpec.DoubleValue speed, ModConfigSpec.DoubleValue armor,
                    ModConfigSpec.DoubleValue range, ModConfigSpec.DoubleValue damage, ModConfigSpec.DoubleValue spread,
                    ModConfigSpec.IntValue burst, ModConfigSpec.IntValue interval, ModConfigSpec.IntValue pause,
                    ModConfigSpec.IntValue windup) {}
}

package com.projectrebirth.client.codex;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.config.WastelandConfig;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

final class CodexFacts {
    private static final String PREFIX = "codex.projectrebirth.fact.";

    private CodexFacts() {}

    private static <T> T setting(ModConfigSpec.ConfigValue<T> value) {
        return RebirthConfig.SERVER_SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    static Component text(String key) {
        if (!key.startsWith(PREFIX)) return Component.translatable(key);
        Object[] arguments = switch (key.substring(PREFIX.length())) {
            case "path" -> new Object[] {setting(RebirthConfig.ENVIRONMENT_MIN_CALM_SECONDS) / 60f};
            case "wasteland_stages" -> new Object[] {setting(WastelandConfig.STAGE2_DAY),
                    setting(WastelandConfig.STAGE3_DAY), setting(WastelandConfig.STAGE4_DAY)};
            case "machine_mind" -> new Object[] {setting(WastelandConfig.MIND_MAX_NODES)};
            case "mind_node" -> new Object[] {setting(WastelandConfig.MIND_MODULE_PENALTY),
                    setting(WastelandConfig.MIND_GENERATOR_PENALTY), setting(WastelandConfig.MIND_DRONE_PENALTY)};
            case "mind_stages" -> new Object[] {setting(WastelandConfig.MIND_STAGE_POINTS[0]), setting(WastelandConfig.MIND_STAGE_POINTS[1]),
                    setting(WastelandConfig.MIND_STAGE_POINTS[2]), setting(WastelandConfig.MIND_STAGE_POINTS[3]),
                    setting(WastelandConfig.MIND_POINTS_MOB), setting(WastelandConfig.MIND_POINTS_PLAYER), setting(WastelandConfig.MIND_POINTS_BLOCK),
                    setting(WastelandConfig.MIND_AHEAD)};
            case "base_noise" -> new Object[] {setting(WastelandConfig.EVENT_NOISE_THRESHOLD), setting(WastelandConfig.EVENT_WARNING_SECONDS),
                    setting(WastelandConfig.EVENT_WAVE_GAP)};
            case "behemoth" -> new Object[] {setting(WastelandConfig.BEHEMOTH_HEALTH), setting(WastelandConfig.BEHEMOTH_DAMAGE)};
            case "mind_siege_crab" -> new Object[] {setting(WastelandConfig.MIND_CRAB_HEALTH), setting(WastelandConfig.MIND_CRAB_FLAME_DAMAGE)};
            case "mind_calamity" -> new Object[] {setting(WastelandConfig.MIND_CALAMITY_HEALTH), setting(WastelandConfig.MIND_CALAMITY_CANNON_DAMAGE),
                    setting(WastelandConfig.MIND_CALAMITY_CHARGE) / 20f};
            case "trade" -> new Object[] {setting(WastelandConfig.WANDERERS_OFFERS_MIN), setting(WastelandConfig.WANDERERS_OFFERS_MAX)};
            case "human_body" -> new Object[] {setting(RebirthConfig.HUMAN_TOXIN_NAUSEA), setting(RebirthConfig.HUMAN_TOXIN_WEAKNESS),
                    setting(RebirthConfig.HUMAN_TOXIN_DAMAGE)};
            case "damage_classes" -> damageClasses();
            default -> new Object[0];
        };
        return Component.translatable(key, arguments);
    }

    /** 1.10.0: the multipliers of the four kinds of rounds against the four protection classes. */
    private static Object[] damageClasses() {
        Object[] values = new Object[com.projectrebirth.weapons.AmmoKind.values().length * com.projectrebirth.weapons.ProtectionClass.values().length];
        int i = 0;
        for (com.projectrebirth.weapons.AmmoKind kind : com.projectrebirth.weapons.AmmoKind.values()) {
            for (com.projectrebirth.weapons.ProtectionClass protection : com.projectrebirth.weapons.ProtectionClass.values()) {
                var value = RebirthConfig.versus(true, kind.getSerializedName(), protection.ordinal());
                values[i++] = value == null ? "1" : String.valueOf(setting(value));
            }
        }
        return values;
    }
}

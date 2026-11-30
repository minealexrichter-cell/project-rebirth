package com.projectrebirth.weapons;

import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.factions.Faction;
import com.projectrebirth.factions.FactionData;
import com.projectrebirth.factions.FactionService;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 1.10.0, block C: what the grenades, rockets and flamethrowers of players do to blocks. Bursts break blocks as TNT does
 * (config weapons.explosions.breakBlocks), fire is set on blocks (weapons.fire.igniteBlocks). The land of a faction is wrecked
 * only by its own members, or by its enemies during an active war (the same rule as a raid on its core); in peace nobody
 * else breaks or burns anything there. The damage to creatures is not the explosion's: the weapons count it themselves.
 */
public final class WeaponWreck {
    private WeaponWreck() {
    }

    /** Whether the weapons of this shooter may break or burn the block here. */
    public static boolean mayWreck(Level level, @Nullable UUID shooter, BlockPos pos) {
        MinecraftServer server = level.getServer();
        if (server == null) {
            return false;
        }
        Optional<Faction> land = FactionService.territoryAt(server, level, pos);
        if (land.isEmpty()) {
            return true;
        }
        if (shooter == null) {
            return false;
        }
        if (land.get().isMember(shooter)) {
            return true;
        }
        Optional<Faction> own = FactionData.get(server).of(shooter);
        return own.isPresent() && FactionService.canRaid(server, own.get(), land.get());
    }

    /**
     * A burst: the sound and the smoke always; broken blocks only with a power above 0, with the config switch on and where
     * the shooter may wreck.
     */
    public static Explosion burst(Entity source, @Nullable UUID shooter, Vec3 at, float blockPower) {
        boolean breaks = blockPower > 0.0f && RebirthConfig.WEAPON_EXPLOSIONS_BREAK_BLOCKS.get();
        float power = Math.max(1.0f, blockPower);
        return source.level().explode(source, null, new Calculator(shooter, breaks), at.x, at.y, at.z, power, false,
                breaks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
    }

    /**
     * Sets fire on air blocks around a point, each with the given chance, where fire can stand and the shooter may wreck.
     *
     * @return how many fires were set
     */
    public static int ignite(Level level, @Nullable UUID shooter, BlockPos center, int radius, float chance, RandomSource random) {
        if (!RebirthConfig.WEAPON_FIRE_IGNITES_BLOCKS.get() || level.isClientSide) {
            return 0;
        }
        int set = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            if (random.nextFloat() >= chance || !level.isEmptyBlock(pos) || !BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)
                    || !mayWreck(level, shooter, pos)) {
                continue;
            }
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
            set++;
        }
        return set;
    }

    /** No damage to creatures; blocks only where the shooter may wreck. */
    private static final class Calculator extends ExplosionDamageCalculator {
        private final UUID shooter;
        private final boolean breaks;

        private Calculator(@Nullable UUID shooter, boolean breaks) {
            this.shooter = shooter;
            this.breaks = breaks;
        }

        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter reader, BlockPos pos, BlockState state, float power) {
            return breaks && reader instanceof Level level && mayWreck(level, shooter, pos) && super.shouldBlockExplode(explosion, reader, pos, state, power);
        }

        @Override
        public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
            return false;
        }

        @Override
        public float getKnockbackMultiplier(Entity entity) {
            return 0.0f;
        }
    }
}

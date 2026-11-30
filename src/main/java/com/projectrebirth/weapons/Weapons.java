package com.projectrebirth.weapons;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.powerarmor.PowerArmorEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The rules of the guns, all on the server: a client only reports keys. Only the pilot of a working power armor can shoot,
 * aim or reload, and this is checked at every action. Everyone else can just carry a weapon around.
 * <p>
 * 1.10.0, block A: one logic for every weapon. A weapon is data ({@link WeaponDefinition}): one of the shared ways of
 * firing ({@link WeaponDefinition.FireMethod}) with its numbers, kinds of rounds and weight; its damage is multiplied by
 * what the target is made of ({@link ProtectionClass}). The armor has two weapon mounts and a key that swaps weapons.
 */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID)
public final class Weapons {
    /** How much wider than its box an entity is for a bullet; a little forgiveness for the delay of the network. */
    private static final float HIT_MARGIN = 0.1f;
    private static final ResourceLocation HEAVY_WALK = ProjectRebirth.id("heavy_weapon_walk");
    /** Ticks before an empty weapon can click again, however fast the trigger is pulled. */
    private static final int EMPTY_CLICK_INTERVAL = 5;
    /** How far the noise of a shot carries for the hearing of mutants ({@code LocalEvents}); a blow is quieter. */
    private static final int SHOT_NOISE = 6;
    private static final int BLOW_NOISE = 3;
    /** Weapons that game tests fire another way, by the test player; never filled outside tests. */
    private static final Map<UUID, WeaponDefinition> TEST_DEFINITIONS = new ConcurrentHashMap<>();

    /** What one fired shot or blow did. */
    public record Shot(int pellets, int hits, float damage) {
    }

    /** The weapon a player holds with everything known about it. */
    private record Held(ItemStack stack, WeaponDefinition definition, RebirthConfig.WeaponStats stats) {
        String id() {
            return idOf(stack);
        }

        /** 1.10.0, block F: fed by the energy cells, not by rounds. */
        boolean energy() {
            return isEnergy(definition);
        }
    }

    /** 1.10.0, block F: a weapon whose "rounds" are the energy cells: a magazine of shots filled from their charge. */
    public static boolean isEnergy(WeaponDefinition definition) {
        return definition.ammoItem() instanceof EnergyCellItem;
    }

    /** Energy one shot of this weapon takes from the cells; 0 for a weapon the config does not know. */
    public static int energyPerShot(String weapon) {
        var value = RebirthConfig.ENERGY_PER_SHOT.get(weapon);
        return value == null ? 0 : value.get();
    }

    /** 1.10.0, block F: all the energy in the cells this player carries. */
    public static int carriedEnergy(Player player) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).getItem() instanceof EnergyCellItem) {
                total += EnergyCellItem.charge(inventory.getItem(i));
            }
        }
        return total;
    }

    /** Energy weapons are weaker against players and the power armors they pilot (owner decision 8 of 1.10). */
    private static float pvp(Held held, Entity target) {
        boolean player = target instanceof Player || target instanceof PowerArmorEntity armor && armor.getPilot() != null;
        return held.energy() && player ? RebirthConfig.ENERGY_PVP.get().floatValue() : 1.0f;
    }

    /**
     * 1.10.0, block F: in an electromagnetic storm an energy weapon may fail: the shot (already spent) crackles away. The storm
     * felt is what the shooter feels, so the EMI screen of an armor, which keeps most of it off, protects the weapon too.
     */
    private static boolean emiFault(ServerPlayer player, Held held) {
        if (!held.energy() || !com.projectrebirth.environment.Emi.disturbed(player) || player.getRandom().nextFloat() >= RebirthConfig.ENERGY_EMI_FAULT.get()) {
            return false;
        }
        playAt(player, WeaponRegistry.ENERGY_FAULT.get(), 1.0f, 0.9f + player.getRandom().nextFloat() * 0.2f);
        player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.emi_fault"), true);
        showEffects(player, WeaponShotPayload.Effect.FAULT, List.of(), SHOT_NOISE);
        return true;
    }

    private Weapons() {
    }

    public static Optional<WeaponDefinition> definition(RegistryAccess access, Item item) {
        return access.registryOrThrow(WeaponRegistry.WEAPONS).getOptional(ResourceKey.create(WeaponRegistry.WEAPONS, BuiltInRegistries.ITEM.getKey(item)));
    }

    /** The weapon data this player's hands use: the data pack's, or a test's. */
    public static Optional<WeaponDefinition> definition(Player player, Item item) {
        WeaponDefinition test = TEST_DEFINITIONS.get(player.getUUID());
        return test != null && item instanceof WeaponItem ? Optional.of(test) : definition(player.registryAccess(), item);
    }

    /** For game tests: every weapon in this player's hands works by this data until {@link #clearTestDefinition}. */
    public static void setTestDefinition(Player player, WeaponDefinition definition) {
        TEST_DEFINITIONS.put(player.getUUID(), definition);
    }

    public static void clearTestDefinition(Player player) {
        TEST_DEFINITIONS.remove(player.getUUID());
    }

    /** The config section of a weapon, or null if the item has none. */
    @Nullable
    public static RebirthConfig.WeaponStats statsOf(Item item) {
        return RebirthConfig.weapon(BuiltInRegistries.ITEM.getKey(item).getPath());
    }

    /** How fast a pilot's armor walks compared to normal; lower while aiming. Runs on both sides, since the client moves the armor. */
    public static float aimSpeedMultiplier(Player pilot) {
        RebirthConfig.WeaponStats stats = statsOf(pilot.getMainHandItem().getItem());
        return stats != null && holdsWeapon(pilot) && pilot.getVehicle() instanceof PowerArmorEntity armor && armor.isAimingWeapon()
                ? stats.aimSpeedMultiplier().get().floatValue() : 1.0f;
    }

    /** 1.10.0: a heavy weapon in the hands slows the armor; on a mount it weighs nothing. Both sides. */
    public static float weightSpeedMultiplier(Player pilot) {
        return weight(pilot).speed();
    }

    /** 1.10.0: a heavy weapon in the hands kicks harder (only the pilot's view). */
    public static float weightRecoilMultiplier(Player pilot) {
        return weight(pilot).recoil();
    }

    private static WeaponDefinition.Weight weight(Player pilot) {
        if (!RebirthConfig.WEAPON_WEIGHT_ENABLED.get() || !holdsWeapon(pilot) || !(pilot.getVehicle() instanceof PowerArmorEntity)) {
            return WeaponDefinition.Weight.NONE;
        }
        return definition(pilot, pilot.getMainHandItem().getItem()).map(WeaponDefinition::weight).orElse(WeaponDefinition.Weight.NONE);
    }

    public static int ammoIn(ItemStack stack) {
        return stack.getOrDefault(WeaponRegistry.MAGAZINE.get(), 0);
    }

    public static void setAmmo(ItemStack stack, int rounds) {
        stack.set(WeaponRegistry.MAGAZINE.get(), rounds);
    }

    /** 1.10.0: the kind of the rounds in the magazine; magazines of 1.9 and before hold standard rounds. */
    public static AmmoKind loadedKind(ItemStack stack) {
        return stack.getOrDefault(WeaponRegistry.LOADED_AMMO.get(), AmmoKind.STANDARD);
    }

    public static void setLoadedKind(ItemStack stack, AmmoKind kind) {
        if (kind == AmmoKind.STANDARD) {
            stack.remove(WeaponRegistry.LOADED_AMMO.get());
        } else {
            stack.set(WeaponRegistry.LOADED_AMMO.get(), kind);
        }
    }

    /** 1.10.0: the kind the next reload takes. */
    public static AmmoKind selectedKind(ItemStack stack) {
        return stack.getOrDefault(WeaponRegistry.SELECTED_AMMO.get(), AmmoKind.STANDARD);
    }

    public static void setSelectedKind(ItemStack stack, AmmoKind kind) {
        if (kind == AmmoKind.STANDARD) {
            stack.remove(WeaponRegistry.SELECTED_AMMO.get());
        } else {
            stack.set(WeaponRegistry.SELECTED_AMMO.get(), kind);
        }
    }

    /**
     * 1.10.0: the damage multiplier of a weapon and a kind of rounds against a target: the weapon's own one (config
     * weapons.&lt;id&gt;.versus) times the kind's one (weapons.protection.&lt;kind&gt;). 1 with the system off.
     */
    public static float versus(String weapon, AmmoKind kind, Entity target) {
        return versus(weapon, kind, ProtectionClass.of(target));
    }

    public static float versus(String weapon, AmmoKind kind, ProtectionClass protection) {
        if (!RebirthConfig.WEAPON_PROTECTION_ENABLED.get()) {
            return 1.0f;
        }
        var own = RebirthConfig.versus(false, weapon, protection.ordinal());
        var rounds = RebirthConfig.versus(true, kind.getSerializedName(), protection.ordinal());
        return (float) ((own == null ? 1.0 : own.get()) * (rounds == null ? 1.0 : rounds.get()));
    }

    /**
     * 1.10.0, block B: what the kind of rounds does besides damage to a target it has hurt. Incendiary rounds set the living and
     * the armored living on fire; EMP rounds stun machines for a moment (heavy machines half as long).
     */
    public static void applyKind(Entity target, AmmoKind kind) {
        if (kind == AmmoKind.STANDARD || !RebirthConfig.WEAPON_VARIANTS_ENABLED.get() || !target.isAlive()) {
            return;
        }
        ProtectionClass protection = ProtectionClass.of(target);
        boolean machine = protection == ProtectionClass.MACHINE || protection == ProtectionClass.HEAVY_MACHINE;
        if (kind == AmmoKind.INCENDIARY && !machine && RebirthConfig.WEAPON_INCENDIARY_SECONDS.get() > 0) {
            target.igniteForSeconds(RebirthConfig.WEAPON_INCENDIARY_SECONDS.get());
        } else if (kind == AmmoKind.EMP && machine) {
            int ticks = RebirthConfig.WEAPON_EMP_STUN_TICKS.get();
            WeaponStun.stun(target, protection == ProtectionClass.HEAVY_MACHINE ? ticks / 2 : ticks, true);
        }
    }

    /** Works on both sides; the client only uses it to know what the keys mean. */
    public static boolean isPilotOfWorkingArmor(Player player) {
        return player.isAlive() && player.getVehicle() instanceof PowerArmorEntity armor && armor.isActive() && armor.getPilot() == player;
    }

    /** A weapon of power armor in the main hand (not one of survivors, block E). */
    public static boolean holdsWeapon(Player player) {
        return player.getMainHandItem().getItem() instanceof WeaponItem weapon && !weapon.isSurvivor();
    }

    /** 1.10.0, block E: a weapon of survivors in the main hand. */
    public static boolean holdsSurvivorWeapon(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof WeaponItem weapon && weapon.isSurvivor();
    }

    /** Whether this player may use a weapon of survivors now: on foot or in a body, never from power armor. Both sides. */
    public static boolean maySurvivorUse(Player player) {
        return RebirthConfig.SURVIVOR_WEAPONS_ENABLED.get() && player.isAlive()
                && !player.isSpectator() && !(player.getVehicle() instanceof PowerArmorEntity);
    }

    /** Whether the player may fire the weapon in hand now, whichever kind it is. Both sides; the client only reads its keys by it. */
    public static boolean mayUseHeld(Player player) {
        return holdsWeapon(player) ? isPilotOfWorkingArmor(player) : holdsSurvivorWeapon(player) && maySurvivorUse(player);
    }

    /**
     * 1.10.0, block E: how much the shots of a survivor's weapon spread and kick for this shooter: a human as configured,
     * an artificial body by its class (robots worse, synthetics better). 1 for the weapons of power armor.
     */
    public static float shooterSpread(Player player) {
        if (!holdsSurvivorWeapon(player)) {
            return 1.0f;
        }
        return com.projectrebirth.bodies.BodyRules.bodyClassOf(player)
                .map(body -> RebirthConfig.SURVIVOR_SPREAD_BODY.get(body.id()))
                .map(value -> value.get().floatValue())
                .orElse(RebirthConfig.SURVIVOR_SPREAD_HUMAN.get().floatValue());
    }

    /** A survivor aims while holding the right button, as a bow is drawn. */
    private static boolean survivorAiming(Player player) {
        return player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
    }

    /** The weapon in the main hand if this player may use it now. */
    @Nullable
    private static Held usable(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof WeaponItem weapon) || !(weapon.isSurvivor() ? maySurvivorUse(player) : isPilotOfWorkingArmor(player))) {
            return null;
        }
        RebirthConfig.WeaponStats stats = statsOf(stack.getItem());
        Optional<WeaponDefinition> definition = definition(player, stack.getItem());
        if (stats == null || definition.isEmpty() || isEnergy(definition.get()) && !RebirthConfig.ENERGY_WEAPONS_ENABLED.get()) {
            return null;
        }
        return new Held(stack, definition.get(), stats);
    }

    private static WeaponState state(ServerPlayer player) {
        return player.getData(WeaponRegistry.STATE);
    }

    /** Spin, charge and swing belong to one weapon: with another one in hand they start over. */
    private static void follow(WeaponState state, Held held) {
        if (state.lastItem != held.stack().getItem()) {
            state.lastItem = held.stack().getItem();
            state.spin = 0.0f;
            state.chargeStart = WeaponState.NONE;
            state.blowTime = WeaponState.NONE;
            state.combo = 0;
        }
    }

    /** @return the shot if this press fired one (or a blow landed at once), or null */
    @Nullable
    public static Shot pressTrigger(ServerPlayer player) {
        Held held = usable(player);
        if (held == null) {
            hintTooHeavy(player);
            hintTooSmall(player);
            return null;
        }
        WeaponState state = state(player);
        follow(state, held);
        state.triggerHeld = true;
        state.clickedEmpty = false;
        long now = player.level().getGameTime();
        return switch (held.definition().method()) {
            // the barrels spin up first; the tick fires once they are up
            case SPIN_UP -> state.spin >= spinUpTicks(held) ? fire(player, held) : null;
            case CHARGE -> {
                if (!state.isReloading() && now >= state.nextShotTime && !state.isCharging()) {
                    if (ammoIn(held.stack()) > 0) {
                        state.chargeStart = now;
                        playAt(player, (held.energy() ? WeaponRegistry.RAIL_CHARGE : WeaponRegistry.CHARGE).get(), 0.8f, 1.0f);
                    } else {
                        clickEmpty(player, held, state, now);
                    }
                }
                yield null;
            }
            case MELEE -> startBlow(player, held, state, now);
            default -> fire(player, held);
        };
    }

    /** @return the shot of a charged weapon let go, or null */
    @Nullable
    public static Shot releaseTrigger(ServerPlayer player) {
        WeaponState state = state(player);
        state.triggerHeld = false;
        state.clickedEmpty = false;
        if (!state.isCharging()) {
            return null;
        }
        long start = state.chargeStart;
        state.chargeStart = WeaponState.NONE;
        Held held = usable(player);
        if (held == null || held.definition().method() != WeaponDefinition.FireMethod.CHARGE) {
            return null;
        }
        float charge = chargeOf(held, start, player.level().getGameTime());
        // a tap fires nothing and spends nothing
        return charge >= held.definition().param(WeaponDefinition.Param.MIN_CHARGE) ? fireCharged(player, held, state, charge) : null;
    }

    private static float chargeOf(Held held, long start, long now) {
        int full = Math.max(1, held.definition().ticks(WeaponDefinition.Param.CHARGE_TICKS));
        return Math.min(1.0f, (now - start) / (float) full);
    }

    private static float spinUpTicks(Held held) {
        return Math.max(1, held.definition().ticks(WeaponDefinition.Param.SPIN_UP_TICKS));
    }

    /** @return whether the player is aiming now */
    public static boolean setAiming(ServerPlayer player, boolean aiming) {
        boolean allowed = aiming && usable(player) != null;
        if (aiming && !allowed) {
            hintTooHeavy(player);
        }
        state(player).aiming = allowed;
        showPose(player);
        return allowed;
    }

    public static boolean isAiming(ServerPlayer player) {
        return state(player).aiming;
    }

    /** Tells everyone what the pilot does with the weapon, for the HUD, the slower walk and the poses. */
    private static void showPose(ServerPlayer player) {
        WeaponState state = state(player);
        if (player.getVehicle() instanceof PowerArmorEntity armor) {
            armor.setWeaponPose(state.aiming, state.isReloading() ? state.reloadEndTime : 0L);
        } else if (player.connection.hasChannel(WeaponStatusPayload.TYPE)) {
            // 1.10.0, block E: a survivor's reload is shown on their own screen only
            PacketDistributor.sendToPlayer(player, new WeaponStatusPayload(state.isReloading() ? state.reloadEndTime : 0L));
        }
    }

    /** The spin-up or charge on the armor; sent only when it changes. */
    private static void showProgress(ServerPlayer player, WeaponState state, float progress) {
        // small steps of a running spin or charge are not worth a packet; its start, end and full value are
        if (progress == state.shownProgress || progress > 0.0f && progress < 1.0f && Math.abs(progress - state.shownProgress) < 0.02f) {
            return;
        }
        state.shownProgress = progress;
        if (player.getVehicle() instanceof PowerArmorEntity armor) {
            armor.setWeaponProgress(progress);
        }
    }

    private static void play(ServerPlayer player, String weapon, Function<WeaponRegistry.WeaponSounds, java.util.function.Supplier<SoundEvent>> which) {
        WeaponRegistry.WeaponSounds sounds = WeaponRegistry.sounds(weapon);
        if (sounds != null) {
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), which.apply(sounds).get(), SoundSource.PLAYERS,
                    1.0f, 0.97f + player.getRandom().nextFloat() * 0.06f);
        }
    }

    /** 1.10.0, block G: the shot of the weapon in hand; a suppressor makes it quieter. */
    private static void playShot(ServerPlayer player, Held held) {
        WeaponRegistry.WeaponSounds sounds = WeaponRegistry.sounds(held.id());
        if (sounds != null) {
            boolean quiet = WeaponModding.suppressed(held.stack());
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sounds.shot().get(), SoundSource.PLAYERS,
                    WeaponModding.volume(held.stack()), (quiet ? 1.25f : 0.97f) + player.getRandom().nextFloat() * 0.06f);
        }
    }

    private static void playAt(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static String idOf(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    public static boolean isReloading(ServerPlayer player) {
        return state(player).isReloading();
    }

    /**
     * Someone tried to use a weapon they can only carry. Not said to a pilot of a shut-down armor: that is not about weight.
     *
     * @return whether the hint was shown; it is not repeated for a few seconds
     */
    public static boolean hintTooHeavy(ServerPlayer player) {
        if (!holdsWeapon(player) || player.getVehicle() instanceof PowerArmorEntity) {
            return false;
        }
        WeaponState state = state(player);
        long now = player.level().getGameTime();
        if (now < state.nextHeavyHint) {
            return false;
        }
        state.nextHeavyHint = now + RebirthConfig.WEAPON_HEAVY_HINT_INTERVAL.get();
        player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.too_heavy"), true);
        return true;
    }

    /** 1.10.0, block E: a pilot tried a survivor's gun: the fists of the armor are too big for it. Not repeated for a few seconds. */
    public static boolean hintTooSmall(ServerPlayer player) {
        boolean small = holdsSurvivorWeapon(player) || player.getMainHandItem().is(WeaponRegistry.SURVIVOR_MACHETE.get());
        if (!small || !(player.getVehicle() instanceof PowerArmorEntity)) {
            return false;
        }
        WeaponState state = state(player);
        long now = player.level().getGameTime();
        if (now < state.nextHeavyHint) {
            return false;
        }
        state.nextHeavyHint = now + RebirthConfig.WEAPON_HEAVY_HINT_INTERVAL.get();
        player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.too_small"), true);
        return true;
    }

    /**
     * The optional slower walk with a carried weapon; off by default. The multiplier is a parameter for tests.
     */
    public static void updateHeavyWalk(ServerPlayer player, double multiplier) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        boolean slowed = multiplier < 1.0 && holdsWeapon(player) && !(player.getVehicle() instanceof PowerArmorEntity);
        AttributeModifier current = speed.getModifier(HEAVY_WALK);
        double amount = multiplier - 1.0;
        if (slowed && (current == null || current.amount() != amount)) {
            speed.removeModifier(HEAVY_WALK);
            speed.addTransientModifier(new AttributeModifier(HEAVY_WALK, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!slowed && current != null) {
            speed.removeModifier(HEAVY_WALK);
        }
    }

    /** The kind the next reload takes: the chosen one, or standard with the kinds switched off or unknown to this weapon. */
    private static AmmoKind reloadKind(Held held) {
        AmmoKind kind = selectedKind(held.stack());
        return RebirthConfig.WEAPON_VARIANTS_ENABLED.get() && held.definition().ammoItem(kind) != null ? kind : AmmoKind.STANDARD;
    }

    /** @return whether a reload has started */
    public static boolean startReload(ServerPlayer player) {
        Held held = usable(player);
        WeaponState state = state(player);
        if (held == null) {
            hintTooHeavy(player);
            return false;
        }
        if (!held.definition().usesAmmo()) {
            return false;
        }
        AmmoKind kind = reloadKind(held);
        // a full magazine of another kind is changed for the chosen one
        boolean sameKind = ammoIn(held.stack()) == 0 || loadedKind(held.stack()) == kind;
        if (state.isReloading() || sameKind && ammoIn(held.stack()) >= WeaponModding.magazine(held.stack(), held.stats())) {
            return false;
        }
        Item ammo = held.definition().ammoItem(kind);
        if (held.energy()) {
            // 1.10.0, block F: the cells must hold at least one shot
            if (carriedEnergy(player) < Math.max(1, energyPerShot(held.id()))) {
                player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.no_energy"), true);
                return false;
            }
        } else if (ammo == null || player.getInventory().countItem(ammo) <= 0) {
            player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.no_ammo"), true);
            return false;
        }
        state.chargeStart = WeaponState.NONE;
        state.reloadKind = kind;
        state.reloadSlot = player.getInventory().selected;
        state.reloadEndTime = player.level().getGameTime() + WeaponModding.reloadTicks(held.stack(), held.stats());
        showPose(player);
        play(player, held.id(), WeaponRegistry.WeaponSounds::reload);
        return true;
    }

    /**
     * 1.10.0: the next kind of rounds of the weapon in hand for its next reload (key Alt+R). Only kinds the weapon loads.
     *
     * @return the kind chosen now, or null if nothing changed
     */
    @Nullable
    public static AmmoKind cycleAmmo(ServerPlayer player) {
        Held held = usable(player);
        if (held == null || !RebirthConfig.WEAPON_VARIANTS_ENABLED.get() || held.definition().variants().isEmpty()) {
            return null;
        }
        List<AmmoKind> kinds = new ArrayList<>();
        for (AmmoKind kind : AmmoKind.values()) {
            if (held.definition().ammoItem(kind) != null) {
                kinds.add(kind);
            }
        }
        int at = kinds.indexOf(selectedKind(held.stack()));
        AmmoKind next = kinds.get((at + 1) % kinds.size());
        setSelectedKind(held.stack(), next);
        player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.ammo_selected", Component.translatable(next.translationKey()),
                held.definition().ammoItem(next).getDescription()), true);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
        return next;
    }

    /**
     * 1.10.0: the swap key (X). The weapon in hand goes onto the mount the next weapon comes from; with nothing on the
     * mounts it is put on a free one, and an empty hand just takes the next one. Something that is not a weapon stays in hand.
     *
     * @return whether anything moved
     */
    public static boolean swapMount(ServerPlayer player) {
        if (!RebirthConfig.WEAPON_MOUNTS_ENABLED.get() || !isPilotOfWorkingArmor(player) || !(player.getVehicle() instanceof PowerArmorEntity armor)) {
            return false;
        }
        Inventory inventory = player.getInventory();
        ItemStack hand = inventory.getItem(inventory.selected);
        if (!hand.isEmpty() && !(hand.getItem() instanceof WeaponItem weapon && !weapon.isSurvivor())) {
            player.displayClientMessage(Component.translatable("message.projectrebirth.weapon.hands_busy"), true);
            return false;
        }
        WeaponState state = state(player);
        WeaponMount[] mounts = WeaponMount.values();
        WeaponMount chosen = null;
        for (int i = 1; i <= mounts.length && chosen == null; i++) {
            WeaponMount mount = mounts[Math.floorMod(state.lastMount + i, mounts.length)];
            if (!armor.mountedWeapon(mount).isEmpty()) {
                chosen = mount;
            }
        }
        if (chosen == null && !hand.isEmpty()) {
            for (WeaponMount mount : mounts) {
                if (armor.mountedWeapon(mount).isEmpty()) {
                    chosen = mount;
                    break;
                }
            }
        }
        if (chosen == null) {
            return false;
        }
        ItemStack taken = armor.mountedWeapon(chosen).copy();
        armor.setMountedWeapon(chosen, hand);
        inventory.setItem(inventory.selected, taken);
        inventory.setChanged();
        state.lastMount = chosen.ordinal();
        state.reset();
        state.lastItem = null;
        long now = player.level().getGameTime();
        state.nextShotTime = Math.max(state.nextShotTime, now + RebirthConfig.WEAPON_MOUNT_SWAP_TICKS.get());
        showPose(player);
        showProgress(player, state, 0.0f);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0f, 0.8f);
        return true;
    }

    private static void clickEmpty(ServerPlayer player, Held held, WeaponState state, long now) {
        if (!state.clickedEmpty) {
            state.clickedEmpty = true;
            state.nextShotTime = now + EMPTY_CLICK_INTERVAL;
            play(player, held.id(), WeaponRegistry.WeaponSounds::empty);
            showEffects(player, WeaponShotPayload.Effect.EMPTY, List.of(), SHOT_NOISE);
        }
    }

    /** One shot of a gun: takes a round when the rate of fire allows, then fires it the weapon's way. */
    @Nullable
    private static Shot fire(ServerPlayer player, Held held) {
        WeaponState state = state(player);
        long now = player.level().getGameTime();
        int rounds = ammoIn(held.stack());
        if (state.isReloading() || now < state.nextShotTime) {
            return null;
        }
        if (rounds <= 0) {
            clickEmpty(player, held, state, now);
            return null;
        }
        setAmmo(held.stack(), rounds - 1);
        state.nextShotTime = now + held.stats().shotIntervalTicks().get();
        if (emiFault(player, held)) {
            return new Shot(0, 0, 0.0f);
        }
        // a stream roars on, it does not bang at every puff
        if (held.definition().method() != WeaponDefinition.FireMethod.STREAM || now >= state.nextRoar) {
            playShot(player, held);
            state.nextRoar = now + 6;
        }
        AmmoKind kind = loadedKind(held.stack());
        Shot shot = switch (held.definition().method()) {
            case STREAM -> stream(player, held, kind);
            case CHAIN -> chain(player, held, state, kind);
            case PROJECTILE -> launch(player, held, state, kind);
            default -> shoot(player, held, state, kind);
        };
        state.extraSpread = Math.min(state.extraSpread + WeaponModding.spreadPerShot(held.stack(), held.stats()), held.stats().maxExtraSpread().get().floatValue());
        return shot;
    }

    private static double spreadOf(ServerPlayer player, Held held, WeaponState state) {
        boolean aiming = holdsSurvivorWeapon(player) ? survivorAiming(player) : state.aiming;
        // 1.10.0, block G: sights narrow the aimed spread, a laser the spread from the hip, a long barrel both
        double spread = WeaponModding.spread(held.stack(), held.stats(), state.extraSpread, aiming) * shooterSpread(player);
        if (com.projectrebirth.environment.Emi.disturbed(player)) {
            // interference shakes the aim of a pilot (block E of 1.5.0): at most twice the spread
            spread *= 1.0 + Math.min(1.0, com.projectrebirth.environment.Emi.level(player) * RebirthConfig.EMI_SPREAD.get());
        }
        return spread;
    }

    /** Hurts a target as a bullet does: the rate of fire is the limit, not the moment of invulnerability after a hit. */
    private static boolean strike(Entity target, DamageSource source, float amount) {
        if (amount <= 0.0f) {
            return false;
        }
        target.invulnerableTime = 0;
        boolean hurt = target.hurt(source, amount);
        target.invulnerableTime = 0;
        return hurt;
    }

    /** All pellets of a shot that hit the same target land as one hit; otherwise its moment of invulnerability would swallow the rest. */
    private static Shot shoot(ServerPlayer player, Held held, WeaponState state, AmmoKind kind) {
        RebirthConfig.WeaponStats stats = held.stats();
        double spread = spreadOf(player, held, state);
        int pellets = stats.pellets().get();
        Map<Entity, Float> damageByTarget = new LinkedHashMap<>();
        List<WeaponShotPayload.Pellet> effects = new ArrayList<>(pellets);
        Vec3 start = player.getEyePosition();
        float onBlocks = versus(held.id(), kind, ProtectionClass.MACHINE);
        for (int i = 0; i < pellets; i++) {
            Vec3 direction = scatter(player.getLookAngle(), spread, player.getRandom());
            effects.add(trace(player, start, direction, WeaponModding.range(held.stack(), stats), damageByTarget, held.stack(), stats, onBlocks));
        }
        DamageSource source = player.damageSources().source(WeaponRegistry.BULLET, player);
        float total = 0.0f;
        for (Map.Entry<Entity, Float> entry : damageByTarget.entrySet()) {
            float dealt = entry.getValue() * versus(held.id(), kind, entry.getKey());
            if (strike(entry.getKey(), source, dealt)) {
                applyKind(entry.getKey(), kind);
            }
            total += dealt;
        }
        showEffects(player, WeaponShotPayload.Effect.SHOT, effects, SHOT_NOISE);
        return new Shot(pellets, damageByTarget.size(), total);
    }

    /** CHARGE: one ray through up to {@code pierce} targets, as strong as the charge; then the next reload or shot. */
    private static Shot fireCharged(ServerPlayer player, Held held, WeaponState state, float charge) {
        long now = player.level().getGameTime();
        int rounds = ammoIn(held.stack());
        if (state.isReloading() || rounds <= 0) {
            return null;
        }
        setAmmo(held.stack(), rounds - 1);
        state.nextShotTime = now + held.stats().shotIntervalTicks().get();
        if (emiFault(player, held)) {
            return new Shot(0, 0, 0.0f);
        }
        playShot(player, held);
        AmmoKind kind = loadedKind(held.stack());
        RebirthConfig.WeaponStats stats = held.stats();
        Level level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 direction = scatter(player.getLookAngle(), spreadOf(player, held, state), player.getRandom());
        Vec3 end = start.add(direction.scale(WeaponModding.range(held.stack(), stats)));
        BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        Vec3 rayEnd = end;
        record Hit(Entity target, Vec3 at, double distance) {
        }
        List<Hit> along = new ArrayList<>();
        for (Entity target : level.getEntities(player, new AABB(start, rayEnd).inflate(1.0), target -> canBeHit(player, target))) {
            target.getBoundingBox().inflate(HIT_MARGIN).clip(start, rayEnd).ifPresent(at -> along.add(new Hit(target, at, start.distanceTo(at))));
        }
        along.sort(Comparator.comparingDouble(Hit::distance));
        int pierce = Math.max(1, held.definition().ticks(WeaponDefinition.Param.PIERCE));
        List<WeaponShotPayload.Pellet> effects = new ArrayList<>();
        DamageSource source = player.damageSources().source(WeaponRegistry.BULLET, player);
        float total = 0.0f;
        int hits = 0;
        for (Hit hit : along.subList(0, Math.min(pierce, along.size()))) {
            float dealt = damageAt(held.stack(), stats, hit.distance()) * charge * versus(held.id(), kind, hit.target()) * pvp(held, hit.target());
            if (strike(hit.target(), source, dealt)) {
                applyKind(hit.target(), kind);
            }
            total += dealt;
            hits++;
            effects.add(pellet(hit.at(), WeaponShotPayload.Ending.ENTITY));
        }
        // a ray that has not used up its piercing goes on to the wall or its range; otherwise it ends in its last target
        if (hits < pierce) {
            effects.add(pellet(rayEnd, block.getType() != HitResult.Type.MISS ? WeaponShotPayload.Ending.BLOCK : WeaponShotPayload.Ending.NOTHING));
            if (block.getType() != HitResult.Type.MISS) {
                com.projectrebirth.machinemind.MindDamage.hit(level, block.getBlockPos(),
                        damageAt(held.stack(), stats, start.distanceTo(rayEnd)) * charge * versus(held.id(), kind, ProtectionClass.MACHINE));
            }
        }
        state.extraSpread = Math.min(state.extraSpread + WeaponModding.spreadPerShot(held.stack(), stats), stats.maxExtraSpread().get().floatValue());
        // 1.10.0, block F: a rail leaves a trail in the air from the muzzle to where it ends
        showEffects(player, held.energy() ? WeaponShotPayload.Effect.RAIL : WeaponShotPayload.Effect.SHOT, effects, SHOT_NOISE);
        return new Shot(1, hits, total);
    }

    /** STREAM: everything in the cone in front, not behind a wall, burns. */
    private static Shot stream(ServerPlayer player, Held held, AmmoKind kind) {
        RebirthConfig.WeaponStats stats = held.stats();
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double range = WeaponModding.range(held.stack(), stats);
        double cone = held.definition().param(WeaponDefinition.Param.CONE_DEGREES);
        float burn = held.definition().param(WeaponDefinition.Param.BURN_SECONDS);
        DamageSource source = player.damageSources().source(WeaponRegistry.FIRE, player);
        List<WeaponShotPayload.Pellet> effects = new ArrayList<>();
        Vec3 far = eye.add(look.scale(range));
        BlockHitResult block = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        effects.add(pellet(block.getType() == HitResult.Type.MISS ? far : block.getLocation(),
                block.getType() == HitResult.Type.MISS ? WeaponShotPayload.Ending.NOTHING : WeaponShotPayload.Ending.BLOCK));
        // 1.10.0, block C: where the stream hits a block, it may set a fire in front of it
        float ignite = held.definition().param(WeaponDefinition.Param.IGNITE_CHANCE);
        if (block.getType() == HitResult.Type.BLOCK && ignite > 0.0f) {
            WeaponWreck.ignite(level, player.getUUID(), block.getBlockPos().relative(block.getDirection()), 0, ignite, player.getRandom());
        }
        float total = 0.0f;
        int hits = 0;
        for (Entity target : level.getEntities(player, player.getBoundingBox().inflate(range), target -> canBeHit(player, target))) {
            Vec3 middle = target.getBoundingBox().getCenter();
            Vec3 toTarget = middle.subtract(eye);
            double distance = toTarget.length();
            double halfWidth = target.getBbWidth() / 2.0;
            if (distance - halfWidth > range || distance < 1.0E-3) {
                continue;
            }
            double angle = Math.toDegrees(Math.acos(Mth.clamp(look.dot(toTarget.scale(1.0 / distance)), -1.0, 1.0)));
            double allowance = Math.toDegrees(Math.atan2(halfWidth, distance));
            if (angle > cone + allowance || !inSight(level, player, eye, middle, distance - halfWidth)) {
                continue;
            }
            float dealt = damageAt(held.stack(), stats, distance) * versus(held.id(), kind, target);
            if (strike(target, source, dealt)) {
                target.igniteForSeconds(burn);
            }
            total += dealt;
            hits++;
            effects.add(pellet(middle, WeaponShotPayload.Ending.ENTITY));
        }
        showEffects(player, WeaponShotPayload.Effect.STREAM, effects, SHOT_NOISE);
        return new Shot(1, hits, total);
    }

    /** CHAIN: the arc reaches the first target on the ray, then jumps to the nearest one not yet hit, weaker each time. */
    private static Shot chain(ServerPlayer player, Held held, WeaponState state, AmmoKind kind) {
        RebirthConfig.WeaponStats stats = held.stats();
        Level level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 direction = scatter(player.getLookAngle(), spreadOf(player, held, state), player.getRandom());
        Map<Entity, Float> first = new LinkedHashMap<>();
        WeaponShotPayload.Pellet ray = trace(player, start, direction, WeaponModding.range(held.stack(), stats), first, held.stack(), stats,
                versus(held.id(), kind, ProtectionClass.MACHINE));
        List<WeaponShotPayload.Pellet> effects = new ArrayList<>();
        effects.add(ray);
        if (first.isEmpty()) {
            showEffects(player, WeaponShotPayload.Effect.ARC, effects, SHOT_NOISE);
            return new Shot(1, 0, 0.0f);
        }
        DamageSource source = player.damageSources().source(WeaponRegistry.ENERGY, player);
        int targets = Math.max(1, held.definition().ticks(WeaponDefinition.Param.CHAIN_TARGETS));
        double radius = held.definition().param(WeaponDefinition.Param.CHAIN_RADIUS);
        float falloff = held.definition().param(WeaponDefinition.Param.CHAIN_FALLOFF);
        Entity current = first.keySet().iterator().next();
        float damage = first.get(current);
        Set<Entity> hit = new HashSet<>();
        float total = 0.0f;
        while (current != null) {
            hit.add(current);
            float dealt = damage * versus(held.id(), kind, current) * pvp(held, current);
            if (strike(current, source, dealt)) {
                applyKind(current, kind);
            }
            total += dealt;
            if (hit.size() > 1) {
                effects.add(pellet(current.getBoundingBox().getCenter(), WeaponShotPayload.Ending.ENTITY));
            }
            if (hit.size() >= targets) {
                break;
            }
            Vec3 from = current.getBoundingBox().getCenter();
            Entity next = null;
            double best = Double.MAX_VALUE;
            for (Entity candidate : level.getEntities(player, current.getBoundingBox().inflate(radius),
                    // 1.10.0, block F: the arc does not jump to one's own machines, faction mates or allies (only to the living and working)
                    c -> !hit.contains(c) && canBeHit(player, c) && mayLockOn(player, c))) {
                Vec3 to = candidate.getBoundingBox().getCenter();
                double distance = from.distanceTo(to);
                if (distance <= radius && distance < best && inSight(level, player, from, to, distance - candidate.getBbWidth() / 2.0)) {
                    best = distance;
                    next = candidate;
                }
            }
            current = next;
            damage *= falloff;
        }
        showEffects(player, WeaponShotPayload.Effect.ARC, effects, SHOT_NOISE);
        return new Shot(1, hit.size(), total);
    }

    /** PROJECTILE: a grenade, rocket or ball leaves the muzzle; it does its damage where it lands (WeaponProjectile). */
    private static Shot launch(ServerPlayer player, Held held, WeaponState state, AmmoKind kind) {
        WeaponDefinition definition = held.definition();
        Item looks = definition.ammoItem(kind);
        if (looks == null) {
            looks = definition.ammoItem();
        }
        Vec3 look = player.getLookAngle();
        Vec3 direction = scatter(look, spreadOf(player, held, state), player.getRandom());
        WeaponProjectile projectile = WeaponProjectile.fired(player, player.getEyePosition().add(look.scale(0.6)), held.id(), kind, looks,
                held.stats().damage().get().floatValue() * WeaponModding.damage(held.stack()), definition.param(WeaponDefinition.Param.BLAST_RADIUS),
                definition.param(WeaponDefinition.Param.PROJECTILE_GRAVITY), definition.ticks(WeaponDefinition.Param.PROJECTILE_LIFE));
        projectile.shoot(direction.x, direction.y, direction.z, definition.param(WeaponDefinition.Param.PROJECTILE_SPEED), 0.0f);
        projectile.setBlockPower(definition.param(WeaponDefinition.Param.BLOCK_POWER));
        // 1.10.0, block C: a rocket fired with its target locked on follows it
        if (isLocked(held, state)) {
            projectile.setHomingTarget(state.lockTarget, definition.param(WeaponDefinition.Param.HOMING_DEGREES));
        }
        player.level().addFreshEntity(projectile);
        showEffects(player, WeaponShotPayload.Effect.LAUNCH, List.of(pellet(projectile.position(), WeaponShotPayload.Ending.NOTHING)), SHOT_NOISE);
        return new Shot(1, 0, 0.0f);
    }

    /**
     * 1.10.0, block G: the underbarrel grenade launcher of a rifle (its own key): one fragmentation grenade from the inventory,
     * flying as a grenade launcher's does (its data), with the damage and pause of the modification (config weapons.mods).
     *
     * @return whether a grenade was fired
     */
    public static boolean fireUnderbarrel(ServerPlayer player) {
        Held held = usable(player);
        if (held == null || !WeaponModding.has(held.stack(), WeaponModType.UNDERBARREL_GRENADE_LAUNCHER)) {
            return false;
        }
        WeaponState state = state(player);
        long now = player.level().getGameTime();
        if (now < state.nextUnderbarrelShot || state.isReloading()) {
            return false;
        }
        Item grenade = WeaponRegistry.GRENADE.get();
        if (takeFromInventory(player, grenade, 1) < 1) {
            player.displayClientMessage(Component.translatable("message.projectrebirth.weapon_mod.no_grenades"), true);
            return false;
        }
        WeaponModType type = WeaponModType.UNDERBARREL_GRENADE_LAUNCHER;
        state.nextUnderbarrelShot = now + Math.round(WeaponModding.value(type, WeaponModType.Effect.COOLDOWN));
        WeaponDefinition flight = definition(player.registryAccess(), WeaponRegistry.GRENADE_LAUNCHER.get()).orElse(null);
        float radius = flight == null ? 3.0f : flight.param(WeaponDefinition.Param.BLAST_RADIUS);
        float gravity = flight == null ? 0.05f : flight.param(WeaponDefinition.Param.PROJECTILE_GRAVITY);
        int life = flight == null ? 60 : flight.ticks(WeaponDefinition.Param.PROJECTILE_LIFE);
        float speed = flight == null ? 1.1f : flight.param(WeaponDefinition.Param.PROJECTILE_SPEED);
        Vec3 look = player.getLookAngle();
        WeaponProjectile projectile = WeaponProjectile.fired(player, player.getEyePosition().add(look.scale(0.6)), "grenade_launcher", AmmoKind.STANDARD,
                grenade, (float) WeaponModding.value(type, WeaponModType.Effect.GRENADE_DAMAGE), radius, gravity, life);
        projectile.shoot(look.x, look.y, look.z, speed, 0.0f);
        projectile.setBlockPower(flight == null ? 0.0f : flight.param(WeaponDefinition.Param.BLOCK_POWER));
        player.level().addFreshEntity(projectile);
        WeaponRegistry.WeaponSounds sounds = WeaponRegistry.sounds("grenade_launcher");
        if (sounds != null) {
            playAt(player, sounds.shot().get(), 0.9f, 1.1f);
        }
        showEffects(player, WeaponShotPayload.Effect.LAUNCH, List.of(pellet(projectile.position(), WeaponShotPayload.Ending.NOTHING)), SHOT_NOISE);
        return true;
    }

    /** MELEE: the swing starts; the blow lands after its ticks (in {@link #tick}), or at once without a swing. */
    @Nullable
    private static Shot startBlow(ServerPlayer player, Held held, WeaponState state, long now) {
        if (state.blowTime != WeaponState.NONE || now < state.nextShotTime) {
            return null;
        }
        WeaponDefinition definition = held.definition();
        boolean series = state.lastBlowTime != WeaponState.NONE && now - state.lastBlowTime <= definition.ticks(WeaponDefinition.Param.COMBO_WINDOW);
        state.combo = series ? Math.min(state.combo + 1, definition.ticks(WeaponDefinition.Param.COMBO_MAX)) : 0;
        state.nextShotTime = now + held.stats().shotIntervalTicks().get();
        if (player.getVehicle() instanceof PowerArmorEntity armor) {
            armor.playAttackAnimation();
        }
        play(player, held.id(), WeaponRegistry.WeaponSounds::shot);
        int swing = definition.ticks(WeaponDefinition.Param.SWING_TICKS);
        if (swing <= 0) {
            return landBlow(player, held, state, now);
        }
        state.blowTime = now + swing;
        return null;
    }

    /** Everything within reach in the arc in front: damage growing with the series, knockback, a stun. */
    private static Shot landBlow(ServerPlayer player, Held held, WeaponState state, long now) {
        state.blowTime = WeaponState.NONE;
        state.lastBlowTime = now;
        WeaponDefinition definition = held.definition();
        // 1.10.0, block D: a blow at the ground is a ring wave around the armor
        if (definition.param(WeaponDefinition.Param.SLAM_RADIUS) > 0.0f && player.getXRot() >= definition.param(WeaponDefinition.Param.SLAM_PITCH)) {
            return slam(player, held, state);
        }
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double reach = definition.param(WeaponDefinition.Param.REACH);
        double halfArc = definition.param(WeaponDefinition.Param.ARC_DEGREES) / 2.0;
        float knockback = definition.param(WeaponDefinition.Param.KNOCKBACK);
        int stun = definition.ticks(WeaponDefinition.Param.STUN_TICKS);
        float damage = held.stats().damage().get().floatValue() * (1.0f + state.combo * definition.param(WeaponDefinition.Param.COMBO_BONUS));
        AmmoKind kind = AmmoKind.STANDARD;
        DamageSource source = player.damageSources().source(WeaponRegistry.MELEE, player);
        List<WeaponShotPayload.Pellet> effects = new ArrayList<>();
        float total = 0.0f;
        int hits = 0;
        for (Entity target : level.getEntities(player, player.getBoundingBox().inflate(reach + 1.0), target -> canBeHit(player, target))) {
            AABB box = target.getBoundingBox();
            Vec3 nearest = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY), Mth.clamp(eye.z, box.minZ, box.maxZ));
            double distance = eye.distanceTo(nearest);
            if (distance > reach) {
                continue;
            }
            Vec3 toTarget = box.getCenter().subtract(eye);
            double flat = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
            Vec3 flatLook = new Vec3(look.x, 0.0, look.z);
            // the arc is measured around the pilot, not up and down: a blow from above reaches what stands low in front
            double angle = flat < 1.0E-3 || flatLook.lengthSqr() < 1.0E-6 ? 0.0
                    : Math.toDegrees(Math.acos(Mth.clamp(flatLook.normalize().dot(new Vec3(toTarget.x / flat, 0.0, toTarget.z / flat)), -1.0, 1.0)));
            if (angle > halfArc + Math.toDegrees(Math.atan2(target.getBbWidth() / 2.0, Math.max(flat, 0.5)))
                    || !inSight(level, player, eye, box.getCenter(), distance)) {
                continue;
            }
            float dealt = damage * versus(held.id(), kind, target);
            if (strike(target, source, dealt)) {
                if (knockback > 0.0f && target instanceof LivingEntity living) {
                    living.knockback(knockback, eye.x - box.getCenter().x, eye.z - box.getCenter().z);
                }
                if (stun > 0) {
                    WeaponStun.stun(target, stun, false);
                }
            }
            total += dealt;
            hits++;
            effects.add(pellet(nearest, WeaponShotPayload.Ending.ENTITY));
        }
        showEffects(player, WeaponShotPayload.Effect.SWING, effects, BLOW_NOISE);
        return new Shot(1, hits, total);
    }

    /**
     * 1.10.0, block D: the hammer strikes the ground. Everything around the armor within the radius (on all sides, not above
     * a wall) is hurt, less and less to the edge, thrown outwards and stunned; a ring of dust and stones rises.
     */
    private static Shot slam(ServerPlayer player, Held held, WeaponState state) {
        WeaponDefinition definition = held.definition();
        Level level = player.level();
        Entity armor = player.getVehicle();
        Vec3 center = armor != null ? armor.position() : player.position();
        double radius = definition.param(WeaponDefinition.Param.SLAM_RADIUS);
        float knockback = definition.param(WeaponDefinition.Param.KNOCKBACK);
        int stun = definition.ticks(WeaponDefinition.Param.STUN_TICKS);
        float damage = held.stats().damage().get().floatValue();
        DamageSource source = player.damageSources().source(WeaponRegistry.MELEE, player);
        List<WeaponShotPayload.Pellet> effects = new ArrayList<>();
        float total = 0.0f;
        int hits = 0;
        for (Entity target : level.getEntities(player, new AABB(center, center).inflate(radius, 2.0, radius), target -> canBeHit(player, target))) {
            Vec3 at = target.position();
            double distance = Math.sqrt((at.x - center.x) * (at.x - center.x) + (at.z - center.z) * (at.z - center.z));
            if (distance > radius || !inSight(level, player, center.add(0.0, 0.5, 0.0), target.getBoundingBox().getCenter(), distance)) {
                continue;
            }
            float dealt = (float) (damage * (1.0 - 0.5 * distance / radius)) * versus(held.id(), AmmoKind.STANDARD, target);
            if (strike(target, source, dealt)) {
                if (target instanceof LivingEntity living) {
                    living.knockback(knockback, center.x - at.x, center.z - at.z);
                    living.setDeltaMovement(living.getDeltaMovement().add(0.0, 0.35, 0.0));
                }
                if (stun > 0) {
                    WeaponStun.stun(target, stun, false);
                }
            }
            total += dealt;
            hits++;
            effects.add(pellet(target.getBoundingBox().getCenter(), WeaponShotPayload.Ending.ENTITY));
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            net.minecraft.world.level.block.state.BlockState ground = level.getBlockState(BlockPos.containing(center).below());
            if (!ground.isAir()) {
                for (int i = 0; i < 24; i++) {
                    double angle = i * Mth.TWO_PI / 24.0;
                    server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, ground),
                            center.x + Math.cos(angle) * radius * 0.6, center.y + 0.1, center.z + Math.sin(angle) * radius * 0.6, 4, 0.3, 0.1, 0.3, 0.2);
                }
            }
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, center.x, center.y + 0.2, center.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.playSound(null, center.x, center.y, center.z, WeaponRegistry.SLAM.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 0.9f);
        }
        showEffects(player, WeaponShotPayload.Effect.SWING, effects, SHOT_NOISE);
        return new Shot(1, hits, total);
    }

    /** For tests: lands the blow of a running swing now, as the tick does when its time comes; null without a swing. */
    @Nullable
    public static Shot landBlowNow(ServerPlayer player) {
        Held held = usable(player);
        WeaponState state = state(player);
        if (held == null || state.blowTime == WeaponState.NONE) {
            return null;
        }
        return landBlow(player, held, state, player.level().getGameTime());
    }

    /** Nothing solid between two points, up to the given distance from the first. */
    private static boolean inSight(Level level, Entity viewer, Vec3 from, Vec3 to, double clearFor) {
        BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        return wall.getType() == HitResult.Type.MISS || wall.getLocation().distanceTo(from) >= clearFor;
    }

    private static WeaponShotPayload.Pellet pellet(Vec3 at, WeaponShotPayload.Ending ending) {
        return new WeaponShotPayload.Pellet((float) at.x, (float) at.y, (float) at.z, ending);
    }

    private static void showEffects(ServerPlayer player, WeaponShotPayload.Effect effect, List<WeaponShotPayload.Pellet> pellets, int noise) {
        // 1.10.0, block G: a suppressor makes a shot carry less far, for the noise of the place and for the mutants who hear it
        float quieter = WeaponModding.noise(player.getMainHandItem());
        com.projectrebirth.environment.LocalEvents.sound(player.serverLevel(), player.blockPosition(), Math.round(noise * quieter));
        if (effect.isShot()) {
            heardShot(player, quieter);
        }
        // Test players have no real client behind them.
        if (player.connection.hasChannel(WeaponShotPayload.TYPE)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WeaponShotPayload(player.getId(), effect,
                    pellets.size() > 64 ? pellets.subList(0, 64) : pellets));
        }
    }

    /**
     * 1.10.0, block G: a weapon flashlight in hand lights where its holder looks, by the invisible light block of the armor's
     * floodlight (which removes itself if nobody uses it any more). Every 4 ticks; off when the weapon leaves the hand, the holder
     * dies or goes to another dimension.
     */
    public static void updateFlashlight(ServerPlayer player) {
        boolean lit = player.isAlive() && !player.isSpectator() && WeaponModding.has(player.getMainHandItem(), WeaponModType.FLASHLIGHT);
        if (!lit && !player.hasData(WeaponRegistry.STATE)) {
            return;
        }
        WeaponState state = state(player);
        if (state.flashlight != null && !player.level().isLoaded(state.flashlight)) {
            state.flashlight = null;
        }
        BlockPos wanted = lit ? com.projectrebirth.powerarmor.Floodlight.aim(player, WeaponModding.value(WeaponModType.FLASHLIGHT, WeaponModType.Effect.REACH)) : null;
        state.flashlight = com.projectrebirth.powerarmor.Floodlight.move(player.level(), state.flashlight, wanted);
    }

    /** The light of a flashlight stays in the dimension it was in: it is let go there. */
    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasData(WeaponRegistry.STATE) && state(player).flashlight != null) {
            net.minecraft.server.level.ServerLevel from = player.server.getLevel(event.getFrom());
            if (from != null) {
                com.projectrebirth.powerarmor.Floodlight.clear(from, state(player).flashlight);
            }
            state(player).flashlight = null;
        }
    }

    /** For tests: where this player's weapon flashlight shines, or null. */
    @Nullable
    public static BlockPos flashlightAt(ServerPlayer player) {
        return player.hasData(WeaponRegistry.STATE) ? state(player).flashlight : null;
    }

    /**
     * 1.10.0, block G: mutants within [hostile.hearing] gunshots blocks (shorter with a suppressor) that hunt nobody come to the
     * shooter. Once a second per player at most: an automatic weapon fires ten times a second.
     */
    private static void heardShot(ServerPlayer player, float quieter) {
        int hearing = RebirthConfig.MUTANT_GUNSHOT_HEARING.get();
        WeaponState state = state(player);
        long now = player.level().getGameTime();
        // the game mode itself (the test player of the game says it is creative whatever its mode)
        if (hearing <= 0 || now < state.nextHeardShot || !player.gameMode.getGameModeForPlayer().isSurvival()) {
            return;
        }
        state.nextHeardShot = now + 20;
        double radius = hearing * quieter;
        if (radius >= 1.0) {
            com.projectrebirth.hostile.MutantEntity.hearShot(player, radius);
        }
    }

    /** Follows one bullet to the first target or block on its way and notes the damage it does. */
    private static WeaponShotPayload.Pellet trace(ServerPlayer player, Vec3 start, Vec3 direction, double range, Map<Entity, Float> damageByTarget,
                                                  ItemStack weapon, RebirthConfig.WeaponStats stats, float blockMultiplier) {
        Level level = player.level();
        Vec3 end = start.add(direction.scale(range));
        WeaponShotPayload.Ending ending = WeaponShotPayload.Ending.NOTHING;
        BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
            ending = WeaponShotPayload.Ending.BLOCK;
        }
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, start, end, player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0),
                target -> canBeHit(player, target), HIT_MARGIN);
        if (hit != null) {
            end = entryPoint(hit.getEntity(), start, end);
            ending = WeaponShotPayload.Ending.ENTITY;
            damageByTarget.merge(hit.getEntity(), damageAt(weapon, stats, start.distanceTo(end)), Float::sum);
        } else if (block.getType() != HitResult.Type.MISS) {
            // 1.9.0, block F: a module of the machine mind is hurt by bullets; it is a machine (1.10.0)
            com.projectrebirth.machinemind.MindDamage.hit(level, block.getBlockPos(), damageAt(weapon, stats, start.distanceTo(end)) * blockMultiplier);
        }
        return new WeaponShotPayload.Pellet((float) end.x, (float) end.y, (float) end.z, ending);
    }

    /**
     * Where a ray enters a body. The vanilla search returns the body's feet as the place of the hit, which drew every tracer and
     * spark at the bottom of the target and measured the falloff to its feet.
     */
    public static Vec3 entryPoint(Entity target, Vec3 start, Vec3 end) {
        AABB box = target.getBoundingBox().inflate(HIT_MARGIN);
        return box.contains(start) ? start : box.clip(start, end).orElse(box.getCenter());
    }

    /** Not the shooter's own armor. A pilot is hit through their armor, whose box surrounds them. */
    private static boolean canBeHit(ServerPlayer shooter, Entity target) {
        // 1.10.0, block E: one's own shield wall and those of friends let the shots through
        if (target instanceof ShieldWallEntity wall && !wall.stops(shooter)) {
            return false;
        }
        return target.isPickable() && !target.isSpectator() && target != shooter.getVehicle() && !(target.getVehicle() instanceof PowerArmorEntity);
    }

    /** 1.10.0, block E: the projectiles of friends fly through a shield wall. */
    @SubscribeEvent
    static void onProjectileImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ShieldWallEntity wall
                && !wall.stops(event.getProjectile().getOwner())) {
            event.setCanceled(true);
        }
    }

    /** A direction at most {@code degrees} away from the given one. */
    private static Vec3 scatter(Vec3 direction, double degrees, RandomSource random) {
        if (degrees <= 0.0) {
            return direction;
        }
        Vec3 side = Math.abs(direction.y) > 0.99 ? new Vec3(1.0, 0.0, 0.0) : direction.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = side.cross(direction).normalize();
        double angle = random.nextDouble() * Mth.TWO_PI;
        // The square root spreads the pellets evenly over the circle instead of crowding them in its middle.
        double offset = Math.tan(Math.toRadians(degrees)) * Math.sqrt(random.nextDouble());
        return direction.add(side.scale(Math.cos(angle) * offset)).add(up.scale(Math.sin(angle) * offset)).normalize();
    }

    /** The damage of one bullet or pellet at a distance: full up to the start of the falloff, then less and less up to the range. */
    public static float damageAt(RebirthConfig.WeaponStats stats, double distance) {
        return damageAt(ItemStack.EMPTY, stats, distance);
    }

    /** 1.10.0, block G: the same for a weapon with its modifications: a long barrel carries the full damage further, a suppressor takes a little. */
    public static float damageAt(ItemStack weapon, RebirthConfig.WeaponStats stats, double distance) {
        double reach = WeaponModding.multiplier(weapon, WeaponModType.Effect.RANGE);
        double start = stats.falloffStart().get() * reach;
        double range = stats.range().get() * reach;
        double progress = range <= start ? 0.0 : Mth.clamp((distance - start) / (range - start), 0.0, 1.0);
        return (float) (stats.damage().get() * WeaponModding.damage(weapon) * Mth.lerp(progress, 1.0, stats.damageAtRange().get()));
    }

    /** Keeps a held trigger firing, runs the reload and lets go of everything that is no longer allowed. Public for tests (mock players do not tick). */
    public static void tick(ServerPlayer player) {
        if (!player.hasData(WeaponRegistry.STATE)) {
            return;
        }
        WeaponState state = state(player);
        if (state.isIdle()) {
            return;
        }
        Held held = usable(player);
        if (held == null) {
            state.reset();
            showPose(player);
            showProgress(player, state, 0.0f);
            return;
        }
        follow(state, held);
        if (state.isReloading()) {
            tickReload(player, held, state);
        }
        long now = player.level().getGameTime();
        float progress = 0.0f;
        switch (held.definition().method()) {
            case SPIN_UP -> {
                float up = spinUpTicks(held);
                if (state.triggerHeld && !state.isReloading()) {
                    state.spin = Math.min(up, state.spin + 1.0f);
                    if (state.spin >= up) {
                        fire(player, held);
                    }
                } else {
                    state.spin = Math.max(0.0f, state.spin - up / Math.max(1, held.definition().ticks(WeaponDefinition.Param.SPIN_DOWN_TICKS)));
                    recoverSpread(held, state);
                }
                progress = state.spin / up;
                // the hum of the barrels, one second long, higher and louder as they spin up
                if (progress > 0.0f && now % 20 == 0) {
                    playAt(player, WeaponRegistry.SPIN.get(), 0.3f + 0.7f * progress, 0.7f + 0.5f * progress);
                }
            }
            case CHARGE -> {
                if (state.isCharging()) {
                    progress = chargeOf(held, state.chargeStart, now);
                }
                recoverSpread(held, state);
            }
            case MELEE -> {
                if (state.blowTime != WeaponState.NONE && now >= state.blowTime) {
                    landBlow(player, held, state, now);
                }
                // 1.10.0, block D: the helmet shows the weapon getting ready for the next blow; nothing once it is ready
                int interval = held.stats().shotIntervalTicks().get();
                if (now < state.nextShotTime && interval > 0) {
                    progress = 1.0f - (state.nextShotTime - now) / (float) interval;
                }
            }
            case STREAM -> {
                if (state.triggerHeld) {
                    fire(player, held);
                }
            }
            default -> {
                if (state.triggerHeld && held.definition().fireMode() == WeaponDefinition.FireMode.AUTOMATIC) {
                    fire(player, held);
                } else {
                    recoverSpread(held, state);
                }
                if (held.definition().ticks(WeaponDefinition.Param.LOCK_TICKS) > 0) {
                    progress = updateLock(player, held, state);
                }
            }
        }
        showProgress(player, state, progress);
    }

    /**
     * 1.10.0, block C: while a rocket launcher is aimed, the creature under the crosshair is locked on after the weapon's
     * lock_ticks; another one or none starts it over. One's own things, faction mates and allies are never locked on.
     *
     * @return the lock progress for the helmet, 0..1
     */
    private static float updateLock(ServerPlayer player, Held held, WeaponState state) {
        int need = held.definition().ticks(WeaponDefinition.Param.LOCK_TICKS);
        Entity seen = state.aiming ? lookTarget(player, WeaponModding.range(held.stack(), held.stats())) : null;
        if (seen == null || seen != state.lockTarget) {
            state.lockTarget = seen;
            state.lockTicks = seen == null ? 0 : 1;
        } else if (state.lockTicks < need) {
            state.lockTicks++;
            if (state.lockTicks == need) {
                playAt(player, WeaponRegistry.LOCK.get(), 0.7f, 1.4f);
            }
        }
        return Math.min(1.0f, state.lockTicks / (float) need);
    }

    private static boolean isLocked(Held held, WeaponState state) {
        int need = held.definition().ticks(WeaponDefinition.Param.LOCK_TICKS);
        return need > 0 && state.lockTarget != null && state.lockTarget.isAlive() && state.lockTicks >= need;
    }

    /** For tests: the creature a rocket launcher of this pilot has locked on, or null. */
    @Nullable
    public static Entity lockedTarget(ServerPlayer player) {
        Held held = usable(player);
        WeaponState state = state(player);
        return held != null && isLocked(held, state) ? state.lockTarget : null;
    }

    /** The first creature on the line of sight that may be locked on, up to the range, not behind a wall. */
    @Nullable
    private static Entity lookTarget(ServerPlayer player, double range) {
        Level level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(range));
        BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        // a little wider than a bullet: the crosshair only has to rest on the target
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, start, end, player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0),
                target -> canBeHit(player, target) && mayLockOn(player, target), 0.5f);
        return hit == null ? null : hit.getEntity();
    }

    /** Never one's own things, a faction mate or an ally (whatever the friendly fire), only what lives or works. */
    public static boolean mayLockOn(ServerPlayer shooter, Entity target) {
        if (!(target instanceof LivingEntity) || !target.isAlive()) {
            return false;
        }
        java.util.UUID owner = com.projectrebirth.factions.FactionService.ownerOf(target);
        if (owner == null) {
            return true;
        }
        if (owner.equals(shooter.getUUID())) {
            return false;
        }
        var data = com.projectrebirth.factions.FactionData.get(shooter.server);
        var own = data.of(shooter.getUUID());
        var theirs = data.of(owner);
        return own.isEmpty() || theirs.isEmpty() || own.get() != theirs.get() && !own.get().allies().contains(theirs.get().id());
    }

    private static void recoverSpread(Held held, WeaponState state) {
        if (state.extraSpread > 0.0f) {
            state.extraSpread = Math.max(0.0f, state.extraSpread - held.stats().spreadRecoveryPerTick().get().floatValue());
        }
    }

    private static void tickReload(ServerPlayer player, Held held, WeaponState state) {
        if (state.reloadSlot != player.getInventory().selected) {
            // Rounds move only when the time is up, so an interrupted reload loses nothing.
            state.stopReload();
            showPose(player);
            return;
        }
        long now = player.level().getGameTime();
        if (now < state.reloadEndTime) {
            return;
        }
        Item ammo = held.definition().ammoItem(state.reloadKind);
        if (ammo == null) {
            state.stopReload();
            showPose(player);
            return;
        }
        int magazine = WeaponModding.magazine(held.stack(), held.stats());
        if (held.energy()) {
            // 1.10.0, block F: as many shots as the cells hold, up to a full magazine; the cells stay, emptier
            int perShot = energyPerShot(held.id());
            int missing = magazine - ammoIn(held.stack());
            int shots = perShot <= 0 ? missing : Math.min(missing, carriedEnergy(player) / perShot);
            if (shots > 0 && EnergyCellItem.draw(player, shots * perShot)) {
                setAmmo(held.stack(), ammoIn(held.stack()) + shots);
            }
            state.stopReload();
            showPose(player);
            return;
        }
        unloadOtherKind(player, held, state.reloadKind);
        int rounds = ammoIn(held.stack());
        if (held.definition().reload() == WeaponDefinition.ReloadMode.MAGAZINE) {
            setAmmo(held.stack(), rounds + takeFromInventory(player, ammo, magazine - rounds));
            state.stopReload();
            showPose(player);
            return;
        }
        rounds += takeFromInventory(player, ammo, Math.min(1, magazine - rounds));
        setAmmo(held.stack(), rounds);
        if (rounds < magazine && player.getInventory().countItem(ammo) > 0) {
            state.reloadEndTime = now + WeaponModding.reloadTicks(held.stack(), held.stats());
            play(player, held.id(), WeaponRegistry.WeaponSounds::reload);
        } else {
            state.stopReload();
        }
        showPose(player);
    }

    /** Rounds of another kind than the one being loaded go back to the inventory; nothing is lost or made. */
    private static void unloadOtherKind(ServerPlayer player, Held held, AmmoKind loading) {
        ItemStack stack = held.stack();
        AmmoKind loaded = loadedKind(stack);
        int rounds = ammoIn(stack);
        if (loaded != loading && rounds > 0) {
            Item item = held.definition().ammoItem(loaded);
            if (item != null) {
                ItemStack back = new ItemStack(item, rounds);
                if (!player.getInventory().add(back)) {
                    player.drop(back, false);
                }
            }
            setAmmo(stack, 0);
        }
        setLoadedKind(stack, loading);
    }

    /** @return how many were really taken */
    private static int takeFromInventory(ServerPlayer player, Item item, int wanted) {
        Inventory inventory = player.getInventory();
        int taken = 0;
        for (int i = 0; i < inventory.getContainerSize() && taken < wanted; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                int part = Math.min(wanted - taken, stack.getCount());
                stack.shrink(part);
                taken += part;
            }
        }
        if (taken > 0) {
            inventory.setChanged();
        }
        return taken;
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            updateHeavyWalk(player, RebirthConfig.WEAPON_HEAVY_WALK_MULTIPLIER.get());
            tick(player);
            if (player.tickCount % 4 == 0) {
                updateFlashlight(player);
            }
        }
    }

    /** 1.10.0, block E: the survivor's machete is too small for the fists of power armor. */
    @SubscribeEvent
    static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getVehicle() instanceof PowerArmorEntity
                && player.getMainHandItem().is(WeaponRegistry.SURVIVOR_MACHETE.get())) {
            hintTooSmall(player);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TEST_DEFINITIONS.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player && player.hasData(WeaponRegistry.STATE)) {
            WeaponState state = state(player);
            com.projectrebirth.powerarmor.Floodlight.clear(player.level(), state.flashlight);
            state.flashlight = null;
        }
    }

    /** A weapon takes both hands. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() == InteractionHand.OFF_HAND && holdsWeapon(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() == InteractionHand.OFF_HAND && holdsWeapon(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}

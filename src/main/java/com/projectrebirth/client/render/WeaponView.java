package com.projectrebirth.client.render;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.powerarmor.PowerArmorEntity;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * How one weapon looks in the hands of one entity: its animations and the moments of its shots. It only exists on the client
 * and decides nothing: the server sends the shots, and the armor shows aiming and reloading.
 */
public final class WeaponView implements GeoAnimatable {
    /** Length of the reload animations in the model files, in seconds: the speed is set so that they fit the server's time. */
    private static final double MAGAZINE_RELOAD_SECONDS = 2.5;
    private static final double SHELL_RELOAD_SECONDS = 0.8;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.weapon.idle");
    private static final RawAnimation AIM = RawAnimation.begin().thenPlayAndHold("animation.weapon.aim");
    private static final RawAnimation SHOT = RawAnimation.begin().thenPlay("animation.weapon.shot");
    private static final RawAnimation EMPTY = RawAnimation.begin().thenPlay("animation.weapon.empty");
    private static final RawAnimation RELOAD = RawAnimation.begin().thenPlayAndHold("animation.weapon.reload");
    private static final RawAnimation RELOAD_SHELLS = RawAnimation.begin().thenLoop("animation.weapon.reload");
    /** 1.10.0: the barrels of a machine gun turning; its speed follows the spin-up the armor shows. */
    private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("animation.weapon.spin");
    /** The weapons whose models have barrels that spin. */
    private static final java.util.Set<String> SPINNING = java.util.Set.of("heavy_machine_gun");
    private static final int FLASH_TICKS = 2;
    private static final int KICK_TICKS = 4;
    private static final int TRACKED_POINT_LIFE = 3;

    private static final Map<LivingEntity, Map<Item, WeaponView>> VIEWS = new WeakHashMap<>();
    /** For drawings without anyone holding the weapon. */
    private static final Map<Item, WeaponView> LOOSE = new HashMap<>();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Item item;
    private final String id;
    private boolean aiming;
    private boolean reloading;
    private float spin;
    private boolean shells;
    /** 1.10.0, block D: a melee weapon, the ticks of its swing and of the rest between blows, and when the last swing began. */
    private boolean melee;
    private int swingTicks;
    private int blowInterval;
    private long swingStart = -1000L;
    private float reloadSpeed = 1.0f;
    private float aimAmount;
    private long lastShotAt = -100L;
    private float partialNow;
    private long now;
    private Vec3 muzzle;
    private Vec3 ejection;
    private long pointsAt;

    private WeaponView(Item item) {
        this.item = item;
        this.id = BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    public static WeaponView of(@Nullable LivingEntity holder, Item item) {
        Map<Item, WeaponView> views = holder == null ? LOOSE : VIEWS.computeIfAbsent(holder, entity -> new HashMap<>());
        return views.computeIfAbsent(item, WeaponView::new);
    }

    private boolean mindFinish;
    private int mindEntityId;
    /** 1.10.0, block G: the modifications of the weapon being drawn; set from its item before each drawing. */
    private com.projectrebirth.weapons.WeaponMods mods = com.projectrebirth.weapons.WeaponMods.NONE;

    /** Takes the modifications of the weapon about to be drawn (several items of one kind share a view). */
    public WeaponView useMods(net.minecraft.world.item.ItemStack stack) {
        mods = stack.getItem() == item && com.projectrebirth.weapons.WeaponModding.enabled() ? com.projectrebirth.weapons.WeaponModding.of(stack)
                : com.projectrebirth.weapons.WeaponMods.NONE;
        return this;
    }

    public com.projectrebirth.weapons.WeaponMods mods() {
        return mods;
    }

    public static WeaponView mindWeapon(LivingEntity holder, Item item, float partialTick) {
        WeaponView view = of(holder, item);
        view.mods = com.projectrebirth.weapons.WeaponMods.NONE;
        view.mindFinish = true;
        view.mindEntityId = holder.getId();
        view.partialNow = partialTick;
        return view;
    }

    String textureId() {
        return id + (mindFinish ? "_mind" : "");
    }

    public String id() {
        return id;
    }

    /** Reads what the holder does, once per drawing. */
    public void update(@Nullable LivingEntity holder, float partialTick) {
        partialNow = partialTick;
        if (holder == null) {
            return;
        }
        now = holder.level().getGameTime();
        boolean armored = holder.getVehicle() instanceof PowerArmorEntity;
        aiming = armored && ((PowerArmorEntity) holder.getVehicle()).isAimingWeapon();
        if (holder instanceof com.projectrebirth.wanderers.WandererEntity wanderer) {
            aiming = wanderer.isAggressive();
        } else if (!armored && com.projectrebirth.weapons.Weapons.holdsSurvivorWeapon(holder)) {
            // owner's change after block F: a survivor aims as a bow is drawn
            aiming = holder.isUsingItem() && holder.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND;
        }
        reloading = armored && ((PowerArmorEntity) holder.getVehicle()).weaponReloadEnd() > 0L;
        spin = armored ? ((PowerArmorEntity) holder.getVehicle()).weaponProgress() : 0.0f;
        RebirthConfig.WeaponStats stats = Weapons.statsOf(item);
        if (stats != null) {
            // 1.10.0: loaded round by round (the shotgun, the grenade launcher) by the weapon data, not by its name
            shells = Weapons.definition(holder.level().registryAccess(), item)
                    .map(definition -> definition.reload() == com.projectrebirth.weapons.WeaponDefinition.ReloadMode.SINGLE_ROUND)
                    .orElse(id.equals("combat_shotgun"));
            double seconds = shells ? SHELL_RELOAD_SECONDS : MAGAZINE_RELOAD_SECONDS;
            Weapons.definition(holder.level().registryAccess(), item).ifPresent(definition -> {
                melee = definition.method() == com.projectrebirth.weapons.WeaponDefinition.FireMethod.MELEE;
                swingTicks = definition.ticks(com.projectrebirth.weapons.WeaponDefinition.Param.SWING_TICKS);
            });
            blowInterval = stats.shotIntervalTicks().get();
            // 1.10.0, block G: a quick or a big magazine changes the time of the reload
            int reloadTicks = holder.getMainHandItem().is(item) ? com.projectrebirth.weapons.WeaponModding.reloadTicks(holder.getMainHandItem(), stats)
                    : stats.reloadTicks().get();
            reloadSpeed = (float) (seconds * 20.0 / reloadTicks);
        }
        aimAmount = Mth.approach(aimAmount, aiming ? 1.0f : 0.0f, 0.12f);
    }

    public boolean isMelee() {
        return melee;
    }

    /** Starts the swing on the screen at once, if the last blow is over (the server keeps the same time). */
    /**
     * Owner's change after block F: the blow of someone else has landed (the server says so); their swing began its ticks
     * before, so that others see it too, and a swing already shown is not started again.
     */
    public void blowLanded(long gameTime) {
        if (melee && gameTime - swingStart > Math.max(1, swingTicks) + 2) {
            swingStart = gameTime - Math.max(1, swingTicks);
        }
    }

    public boolean startSwing(long gameTime) {
        if (!melee || gameTime - swingStart < Math.max(1, blowInterval)) {
            return false;
        }
        swingStart = gameTime;
        return true;
    }

    /**
     * The angle of a melee weapon in the hands, degrees about its grip: raised at rest (-50, the blade up and forward), drawn back
     * further during the swing, brought down past the front at the blow, then back to rest.
     */
    public float meleeAngle(float partialTick) {
        float t = now + partialTick - swingStart;
        float raise = Math.max(1, swingTicks);
        float rest = -50.0f;
        if (t < 0.0f || t > raise + 13.0f) {
            return rest;
        }
        if (t <= raise) {
            return Mth.lerp(t / raise, rest, -105.0f);
        }
        if (t <= raise + 3.0f) {
            return Mth.lerp((t - raise) / 3.0f, -105.0f, 25.0f);
        }
        return Mth.lerp((t - raise - 3.0f) / 10.0f, 25.0f, rest);
    }

    public void onShot(long gameTime) {
        lastShotAt = gameTime;
        trigger("shot");
    }

    public void onEmptyClick() {
        trigger("empty");
    }

    private void trigger(String name) {
        cache.getManagerForId(hashCode()).tryTriggerAnimation("action", name);
    }

    public boolean isFlashing() {
        return now - lastShotAt < FLASH_TICKS;
    }

    /** 0 at the moment of the shot, 1 when the flash is over; above 1 when there is none. */
    public float flashAge() {
        return mindFinish ? MuzzleFlash.age(mindEntityId, partialNow) : (now + partialNow - lastShotAt) / FLASH_TICKS;
    }

    /** A number of its own for each shot, so that every flash is turned differently. */
    public long flashSeed() {
        return mindFinish ? MuzzleFlash.seed(mindEntityId) : lastShotAt * 31L + hashCode();
    }

    /** 1 right after a shot, down to 0 over a few ticks. */
    public float kick() {
        float age = now + partialNow - lastShotAt;
        return age >= KICK_TICKS || age < 0.0f ? 0.0f : 1.0f - age / KICK_TICKS;
    }

    /** 0 at the hip, 1 at the shoulder; moves smoothly. */
    public float aimAmount() {
        return aimAmount;
    }

    public boolean isReloading() {
        return reloading;
    }

    public void setTrackedPoints(Vec3 muzzle, Vec3 ejection, long gameTime) {
        this.muzzle = muzzle != null ? muzzle : this.muzzle;
        this.ejection = ejection != null ? ejection : this.ejection;
        this.pointsAt = gameTime;
    }

    @Nullable
    public Vec3 muzzle() {
        return now - pointsAt <= TRACKED_POINT_LIFE ? muzzle : null;
    }

    @Nullable
    public Vec3 ejection() {
        return now - pointsAt <= TRACKED_POINT_LIFE ? ejection : null;
    }

    public long now() {
        return now;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pose", 3, state -> state.setAndContinue(aiming ? AIM : IDLE)));
        controllers.add(new AnimationController<>(this, "reload", 2, state -> {
            state.getController().setAnimationSpeed(reloadSpeed);
            if (!reloading) {
                state.getController().forceAnimationReset();
                return PlayState.STOP;
            }
            return state.setAndContinue(shells ? RELOAD_SHELLS : RELOAD);
        }));
        if (SPINNING.contains(id)) {
            controllers.add(new AnimationController<>(this, "spin", 0, state -> {
                if (spin <= 0.01f) {
                    return PlayState.STOP;
                }
                state.getController().setAnimationSpeed(spin);
                return state.setAndContinue(SPIN);
            }));
        }
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("shot", SHOT).triggerableAnim("empty", EMPTY));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object object) {
        return software.bernie.geckolib.util.RenderUtil.getCurrentTick();
    }
}

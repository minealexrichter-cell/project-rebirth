package com.projectrebirth.weapons;

import com.projectrebirth.technology.Station;
import com.projectrebirth.technology.StationBlock;
import com.projectrebirth.technology.TechMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The modification window of the weapon workshop (1.10.0, block G): a slot for the weapon and one slot for each place of a
 * modification around its model. Putting a modification into a slot fits it, taking it out takes it off, at once; the
 * modifications are kept in the weapon's item. A slot the weapon does not have is closed. Every click is checked on the
 * server by the rules of {@link WeaponModding}. Closing the window gives the weapon back.
 */
public class WeaponModdingMenu extends AbstractContainerMenu {
    public static final int WEAPON_X = 14;
    public static final int WEAPON_Y = 31;
    public static final int INVENTORY_Y = 152;
    public static final int MODS = WeaponModSlot.values().length;
    /** The weapon slot, then the modification slots, then the inventory. */
    public static final int FIRST_MOD = 1;
    public static final int FIRST_INVENTORY = FIRST_MOD + MODS;
    private static final double MAX_DISTANCE_SQR = 64.0;

    private final BlockPos pos;
    private final Player player;
    private final SimpleContainer weapon = new SimpleContainer(1) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };

    /** Client side. */
    public WeaponModdingMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos());
    }

    public WeaponModdingMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(TechMenus.WEAPON_MODDING.get(), containerId);
        this.pos = pos;
        this.player = inventory.player;
        addSlot(new Slot(weapon, 0, WEAPON_X, WEAPON_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof WeaponItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        Container mods = new ModsContainer();
        for (WeaponModSlot slot : WeaponModSlot.values()) {
            addSlot(new ModSlot(mods, slot));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
    }

    /** Where the slot of each place stands in the window: the muzzle points left, so the barrel part is on the left. */
    public static int slotX(WeaponModSlot slot) {
        return switch (slot) {
            case SCOPE -> 168;
            case BARREL -> 14;
            case MAGAZINE -> 214;
            case UNDERBARREL -> 112;
        };
    }

    public static int slotY(WeaponModSlot slot) {
        return switch (slot) {
            case SCOPE -> 31;
            case BARREL -> 72;
            case MAGAZINE, UNDERBARREL -> 116;
        };
    }

    public ItemStack weapon() {
        return weapon.getItem(0);
    }

    public BlockPos pos() {
        return pos;
    }

    /** Whether the weapon in the window has this place for a modification. */
    public boolean hasSlot(WeaponModSlot slot) {
        return !weapon().isEmpty() && WeaponModding.slots(player.level().registryAccess(), weapon()).contains(slot);
    }

    /** Next to a weapon workshop. */
    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).getBlock() instanceof StationBlock station && station.station() == Station.WEAPON_WORKSHOP
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= MAX_DISTANCE_SQR;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // the weapon goes back to the player with its modifications
        clearContainer(player, weapon);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < FIRST_INVENTORY) {
            if (!moveItemStackTo(stack, FIRST_INVENTORY, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof WeaponItem) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof WeaponModItem mod) {
            int target = FIRST_MOD + mod.type().slot().ordinal();
            if (!slots.get(target).mayPlace(stack) || slots.get(target).hasItem() || !moveItemStackTo(stack, target, target + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    /**
     * After a change of the magazine part: rounds over the new size go back to the inventory (an energy weapon loses the shots
     * over it: they are energy, not things). Server only; the client sees the result.
     */
    private void fitMagazine() {
        ItemStack gun = weapon();
        if (player.level().isClientSide() || gun.isEmpty()) {
            return;
        }
        var stats = Weapons.statsOf(gun.getItem());
        var definition = Weapons.definition(player.level().registryAccess(), gun.getItem()).orElse(null);
        if (stats == null || definition == null) {
            return;
        }
        int capacity = WeaponModding.magazine(gun, stats);
        int rounds = Weapons.ammoIn(gun);
        if (rounds <= capacity) {
            return;
        }
        Weapons.setAmmo(gun, capacity);
        Item item = definition.ammoItem(Weapons.loadedKind(gun));
        if (item != null && !Weapons.isEnergy(definition)) {
            ItemStack back = new ItemStack(item, rounds - capacity);
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
        }
    }

    private void click() {
        if (!player.level().isClientSide()) {
            player.level().playSound(null, pos, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.8f, 1.2f);
        }
    }

    /** One place for a modification; closed when the weapon has none there. */
    private final class ModSlot extends Slot {
        private final WeaponModSlot slot;

        private ModSlot(Container mods, WeaponModSlot slot) {
            super(mods, slot.ordinal(), slotX(slot), slotY(slot));
            this.slot = slot;
        }

        @Override
        public boolean isActive() {
            return hasSlot(slot);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return hasSlot(slot) && WeaponModding.problem(player.level().registryAccess(), weapon(), stack, slot) == null;
        }

        @Override
        public boolean mayPickup(Player player) {
            return hasSlot(slot);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** The modifications of the weapon in the window seen as slots; they stay in the weapon's item. */
    private final class ModsContainer implements Container {
        private WeaponModSlot slot(int index) {
            return WeaponModSlot.values()[index];
        }

        @Override
        public int getContainerSize() {
            return MODS;
        }

        @Override
        public boolean isEmpty() {
            return weapon().isEmpty() || WeaponModding.of(weapon()).isEmpty();
        }

        @Override
        public ItemStack getItem(int index) {
            if (weapon().isEmpty()) {
                return ItemStack.EMPTY;
            }
            WeaponModType fitted = WeaponModding.of(weapon()).in(slot(index));
            return fitted == null ? ItemStack.EMPTY : WeaponModding.item(fitted);
        }

        @Override
        public ItemStack removeItem(int index, int count) {
            return count <= 0 ? ItemStack.EMPTY : removeItemNoUpdate(index);
        }

        @Override
        public ItemStack removeItemNoUpdate(int index) {
            ItemStack removed = getItem(index);
            if (!removed.isEmpty()) {
                WeaponModding.set(weapon(), WeaponModding.of(weapon()).with(slot(index), null));
                fitMagazine();
                setChanged();
                click();
            }
            return removed;
        }

        @Override
        public void setItem(int index, ItemStack stack) {
            if (weapon().isEmpty()) {
                return;
            }
            WeaponModType type = stack.getItem() instanceof WeaponModItem mod ? mod.type() : null;
            WeaponModding.set(weapon(), WeaponModding.of(weapon()).with(slot(index), type));
            fitMagazine();
            setChanged();
            click();
        }

        @Override
        public void setChanged() {
            weapon.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            if (!weapon().isEmpty()) {
                WeaponModding.set(weapon(), WeaponMods.NONE);
            }
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}

package com.projectrebirth.weapons;

import java.util.ArrayList;
import java.util.List;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.technology.energy.EnergyUtil;
import com.projectrebirth.technology.energy.ModEnergyStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.10.0, block F: what the charging stand of cells holds: its energy buffer and up to four cells, which it fills each tick at
 * weapons.energy.charger.cellRatePerTick. With energy.stationsNeedEnergy = false it charges for free, as the charging pad does;
 * an electromagnetic storm outside a sealed room slows it down as it does the other stations.
 */
public class CellChargerBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    private final ModEnergyStorage energy = new ModEnergyStorage(() -> RebirthConfig.CHARGER_CAPACITY.get(),
            () -> RebirthConfig.CHARGER_RECEIVE.get(), () -> 0, this::setChanged);
    private final NonNullList<ItemStack> cells = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    /** How fast it works in the storm now; counted once a second. */
    private float stormFactor = 1.0f;

    public CellChargerBlockEntity(BlockPos pos, BlockState state) {
        super(WeaponRegistry.CELL_CHARGER_ENTITY.get(), pos, state);
    }

    public ModEnergyStorage energy() {
        return energy;
    }

    public int count() {
        return (int) cells.stream().filter(cell -> !cell.isEmpty()).count();
    }

    /** Puts one cell on the stand; false if all places are taken. */
    public boolean insert(ItemStack cell) {
        for (int i = 0; i < SLOTS; i++) {
            if (cells.get(i).isEmpty()) {
                cells.set(i, cell);
                changed();
                return true;
            }
        }
        return false;
    }

    /** The fullest cell, taken off the stand; empty if none is on it. */
    public ItemStack takeFullest() {
        int best = -1;
        for (int i = 0; i < SLOTS; i++) {
            if (!cells.get(i).isEmpty() && (best < 0 || EnergyCellItem.charge(cells.get(i)) > EnergyCellItem.charge(cells.get(best)))) {
                best = i;
            }
        }
        if (best < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = cells.get(best);
        cells.set(best, ItemStack.EMPTY);
        changed();
        return taken;
    }

    /** Everything on the stand, taken off it (when the block is broken). */
    public List<ItemStack> removeAll() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            if (!cells.get(i).isEmpty()) {
                all.add(cells.get(i));
                cells.set(i, ItemStack.EMPTY);
            }
        }
        return all;
    }

    /** For tests: the cell in a place. */
    public ItemStack cell(int slot) {
        return cells.get(slot);
    }

    void serverTick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (server.getGameTime() % 20 == 0) {
            stormFactor = com.projectrebirth.environment.Emi.stationFactor(server, worldPosition);
            // cells put on by a structure or a command show on the stand too
            if (getBlockState().getValue(CellChargerBlock.CELLS) != count()) {
                server.setBlock(worldPosition, getBlockState().setValue(CellChargerBlock.CELLS, count()), 3);
            }
        }
        boolean free = !RebirthConfig.STATIONS_NEED_ENERGY.get();
        int rate = Math.round(RebirthConfig.CHARGER_RATE.get() * stormFactor);
        boolean gave = false;
        for (ItemStack cell : cells) {
            if (cell.isEmpty() || rate <= 0) {
                continue;
            }
            int wanted = Math.min(rate, EnergyCellItem.capacity() - EnergyCellItem.charge(cell));
            int amount = free ? wanted : Math.min(wanted, energy.getEnergyStored());
            if (amount > 0) {
                EnergyCellItem.setCharge(cell, EnergyCellItem.charge(cell) + amount);
                if (!free) {
                    energy.take(amount, false);
                }
                gave = true;
            }
        }
        if (gave) {
            setChanged();
        }
        if (getBlockState().getValue(CellChargerBlock.CHARGING) != gave) {
            server.setBlock(worldPosition, getBlockState().setValue(CellChargerBlock.CHARGING, gave), 3);
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide && getBlockState().getValue(CellChargerBlock.CELLS) != count()) {
            level.setBlock(worldPosition, getBlockState().setValue(CellChargerBlock.CELLS, count()), 3);
        }
    }

    /** The line shown on right-click with an empty hand. */
    public Component status() {
        return Component.translatable("message.projectrebirth.cell_charger.status", EnergyUtil.format(energy.getEnergyStored()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("energy", energy.saved());
        ContainerHelper.saveAllItems(tag, cells, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.load(tag.getInt("energy"));
        ContainerHelper.loadAllItems(tag, cells, registries);
    }
}

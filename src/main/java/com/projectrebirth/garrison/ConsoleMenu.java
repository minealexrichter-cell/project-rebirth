package com.projectrebirth.garrison;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** The console's window (1.7.0, block D): no slots; what it shows comes as {@link ConsoleView}, what is pressed goes back as actions. */
public class ConsoleMenu extends AbstractContainerMenu {
    public static final int BUTTON_WAVE_ORDER = 0;
    private final BlockPos pos;
    @Nullable private final net.minecraft.server.level.ServerLevel raidLevel;
    private final net.minecraft.world.inventory.DataSlot raidDirection = net.minecraft.world.inventory.DataSlot.standalone();
    private final net.minecraft.world.inventory.DataSlot noise = net.minecraft.world.inventory.DataSlot.standalone();
    private final net.minecraft.world.inventory.DataSlot wave = net.minecraft.world.inventory.DataSlot.standalone();
    private final net.minecraft.world.inventory.DataSlot waveSeconds = net.minecraft.world.inventory.DataSlot.standalone();
    private final net.minecraft.world.inventory.DataSlot waveOrder = net.minecraft.world.inventory.DataSlot.standalone();
    /** On the client: the last view the server sent. */
    @Nullable
    private ConsoleView view;

    public ConsoleMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, buf.readBlockPos());
    }

    public ConsoleMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(GarrisonRegistry.CONSOLE_MENU.get(), containerId);
        this.pos = pos;
        addDataSlot(raidDirection);
        addDataSlot(noise);
        addDataSlot(wave);
        addDataSlot(waveSeconds);
        addDataSlot(waveOrder);
        raidLevel = inventory.player.level() instanceof net.minecraft.server.level.ServerLevel server ? server : null;
        if (raidLevel != null) {
            refreshAlerts();
        }
    }

    @Override
    public void broadcastChanges() {
        if (raidLevel != null && raidLevel.getGameTime() % 20 == 0) {
            refreshAlerts();
        }
        super.broadcastChanges();
    }

    public int raidDirection() {
        return raidDirection.get();
    }

    private void refreshAlerts() {
        raidDirection.set(com.projectrebirth.machinemind.MindRaids.warning(raidLevel, pos));
        noise.set(com.projectrebirth.environment.LocalEvents.noise(raidLevel, pos));
        var alert = com.projectrebirth.environment.LocalEvents.alert(raidLevel, pos);
        wave.set(alert == null ? 0 : alert.direction() + (alert.active() ? 5 : 1));
        waveSeconds.set(alert == null ? 0 : alert.seconds());
        if (raidLevel.getBlockEntity(pos) instanceof ConsoleBlockEntity console) waveOrder.set(console.waveOrder().ordinal());
    }

    public int noise() {
        return noise.get();
    }

    public com.projectrebirth.environment.LocalEvents.Alert wave() {
        int value = wave.get();
        return value == 0 ? null : new com.projectrebirth.environment.LocalEvents.Alert(
                com.projectrebirth.environment.LocalEvents.Kind.WAVE, waveSeconds.get(), (value - 1) % 4, value > 4);
    }

    public int waveOrder() {
        return waveOrder.get();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_WAVE_ORDER || !(player instanceof net.minecraft.server.level.ServerPlayer)
                || !stillValid(player) || !(player.level().getBlockEntity(pos) instanceof ConsoleBlockEntity console)) return false;
        console.cycleWaveOrder();
        waveOrder.set(console.waveOrder().ordinal());
        return true;
    }

    public BlockPos pos() {
        return pos;
    }

    @Nullable
    public ConsoleView view() {
        return view;
    }

    public void setView(ConsoleView view) {
        this.view = view;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof ConsoleBlockEntity console && console.mayCommand(player)
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

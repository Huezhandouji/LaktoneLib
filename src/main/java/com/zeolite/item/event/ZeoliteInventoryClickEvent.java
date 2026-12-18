package com.zeolite.item.event;

import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

public final class ZeoliteInventoryClickEvent extends ZeoliteInventoryInteractionEvent {

    private final ItemStack currentItem;
    private final int rawSlot;
    private final int slot;

    public ZeoliteInventoryClickEvent(InventoryClickEvent rawEvent) {
        super(rawEvent, rawEvent.getCursor());
        this.currentItem = rawEvent.getCurrentItem();
        this.rawSlot = rawEvent.getRawSlot();
        this.slot = rawEvent.getSlot();
    }

    @Override
    public InventoryClickEvent getRawEvent() {
        return (InventoryClickEvent) super.getRawEvent();
    }

    public ItemStack getCurrentItem() {
        return currentItem;
    }

    public int getRawSlot() {
        return rawSlot;
    }

    public int getSlot() {
        return slot;
    }

    /** 是否 shift 点击（SHIFT_LEFT / SHIFT_RIGHT）。 */
    public boolean isShiftClick() {
        return getRawEvent().getClick().isShiftClick();
    }

    /**
     * 是否普通左/右键点击（含 shift 快速移动）拿起或点按被点格物品。
     * <p>要求光标为空；放入、交换、丢弃、换手、数字键、双击收集、中键等作用于别处物品的点击都不算。
     */
    public boolean isNormalClick() {
        ClickType click = getRawEvent().getClick();
        ItemStack cursor = getCursorItem();
        return (click == ClickType.LEFT || click == ClickType.RIGHT
                || click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT)
                && currentItem != null && !currentItem.isEmpty()
                && (cursor == null || cursor.isEmpty());
    }
}

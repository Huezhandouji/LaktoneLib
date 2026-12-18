package com.zeolite.item;

import com.zeolite.item.event.LiInventoryClickEvent;
import com.zeolite.item.event.LiInventoryDragEvent;
import com.zeolite.item.event.LiItemInteractionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.bukkit.event.inventory.ClickType;

public class ItemInteractionDefinition {

    private String id;

    private final List<Consumer<LiItemInteractionEvent>> itemInteractionListeners;
    private final List<Consumer<LiInventoryClickEvent>> clickListeners;
    private final List<Consumer<LiInventoryDragEvent>> dragListeners;

    private ItemInteractionDefinition(String id, List<Consumer<LiItemInteractionEvent>> itemInteractionListeners,
                                     List<Consumer<LiInventoryClickEvent>> clickHandlers,
                                     List<Consumer<LiInventoryDragEvent>> dragHandlers) {
        this.id = id;
        this.itemInteractionListeners = itemInteractionListeners;
        this.clickListeners = clickHandlers;
        this.dragListeners = dragHandlers;
    }

    public static Builder createBuilder(String id) {
        return new Builder(id);
    }

    public static final class Builder {
        private String id;
        private List<Consumer<LiItemInteractionEvent>> itemInteractionListeners = new ArrayList<>();
        private List<Consumer<LiInventoryClickEvent>> clickListeners = new ArrayList<>();
        private List<Consumer<LiInventoryDragEvent>> dragListeners = new ArrayList<>();

        // ===== 便捷方法的开关 =====
        private boolean isCanDrop = false;
        private boolean isCanMoveInInventory = false;

        public ItemInteractionDefinition build() {
            if(!isCanDrop){
                addItemInteractionListener(new DropBlocker());
                // 背包内 Q / Ctrl+Q 丢弃悬停格物品、把光标物品丢出窗口（WINDOW_BORDER_*）都不触发
                // PlayerDropItemEvent，DropBlocker 管不到，须在点击事件里一并拦截
                addInventoryClickListener(new InventoryDropBlocker());
            }
            if(!isCanMoveInInventory){
                addInventoryClickListener(new InventoryMoveBlocker());
                // 拖拽同样能把物品挪出原格，单独拦截
                addInventoryDragListener(new InventoryDragBlocker());
                // 背包内的 F 换手走 SWAP_OFFHAND 点击，已被 InventoryMoveBlocker 拦截；
                // 背包外的 F 换手发布为 SWAP_HAND 物品交互事件，须在物品交互通道拦截
                addItemInteractionListener(new SwapHandBlocker());
            }

            return new ItemInteractionDefinition(id, itemInteractionListeners, clickListeners, dragListeners);
        }

        private Builder(String id) {
            this.id = id;
        }

        // ===== 加监听器 =====

        public Builder addItemInteractionListener(Consumer<LiItemInteractionEvent> itemInteractionListener) {
            this.itemInteractionListeners.add(itemInteractionListener);
            return this;
        }

        public Builder addInventoryClickListener(Consumer<LiInventoryClickEvent> clickListener) {
            this.clickListeners.add(clickListener);
            return this;
        }

        public Builder addInventoryDragListener(Consumer<LiInventoryDragEvent> dragListener) {
            this.dragListeners.add(dragListener);
            return this;
        }

        // ===== 便捷方法 =====

        public Builder canDrop(boolean is) {
            this.isCanDrop = is;
            return this;
        }

        public Builder canMoveInInventory(boolean is) {
            this.isCanMoveInInventory = is;
            return this;
        }
    }

    // ===== GETTERS =====

    public String getId() {
        return id;
    }

    public List<Consumer<LiItemInteractionEvent>> getItemInteractionListeners() {
        return itemInteractionListeners;
    }

    public List<Consumer<LiInventoryClickEvent>> getClickListeners() {
        return clickListeners;
    }

    public List<Consumer<LiInventoryDragEvent>> getDragListeners() {
        return dragListeners;
    }

    private static final class DropBlocker implements Consumer<LiItemInteractionEvent> {
        @Override
        public void accept(LiItemInteractionEvent lEvent) {
            if(lEvent.getType() == ItemInteractionType.DROP){
                lEvent.setCanceled(true);
            }
        }
    }

    private static final class InventoryMoveBlocker implements Consumer<LiInventoryClickEvent> {
        @Override
        public void accept(LiInventoryClickEvent lEvent) {
            lEvent.setCanceled(true);
        }
    }

    // 拦截背包内的丢弃：Q / Ctrl+Q 丢悬停格物品，WINDOW_BORDER_* 把光标物品丢到窗口外
    private static final class InventoryDropBlocker implements Consumer<LiInventoryClickEvent> {
        @Override
        public void accept(LiInventoryClickEvent lEvent) {
            ClickType click = lEvent.getRawEvent().getClick();
            if(click == ClickType.DROP || click == ClickType.CONTROL_DROP
                    || click == ClickType.WINDOW_BORDER_LEFT || click == ClickType.WINDOW_BORDER_RIGHT){
                lEvent.setCanceled(true);
            }
        }
    }

    // 拦截拖拽移动（分发到本类即说明被拖物品带本定义的标记）
    private static final class InventoryDragBlocker implements Consumer<LiInventoryDragEvent> {
        @Override
        public void accept(LiInventoryDragEvent lEvent) {
            lEvent.setCanceled(true);
        }
    }

    // 拦截背包外的 F 换手（分发到本类即说明参与换手的物品带本定义的标记）
    private static final class SwapHandBlocker implements Consumer<LiItemInteractionEvent> {
        @Override
        public void accept(LiItemInteractionEvent lEvent) {
            if(lEvent.getType() == ItemInteractionType.SWAP_HAND){
                lEvent.setCanceled(true);
            }
        }
    }
}

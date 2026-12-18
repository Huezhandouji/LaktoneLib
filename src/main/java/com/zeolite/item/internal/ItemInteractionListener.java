package com.zeolite.item.internal;

import com.zeolite.internal.ZeoliteEventBus;
import com.zeolite.item.ItemInteractionType;
import com.zeolite.item.event.ZeoliteItemInteractionEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.ApiStatus;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@ApiStatus.Internal
public class ItemInteractionListener implements Listener {

    private final JavaPlugin plugin;

    public ItemInteractionListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // 丢出物品时的挥手会触发左键事件：记录丢出物品的 tick，该 tick 内的左键事件一律忽略
    private final Map<UUID, Integer> lastDropTick = new HashMap<>();
    // 右键方块未被客户端判定为已消耗时，同一 tick 内会紧接着补发一个右键空气数据包：
    // 记录右键方块的 tick，同 tick 内同手的右键空气视为同一次点击忽略；按手别分开记录，避免吞掉另一只手的合法右键空气
    private final Map<UUID, EnumMap<EquipmentSlot, Integer>> lastRightClickTick = new HashMap<>();

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        UUID pid = event.getPlayer().getUniqueId();
        lastDropTick.put(pid, plugin.getServer().getCurrentTick());

        ZeoliteItemInteractionEvent zEvent = ZeoliteEventBus.get().publish(new ZeoliteItemInteractionEvent(event));
        if(zEvent.isCanceled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerInteract(final PlayerInteractEvent event) {
        EquipmentSlot hand = event.getHand();
        // PHYSICAL 等事件的 getHand() 可能为 null（可空签名），说明不是左右键点击，直接忽略，防止 switch NPE
        if(hand == null) {
            return;
        }
        switch (hand){
            case EquipmentSlot.HAND -> handleInteract(event, EquipmentSlot.HAND);
            case EquipmentSlot.OFF_HAND -> handleInteract(event, EquipmentSlot.OFF_HAND);
        }
    }

    private void handleInteract(final PlayerInteractEvent event, final EquipmentSlot hand) {
        UUID pid = event.getPlayer().getUniqueId();
        int currentTick = plugin.getServer().getCurrentTick();
        Action action = event.getAction();

        if(action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            // 丢出物品触发的挥手不是真正的左键，丢出所在 tick 内的左键事件直接忽略
            if(currentTick == lastDropTick.getOrDefault(pid, -1)) {
                return;
            }
            publishInteraction(event, ItemInteractionType.LEFT_CLICK, hand);
        }
        else if(action == Action.RIGHT_CLICK_BLOCK || action == Action.RIGHT_CLICK_AIR) {
            // 右键方块未被消耗时客户端会补发右键空气包，同 tick 内同手的右键空气视为同一次点击，忽略
            if(action == Action.RIGHT_CLICK_BLOCK) {
                lastRightClickTick.computeIfAbsent(pid, k -> new EnumMap<>(EquipmentSlot.class))
                        .put(event.getHand(), currentTick);
            }
            else if(isSameTickRightClickBlock(pid, event.getHand(), currentTick)) {
                return;
            }
            publishInteraction(event, ItemInteractionType.RIGHT_CLICK, hand);
        }
        // PHYSICAL（踩压力板/绊线等）不是玩家点击，不转发
    }

    private void publishInteraction(final PlayerInteractEvent event, final ItemInteractionType type, final EquipmentSlot hand) {
        ZeoliteItemInteractionEvent zEvent = ZeoliteEventBus.get().publish(
                new ZeoliteItemInteractionEvent(event, type, hand));
        if(zEvent.isCanceled()) {
            event.setCancelled(true);
        }
    }

    // 背包外的 F 键换手（背包内的 F 走 SWAP_OFFHAND 点击，归 InventoryInteractionListener 管）
    @EventHandler
    public void onPlayerSwapHandItems(final PlayerSwapHandItemsEvent event) {
        ZeoliteItemInteractionEvent zEvent = ZeoliteEventBus.get().publish(new ZeoliteItemInteractionEvent(event));
        if(zEvent.isCanceled()) {
            event.setCancelled(true);
        }
    }

    // 该玩家该手在本 tick 内是否右键过方块（补发的右键空气与之一致才算同一次点击）
    private boolean isSameTickRightClickBlock(final UUID pid, final EquipmentSlot hand, final int currentTick) {
        final EnumMap<EquipmentSlot, Integer> handTicks = lastRightClickTick.get(pid);
        return handTicks != null && currentTick == handTicks.getOrDefault(hand, -1);
    }

    // 玩家退出后不会再有交互事件，清掉去重记录，防止 Map 随人数无限增长
    @EventHandler
    public void onPlayerQuit(final PlayerQuitEvent event) {
        final UUID pid = event.getPlayer().getUniqueId();
        lastDropTick.remove(pid);
        lastRightClickTick.remove(pid);
    }

}

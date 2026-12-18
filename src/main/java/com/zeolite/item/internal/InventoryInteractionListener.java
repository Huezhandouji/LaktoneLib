package com.zeolite.item.internal;


import com.zeolite.internal.LiEventBus;
import com.zeolite.item.event.LiInventoryClickEvent;
import com.zeolite.item.event.LiInventoryDragEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public class InventoryInteractionListener implements Listener {

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        LiInventoryClickEvent lEvent = LiEventBus.get().publish(new LiInventoryClickEvent(event));
        if(lEvent.isCanceled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        LiInventoryDragEvent lEvent = LiEventBus.get().publish(new LiInventoryDragEvent(event));
        if(lEvent.isCanceled()) {
            event.setCancelled(true);
        }
    }
}

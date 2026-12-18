package com.zeolite.inventoryMenu;

import com.zeolite.internal.LazyModuleHost;
import com.zeolite.internal.ModuleBootstrap;
import com.zeolite.internal.ZeoliteEventBus;
import com.zeolite.inventoryMenu.internal.MenuHolder;
import com.zeolite.inventoryMenu.internal.MenuListener;
import com.zeolite.item.ItemInteractionManager;
import com.zeolite.item.event.ZeoliteInventoryClickEvent;
import com.zeolite.item.event.ZeoliteInventoryDragEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.ApiStatus;

/**
 * 菜单模块管理器：点击/拖拽/关闭的路由入口。点击/拖拽经事件总线订阅 item 模块的事件，
 * 关闭与手部锁定由 {@link MenuListener} 直接监听 Bukkit 事件。
 * <p>外部插件只需 {@code XxxMenu.open(player)}，无需使用本类。
 */
@ApiStatus.Internal
public final class InventoryMenuManager {

    private static final LazyModuleHost<InventoryMenuManager> HOST =
        LazyModuleHost.of("inventory_menu_manager", InventoryMenuManager::create);

    private InventoryMenuManager() {
    }

    public static InventoryMenuManager get() {
        return HOST.get();
    }

    private static InventoryMenuManager create() {
        JavaPlugin plugin = ModuleBootstrap.plugin();
        // 点击/拖拽经 item 模块的事件分发：先确保它的监听器已注册，否则总线上没有事件
        ItemInteractionManager.get();
        InventoryMenuManager instance = new InventoryMenuManager();
        plugin.getServer().getPluginManager().registerEvents(new MenuListener(), plugin);
        ZeoliteEventBus.get().subscribe(ZeoliteInventoryClickEvent.class, instance::onInventoryClick);
        ZeoliteEventBus.get().subscribe(ZeoliteInventoryDragEvent.class, instance::onInventoryDrag);
        return instance;
    }

    // ===== 事件路由 =====

    /** 总线路由：顶部背包是菜单时交给菜单实例分发。 */
    public void onInventoryClick(ZeoliteInventoryClickEvent zEvent) {
        InventoryMenu<?> menu = MenuHolder.menuOf(zEvent.getInventory());
        if (menu != null) {
            menu.handleClick(zEvent);
        }
    }

    /** 总线路由：顶部背包是菜单时交给菜单实例分发。 */
    public void onInventoryDrag(ZeoliteInventoryDragEvent zEvent) {
        InventoryMenu<?> menu = MenuHolder.menuOf(zEvent.getInventory());
        if (menu != null) {
            menu.handleDrag(zEvent);
        }
    }

    /** Bukkit 路由（MenuListener 转发）：菜单关闭回调。 */
    public void handleClose(InventoryCloseEvent event) {
        InventoryMenu<?> menu = MenuHolder.menuOf(event.getInventory());
        if (menu != null) {
            menu.handleClose(event);
        }
    }
}

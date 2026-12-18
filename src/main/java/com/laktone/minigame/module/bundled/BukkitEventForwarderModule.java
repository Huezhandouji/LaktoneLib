package com.laktone.minigame.module.bundled;

import com.laktone.minigame.event.MgBukkitForwardedCancellableEvent;
import com.laktone.minigame.event.MgBukkitForwardedCancellablePlayerEvent;
import com.laktone.minigame.event.MgBukkitForwardedEvent;
import com.laktone.minigame.event.MgBukkitForwardedPlayerEvent;
import com.laktone.minigame.event.builtin.MgBlockBreakEvent;
import com.laktone.minigame.event.builtin.MgBlockPlaceEvent;
import com.laktone.minigame.event.builtin.MgPlayerDeathEvent;
import com.laktone.minigame.event.builtin.MgPlayerInteractEvent;
import com.laktone.minigame.event.builtin.MgPlayerJoinEvent;
import com.laktone.minigame.event.builtin.MgPlayerMoveEvent;
import com.laktone.minigame.event.builtin.MgPlayerQuitEvent;
import com.laktone.minigame.event.builtin.MgPlayerRespawnEvent;
import com.laktone.minigame.IMiniGame;
import com.laktone.minigame.module.GameModule;
import com.laktone.minigame.player.ManagedPlayer;
import lombok.val;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Bukkit 事件转发模块：监听常见 Bukkit 事件，包装成 Mg 事件发布到 {@link EventBusModule}。
 * <p>Mg 事件只持有原始 Bukkit 事件（{@link MgBukkitForwardedEvent#getRawEvent()}），不逐个拷贝其数据；
 * 非玩家事件按可否取消继承 {@link MgBukkitForwardedEvent} / {@link MgBukkitForwardedCancellableEvent}，
 * 玩家事件继承 {@link MgBukkitForwardedPlayerEvent} / {@link MgBukkitForwardedCancellablePlayerEvent}，
 * 本模块按此基类重载转发方法（编译期决定走哪个）。
 * <p>玩家事件只转发名册内玩家的：名册取自已安装的 {@link PlayerManagerModule}，托管实例随事件下发；
 * 未安装玩家管理器时不转发玩家事件。
 * <p>监听器随模块启停注册/注销，事件只在游戏运行期间流入总线；
 * 总线被单独禁用的期间发布被其静默忽略（见 GreenrobotEventBusModule 的契约）。
 * <p>启用要求事件总线模块已安装，缺失时抛 {@link IllegalStateException}（fail-fast，游戏启动失败）。
 * <p>可取消事件双向同步：已被取消的 Bukkit 事件不再转发（ignoreCancelled）；
 * 转发后若 Mg 事件被总线监听器取消，取消状态写回它持有的原 Bukkit 事件。
 */
public class BukkitEventForwarderModule extends GameModule implements Listener {

    private EventBusModule eventBusModule;
    // 已安装的玩家管理器：玩家事件按其名册过滤，为空时不转发玩家事件
    private List<PlayerManagerModule> playerManagers = List.of();

    @Override
    public final void onEnable(IMiniGame game) {
        this.eventBusModule = game.getModuleManager().getModuleFirst(EventBusModule.class);
        if (this.eventBusModule == null) {
            // 总线是游戏的内置模块，正常装配下不会缺失；缺失即装配错误，fail-fast
            throw new IllegalStateException("EventBusModule is not installed; BukkitEventForwarderModule requires an event bus");
        }
        this.playerManagers = game.getModuleManager().getAllModulesByClass(PlayerManagerModule.class);
        val plugin = game.getPlugin();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public final void onDisable(IMiniGame game) {
        // 先注销监听再清引用：注销之后不会有事件进入本模块的处理器
        HandlerList.unregisterAll(this);
        this.playerManagers = List.of();
        this.eventBusModule = null;
    }

    // ===== 转发 =====

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        val managed = managedPlayer(event.getPlayer());
        if (managed != null) forward(new MgPlayerJoinEvent(event, managed));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        val managed = managedPlayer(event.getPlayer());
        if (managed != null) forward(new MgPlayerQuitEvent(event, managed));
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        val managed = managedPlayer(event.getPlayer());
        if (managed != null) forward(new MgPlayerRespawnEvent(event, managed));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        val managed = managedPlayer(event.getEntity());
        if (managed != null) forward(new MgPlayerDeathEvent(event, managed));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        val managed = managedPlayer(event.getPlayer());
        if (managed != null) forward(new MgPlayerMoveEvent(event, managed));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        val managed = managedPlayer(event.getPlayer());
        if (managed != null) forward(new MgPlayerInteractEvent(event, managed));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        forward(new MgBlockBreakEvent(event));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        forward(new MgBlockPlaceEvent(event));
    }

    // 名册内的托管实例；未安装玩家管理器或玩家不在名册时为 null
    @Nullable
    private ManagedPlayer managedPlayer(@NotNull Player rawPlayer) {
        for (val manager : playerManagers) {
            val managed = manager.findPlayer(rawPlayer);
            if (managed != null) return managed;
        }
        return null;
    }

    // ===== 转发方式：按 Mg 事件的基类重载 =====

    // 不可取消的 Mg 事件：直接发布
    private void forward(MgBukkitForwardedEvent<?> mgEvent) {
        eventBusModule.publishEvent(mgEvent);
    }

    // 可取消的 Mg 事件：发布后回写取消状态，被总线监听器取消时同步取消它持有的原 Bukkit 事件
    private void forward(MgBukkitForwardedCancellableEvent<?> mgEvent) {
        eventBusModule.publishEvent(mgEvent);
        if (mgEvent.isCancelled()) ((Cancellable) mgEvent.getRawEvent()).setCancelled(true);
    }

    private void forward(MgBukkitForwardedPlayerEvent<?> mgEvent) {
        eventBusModule.publishEvent(mgEvent);
    }

    private void forward(MgBukkitForwardedCancellablePlayerEvent<?> mgEvent) {
        eventBusModule.publishEvent(mgEvent);
        if (mgEvent.isCancelled()) ((Cancellable) mgEvent.getRawEvent()).setCancelled(true);
    }
}

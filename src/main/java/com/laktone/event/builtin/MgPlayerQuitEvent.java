package com.laktone.event.builtin;

import com.laktone.event.MgBukkitForwardedPlayerEvent;
import com.laktone.player.ManagedPlayer;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * 玩家退出服务器，对应 Bukkit 的 PlayerQuitEvent。
 */
public class MgPlayerQuitEvent extends MgBukkitForwardedPlayerEvent<PlayerQuitEvent> {

    public MgPlayerQuitEvent(PlayerQuitEvent rawEvent, ManagedPlayer managedPlayer) {
        super(rawEvent, rawEvent.getPlayer(), managedPlayer);
    }

}

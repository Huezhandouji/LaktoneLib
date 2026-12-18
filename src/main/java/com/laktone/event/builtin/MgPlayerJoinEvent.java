package com.laktone.event.builtin;

import com.laktone.event.MgBukkitForwardedPlayerEvent;
import com.laktone.player.ManagedPlayer;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * 玩家加入服务器，对应 Bukkit 的 PlayerJoinEvent。
 */
public class MgPlayerJoinEvent extends MgBukkitForwardedPlayerEvent<PlayerJoinEvent> {

    public MgPlayerJoinEvent(PlayerJoinEvent rawEvent, ManagedPlayer managedPlayer) {
        super(rawEvent, rawEvent.getPlayer(), managedPlayer);
    }

}

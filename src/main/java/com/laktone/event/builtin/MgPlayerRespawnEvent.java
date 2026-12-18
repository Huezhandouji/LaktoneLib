package com.laktone.event.builtin;

import com.laktone.event.MgBukkitForwardedPlayerEvent;
import com.laktone.player.ManagedPlayer;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * 玩家重生，对应 Bukkit 的 PlayerRespawnEvent。
 */
public class MgPlayerRespawnEvent extends MgBukkitForwardedPlayerEvent<PlayerRespawnEvent> {

    public MgPlayerRespawnEvent(PlayerRespawnEvent rawEvent, ManagedPlayer managedPlayer) {
        super(rawEvent, rawEvent.getPlayer(), managedPlayer);
    }

}

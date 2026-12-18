package com.laktone.minigame.event.builtin;

import com.laktone.minigame.event.MgBukkitForwardedCancellablePlayerEvent;
import com.laktone.minigame.player.ManagedPlayer;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * 玩家移动，对应 Bukkit 的 PlayerMoveEvent。
 * <p>可取消。取消后本次移动不生效。
 */
public class MgPlayerMoveEvent extends MgBukkitForwardedCancellablePlayerEvent<PlayerMoveEvent> {

    public MgPlayerMoveEvent(PlayerMoveEvent rawEvent, ManagedPlayer managedPlayer) {
        super(rawEvent, rawEvent.getPlayer(), managedPlayer);
    }

    public Location getFrom() {
        return getRawEvent().getFrom();
    }

    public Location getTo() {
        return getRawEvent().getTo();
    }

}

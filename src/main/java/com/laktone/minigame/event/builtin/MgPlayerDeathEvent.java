package com.laktone.minigame.event.builtin;

import com.laktone.minigame.event.MgBukkitForwardedCancellablePlayerEvent;
import com.laktone.minigame.player.ManagedPlayer;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * 玩家死亡，对应 Bukkit 的 PlayerDeathEvent。
 * <p>可取消：取消后本次死亡被阻止（Paper 的 EntityDeathEvent 支持取消）。
 */
public class MgPlayerDeathEvent extends MgBukkitForwardedCancellablePlayerEvent<PlayerDeathEvent> {

    public MgPlayerDeathEvent(PlayerDeathEvent rawEvent, ManagedPlayer managedPlayer) {
        super(rawEvent, rawEvent.getEntity(), managedPlayer);
    }

}

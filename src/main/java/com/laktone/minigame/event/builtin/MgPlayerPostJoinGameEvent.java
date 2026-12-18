package com.laktone.minigame.event.builtin;

import com.laktone.minigame.event.MgPlayerEvent;
import com.laktone.minigame.module.bundled.PlayerManagerModule;
import com.laktone.minigame.player.ManagedPlayer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 玩家加入游戏事件（不可取消）。
 * <p>发布意味着玩家已正式加入管理器名册，托管实例可正常交互。
 */
public class MgPlayerPostJoinGameEvent extends MgPlayerEvent {

    // 发布该事件的管理器
    @Getter
    private final PlayerManagerModule source;

    public MgPlayerPostJoinGameEvent(@NotNull PlayerManagerModule source, @NotNull Player rawPlayer, @NotNull ManagedPlayer managedPlayer) {
        super(rawPlayer, managedPlayer);
        this.source = source;
    }
}

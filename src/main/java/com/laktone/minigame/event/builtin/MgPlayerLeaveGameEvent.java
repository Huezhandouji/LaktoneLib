package com.laktone.minigame.event.builtin;

import com.laktone.minigame.event.MgPlayerEvent;
import com.laktone.minigame.module.bundled.PlayerManagerModule;
import com.laktone.minigame.player.ManagedPlayer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 玩家退出游戏事件（不可取消）。
 * <p>由玩家管理器在 leavePlayer 流程中发布，触发时玩家仍在名册；
 * 事件返回后管理器将其移出并终结实例。
 * <p>玩家离线时 rawPlayer 为 null，以 {@link #getManagedPlayer()} 为准。
 */
public class MgPlayerLeaveGameEvent extends MgPlayerEvent {

    // 发布该事件的管理器
    @Getter
    private final PlayerManagerModule source;

    public MgPlayerLeaveGameEvent(@NotNull PlayerManagerModule source, @Nullable Player rawPlayer, @NotNull ManagedPlayer managedPlayer) {
        super(rawPlayer, managedPlayer);
        this.source = source;
    }
}

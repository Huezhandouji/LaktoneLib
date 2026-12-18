package com.laktone.minigame.event;

import com.laktone.minigame.player.ManagedPlayer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * 由 Bukkit PlayerEvent 转发而来的 LaktoneMiniGameEvent 基类
 * managedPlayer 为转发时该玩家在名册中的托管实例
 */
public abstract class MgBukkitForwardedPlayerEvent<T extends Event> extends MgPlayerEvent {

    @Getter
    private final T rawEvent;

    public MgBukkitForwardedPlayerEvent(@NotNull T rawEvent, @NotNull Player rawPlayer, @NotNull ManagedPlayer managedPlayer) {
        super(rawPlayer, managedPlayer);
        this.rawEvent = Objects.requireNonNull(rawEvent, "rawEvent");
    }

}

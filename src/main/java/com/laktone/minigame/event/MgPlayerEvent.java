package com.laktone.minigame.event;

import com.laktone.minigame.player.ManagedPlayer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;


public abstract class MgPlayerEvent extends LaktoneMiniGameEvent {

    @Nullable @Getter
    private final Player rawPlayer;

    @Getter
    private final ManagedPlayer managedPlayer;

    public MgPlayerEvent(@Nullable Player rawPlayer, ManagedPlayer managedPlayer) {
        this.rawPlayer = rawPlayer;
        this.managedPlayer = managedPlayer;
    }

}

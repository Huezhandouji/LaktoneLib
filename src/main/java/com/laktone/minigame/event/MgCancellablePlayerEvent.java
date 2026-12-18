package com.laktone.minigame.event;

import com.laktone.minigame.player.ManagedPlayer;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;

public abstract class MgCancellablePlayerEvent extends MgPlayerEvent implements ICancellable {

    @Getter @Setter
    private boolean cancelled;

    public MgCancellablePlayerEvent(@NonNull Player rawPlayer, ManagedPlayer managedPlayer) {
        super(rawPlayer, managedPlayer);
        this.cancelled = false;
    }

    @Override
    public boolean isCancellable() {
        return true;
    }

}

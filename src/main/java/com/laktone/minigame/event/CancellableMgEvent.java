package com.laktone.minigame.event;

import lombok.Getter;
import lombok.Setter;

public abstract class CancellableMgEvent extends LaktoneMiniGameEvent implements ICancellable {

    @Getter @Setter
    private boolean cancelled = false;

    @Override
    public boolean isCancellable() {
        return true;
    }

}

package com.laktone.event;

import lombok.Getter;
import lombok.Setter;

public abstract class CancellableLakEvent extends LakEvent implements ICancellable {

    @Getter @Setter
    private boolean cancelled = false;

    @Override
    public boolean isCancellable() {
        return true;
    }

}

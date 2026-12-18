package com.laktone.minigame.module.bundled;

import com.laktone.minigame.module.GameModule;
import org.jetbrains.annotations.NotNull;

public abstract class EventBusModule extends GameModule {

    abstract public void registerListener(@NotNull Object listener);

    abstract public void unregisterListener(@NotNull Object listener);

    abstract public void publishEvent(@NotNull Object event);

}

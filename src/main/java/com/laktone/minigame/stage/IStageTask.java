package com.laktone.minigame.stage;

import com.laktone.minigame.IMiniGame;
import com.laktone.minigame.IReusable;

public interface IStageTask extends IReusable {

    default void start(IMiniGame game) {}

    default boolean tick(IMiniGame game) {
        return true;
    }

    default void end(IMiniGame game) {}

    @Override
    default void reset() {}
}

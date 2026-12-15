package com.laktone.game.stage;

import com.laktone.game.IMiniGame;
import com.laktone.artifact.IReusable;

public interface IStageTask extends IReusable {

    default void start(IMiniGame game) {}

    default boolean tick(IMiniGame game) {
        return true;
    }

    default void end(IMiniGame game) {}

    @Override
    default void reset() {}
}

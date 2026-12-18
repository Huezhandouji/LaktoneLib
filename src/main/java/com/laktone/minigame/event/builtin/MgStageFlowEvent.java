package com.laktone.minigame.event.builtin;

import com.laktone.minigame.event.LaktoneMiniGameEvent;
import lombok.Getter;
import lombok.Setter;

public class MgStageFlowEvent extends LaktoneMiniGameEvent {

    @Getter
    private final int oldStageIndex;

    @Getter
    private final int originalNextStageIndex;

    @Getter @Setter
    private int nextStageIndex;

    public MgStageFlowEvent(int oldStageIndex, int originalNextStageIndex) {
        this.oldStageIndex = oldStageIndex;
        this.originalNextStageIndex = originalNextStageIndex;
        this.nextStageIndex = originalNextStageIndex;
    }

}

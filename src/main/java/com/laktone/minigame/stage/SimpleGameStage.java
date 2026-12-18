package com.laktone.minigame.stage;

import com.laktone.minigame.IMiniGame;

/**
 * 最基本的阶段：一个带 onStart / onTick / onEnd 生命周期的对象。
 * <p>钩子依靠继承覆写。
 */
public class SimpleGameStage implements IStageRunner {

    private State state = State.PENDING;
    private boolean busy;

    // ===== 钩子 =====

    /**
     * 本阶段开始时调用一次：第一次 tick 的开头。下一次 tick 才开始调用 onTick
     */
    protected void onStart(IMiniGame game) {
    }

    /**
     * 每次驱动调用一次
     * @return true 表示本阶段结束
     */
    protected boolean onTick(IMiniGame game) {
        return true;
    }

    /**
     * 本阶段结束时调用一次。自然结束、被 abort、onStart / onTick 抛异常时都会调用
     */
    protected void onEnd(IMiniGame game) {
    }

    /**
     * 复位阶段自身的状态。仅在本阶段未进行（尚未开始或已结束）时调用
     */
    protected void onReset() {
    }

    // ===== 生命周期 =====

    @Override
    public final boolean tick(IMiniGame game) {
        if (busy) throw new IllegalStateException("reentrant tick");

        busy = true;
        try {
            return switch (state) {
                case PENDING -> {
                    state = State.RUNNING;
                    try {
                        onStart(game);
                    } catch (RuntimeException e) {
                        endAfterFailure(game, e);
                        throw e;
                    }
                    yield false;
                }
                case RUNNING -> {
                    boolean done;
                    try {
                        done = onTick(game);
                    } catch (RuntimeException e) {
                        endAfterFailure(game, e);
                        throw e;
                    }
                    if (!done) yield false;
                    state = State.DONE;
                    onEnd(game);
                    yield true;
                }
                case DONE -> true;
            };
        } finally {
            busy = false;
        }
    }

    @Override
    public final void abort(IMiniGame game) {
        if (busy) throw new IllegalStateException("reentrant abort");
        if (state != State.RUNNING) return;

        busy = true;
        try {
            state = State.DONE;
            onEnd(game);
        } finally {
            busy = false;
        }
    }

    @Override
    public final void reset() {
        if (busy) throw new IllegalStateException("reentrant reset");
        if (state == State.RUNNING) throw new IllegalStateException("abort before reset");

        busy = true;
        try {
            onReset();
            state = State.PENDING;
        } finally {
            busy = false;
        }
    }

    @Override
    public final boolean isDone() {
        return state == State.DONE;
    }

    // onStart / onTick 失败，本阶段直接结束，再抛出原异常
    private void endAfterFailure(IMiniGame game, RuntimeException failure) {
        state = State.DONE;
        try {
            onEnd(game);
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private enum State {
        PENDING,
        RUNNING,
        DONE
    }
}

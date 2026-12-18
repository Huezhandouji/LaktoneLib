package com.zeolite.internal;

/**
 * 库内事件基类，所有上 {@link ZeoliteEventBus} 的事件必须继承本类。
 * <p>取消只是建议性标志：{@link #setCanceled} 只置位，不中断总线分发，由发布方在 publish 返回后检查
 * {@link #isCanceled()} 决定是否继续原操作（如交互前发布"将发生 X"事件，任一模块取消即跳过默认行为）。
 * <p>事件对象是一次性载体，每次发布应新建实例：canceled 不随 publish 重置。
 * <p>暂随总线放在 internal 包，日后有模块的公共 API 需要暴露事件时再迁往公共包。
 * <p>内部骨架件，不对外承诺兼容。
 */
public abstract class ZeoliteEvent {

    // 取消标志；false = 未取消（初始态）。随总线单线程使用，无需 volatile
    private boolean canceled = false;

    /** 仅供子类构造。 */
    protected ZeoliteEvent() {
    }

    /**
     * 是否已被任一处理器取消。
     *
     * @return true = 已取消，发布方应跳过原操作
     */
    public boolean isCanceled() {
        return canceled;
    }

    /**
     * 置位或撤销取消。只改标志，不影响本次分发。
     *
     * @param canceled true = 取消，false = 撤销取消
     */
    public void setCanceled(final boolean canceled) {
        this.canceled = canceled;
    }
}

package com.zeolite.internal;

import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 库内事件总线：按事件类型订阅/发布，事件须继承 {@link ZeoliteEvent}。
 * <p>发布时沿事件继承链从子类到父类逐层匹配，子类事件同时送达各父类的订阅者，同级按订阅顺序。
 * 分发前对订阅列表取快照，处理器里订阅/退订不影响本次分发；处理器抛异常只记日志，不中断其余处理器。
 * <p>取消只是标志，不中断分发，由发布方在 publish 返回后检查 {@link ZeoliteEvent#isCanceled()}。
 * <p>非线程安全，须在同一线程使用（约定主线程）。
 * <p>模块间通信用共享实例 {@link #get()}：每个 install 代次一个新实例，订阅不跨代存活，模块须在自己的初始化里重新订阅。
 * 自行 new 的实例用于隔离事件流或测试，不做主线程断言。
 * <p>内部骨架件，不对外承诺兼容。
 */
@ApiStatus.Internal
public final class ZeoliteEventBus {

    // 处理器异常日志走 JUL，保持本类零 Bukkit 依赖、可在无服务器环境使用
    private static final Logger LOGGER = Logger.getLogger(ZeoliteEventBus.class.getName());

    // 共享实例宿主；initializer 为纯构造，零副作用
    private static final LazyModuleHost<ZeoliteEventBus> HOST =
        LazyModuleHost.of("event_bus", ZeoliteEventBus::new);

    // eventType → 有序订阅列表（订阅序即分发序）；空列表随最后一次退订移除，防止键累积
    private final Map<Class<?>, List<Consumer<?>>> listeners = new HashMap<>();

    /** 取库内共享事件总线，模块间通信的唯一入口。只能在主线程调用，且 ZeoliteLib 须已启用。 */
    public static ZeoliteEventBus get() {
        return HOST.get();
    }

    /** 创建一个空总线，用于隔离事件流或测试。 */
    public ZeoliteEventBus() {
    }

    /**
     * 订阅事件，返回可取消的令牌。同一处理器可对同一事件类型重复订阅，按次收到。
     * <p>层级匹配：订阅父类即收子类事件，处理器可以按键类型或其父类来接受事件。
     */
    public <T extends ZeoliteEvent> Subscription subscribe(final Class<T> eventType, final Consumer<? super T> handler) {
        if (eventType == null) {
            throw new IllegalArgumentException("eventType must not be null (ZeoliteEventBus.subscribe)");
        }
        if (handler == null) {
            throw new IllegalArgumentException("handler must not be null (ZeoliteEventBus.subscribe)");
        }
        final List<Consumer<?>> list = listeners.computeIfAbsent(eventType, k -> new ArrayList<>());
        list.add(handler);
        return new Subscription(eventType, handler);
    }

    /**
     * 发布事件，返回同一实例（已含处理器写入的取消标志），可写 {@code if (bus.publish(event).isCanceled()) ...}。
     * <p>事件是一次性载体，每次发布应新建实例：canceled 不随 publish 重置。
     */
    public <T extends ZeoliteEvent> T publish(final T event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null (ZeoliteEventBus.publish)");
        }
        // 对整条分发链一次性取快照（先子后父拼平），回调里的订阅/退订不影响本次分发
        final List<Consumer<?>> dispatchList = new ArrayList<>();
        for (Class<?> type = event.getClass(); ZeoliteEvent.class.isAssignableFrom(type); type = type.getSuperclass()) {
            final List<Consumer<?>> handlers = listeners.get(type);
            if (handlers != null) {
                dispatchList.addAll(handlers);
            }
        }
        for (final Consumer<?> handler : dispatchList) {
            dispatch(event, handler);
        }
        return event;
    }

    // 强转安全由 subscribe 的键控保证：分发只按事件继承链上的类型查表，事件运行时类型必为键类型的子类
    @SuppressWarnings("unchecked")
    private void dispatch(final ZeoliteEvent event, final Consumer<?> handler) {
        try {
            ((Consumer<ZeoliteEvent>) handler).accept(event);
        } catch (final Throwable t) {
            // 一个坏处理器不得饿死其余订阅者；Error 一并拦截以保证分发完整
            LOGGER.log(Level.SEVERE, "[ZeoliteLib:event-bus] handler for event "
                + event.getClass().getName() + " threw, continuing dispatch", t);
        }
    }

    /** 退订（幂等）。仅 {@link Subscription#unsubscribe()} 调用。 */
    private void unsubscribe(final Class<?> eventType, final Consumer<?> handler) {
        final List<Consumer<?>> list = listeners.get(eventType);
        if (list == null) {
            return;
        }
        list.remove(handler);
        if (list.isEmpty()) {
            listeners.remove(eventType);
        }
    }

    /** 清空本实例全部订阅（幂等）。实例不再复用时无需调用，随 GC 回收即释放。 */
    public void unsubscribeAll() {
        listeners.clear();
    }

    /** 订阅令牌，绑定创建它的总线实例。 */
    public final class Subscription {

        private final Class<?> eventType;
        private final Consumer<?> handler;
        private boolean unsubscribed = false;

        private Subscription(final Class<?> eventType, final Consumer<?> handler) {
            this.eventType = eventType;
            this.handler = handler;
        }

        /** 取消订阅；已取消再调用为空操作。 */
        public void unsubscribe() {
            if (!unsubscribed) {
                ZeoliteEventBus.this.unsubscribe(eventType, handler);
                unsubscribed = true;
            }
        }

        /** 是否已取消。 */
        public boolean isUnsubscribed() {
            return unsubscribed;
        }
    }
}

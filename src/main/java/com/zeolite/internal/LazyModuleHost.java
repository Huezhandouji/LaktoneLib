package com.zeolite.internal;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.ApiStatus;

/**
 * 模块懒初始化模板：首次 {@link #get()} 时执行初始化并缓存，之后直接返回。
 * <p>各模块管理器的标准写法：
 * <pre>{@code
 * private static final LazyModuleHost<XxxManager> HOST =
 *     LazyModuleHost.of("Xxx", XxxManager::create);
 *
 * public static XxxManager get() { return HOST.get(); }
 * }</pre>
 * <p>静态字段初始化只调用 {@link #of}（纯构造、无副作用），真正的初始化推迟到首次 {@link #get()}。
 * <p>内部骨架件，不对外承诺兼容。
 */
@ApiStatus.Internal
public final class LazyModuleHost<T> {

    private final String moduleName;
    private final Supplier<T> initializer;

    // 缓存实例及其所属的 install 代次（ModuleBootstrap 的代次从 1 起）；0 = 未初始化。仅主线程访问
    private int initializedGeneration;
    private T instance;

    // 初始化执行期间为 true，此时再次调用 get() 即为重入
    private boolean initializing;

    private LazyModuleHost(final String moduleName, final Supplier<T> initializer) {
        this.moduleName = moduleName;
        this.initializer = initializer;
    }

    /**
     * 创建懒初始化宿主。只构造，不执行 initializer。
     *
     * @param moduleName 模块名，用于日志前缀 {@code [LaktoneLib:<module>]} 与异常信息
     * @param initializer 首次 {@link #get()} 时执行的初始化逻辑
     */
    public static <T> LazyModuleHost<T> of(final String moduleName, final Supplier<T> initializer) {
        if (moduleName == null || moduleName.isBlank()) {
            throw new IllegalArgumentException("moduleName must not be null or blank (LazyModuleHost.of)");
        }
        if (initializer == null) {
            throw new IllegalArgumentException(
                "initializer must not be null (LazyModuleHost.of, module '" + moduleName + "')");
        }
        return new LazyModuleHost<>(moduleName, initializer);
    }

    /**
     * 取模块实例，未初始化时先初始化。只能在主线程调用，且 LaktoneLib 须已启用。
     * <p>initializer 抛异常或返回 null 时不缓存，下次调用重试。
     * <p>clear 后再 install（非 reload 的 disable→enable）会重新初始化：旧实例的监听器已随插件注销，不能复用。
     */
    public T get() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Module '" + moduleName
                + "' can only be accessed on the server main thread (current thread: "
                + Thread.currentThread().getName() + ")");
        }
        ModuleBootstrap.plugin(); // 就绪检查：未启用时抛 IllegalStateException
        final int generation = ModuleBootstrap.generation();
        if (this.initializedGeneration == generation) {
            return this.instance;
        }
        if (this.initializing) {
            throw new IllegalStateException("Module '" + moduleName
                + "' initializer re-entered get() during its own initialization (circular initialization)");
        }
        this.initializing = true;
        try {
            final T created = this.initializer.get();
            if (created == null) {
                throw new IllegalStateException("Module '" + moduleName + "' initializer returned null");
            }
            this.instance = created;
            this.initializedGeneration = generation;
            // 经服务器 Logger 输出：插件 Logger 会再叠加一层 [LaktoneLib] 前缀
            Bukkit.getLogger().info("[LaktoneLib:" + moduleName + "] module initialized");
            return created;
        } finally {
            this.initializing = false;
        }
    }
}

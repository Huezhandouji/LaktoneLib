package com.zeolite.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.ApiStatus;

/**
 * 库级骨架件：持有 ZeoliteLib 插件实例与就绪状态。
 * <p>只管实例与状态，不管模块；模块的懒初始化由 {@link LazyModuleHost} 承担。
 * <p>{@code ZeoliteLibPlugin.onEnable} 调用 {@link #install}，{@code onDisable} 调用 {@link #clear()}。
 * 清除后各模块的 {@code get()} 立即失效，模块经 {@link #onClose} 登记的钩子在此时执行。
 * <p>内部骨架件，不对外承诺兼容。
 */
@ApiStatus.Internal
public final class ModuleBootstrap {

    // 已登记的插件实例；null = 未就绪。volatile 只为跨线程读提供可见性，不构成线程安全承诺
    private static volatile JavaPlugin plugin;

    // install 代次号，每次成功 install 递增。供 LazyModuleHost 识别 clear 后再 install（非 reload 的 disable→enable）：
    // 此时旧模块实例的监听器已随插件注销，必须重新初始化而不能复用
    private static volatile int generation;

    // 模块登记的关闭钩子，clear() 时逆序执行。仅主线程访问
    private static final List<Runnable> closeHooks = new ArrayList<>();

    private ModuleBootstrap() {
    }

    /**
     * 登记 ZeoliteLib 插件实例，仅 {@code onEnable} 调用。除登记外不做任何事（不注册监听器、不触碰任何模块），
     * 每次登记使代次号递增，已缓存的模块实例在下次 {@code get()} 时重新初始化。
     */
    public static void install(final JavaPlugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("plugin must not be null (ModuleBootstrap.install)");
        }
        if (ModuleBootstrap.plugin != null) {
            throw new IllegalStateException(
                "ZeoliteLib module bootstrap is already installed (double install without clear)");
        }
        ModuleBootstrap.plugin = plugin;
        generation++;
    }

    /**
     * 清除登记，仅 {@code onDisable} 调用。幂等。
     * <p>先让各模块 {@code get()} 立即失效，再逆序执行关闭钩子，关闭期间不会有模块被懒初始化出来。
     * 模块监听器随插件自动注销，骨架不做额外清理。
     */
    public static void clear() {
        plugin = null;
        for (int i = closeHooks.size() - 1; i >= 0; i--) {
            try {
                closeHooks.get(i).run();
            } catch (final Throwable t) {
                // 一个钩子出错不得阻断其余钩子与清除
                Bukkit.getLogger().log(Level.SEVERE, "[ZeoliteLib] module close hook failed", t);
            }
        }
        closeHooks.clear();
    }

    /**
     * 登记关闭钩子，{@link #clear()} 时逆序执行，单个钩子抛异常不阻断其余钩子。
     * <p>供拥有异步工作、在途 future 等资源的模块在自己的初始化里调用；只有监听器的模块不需要。
     * 只能在主线程调用。
     *
     * @param hook 关闭时执行的动作
     */
    public static void onClose(final Runnable hook) {
        if (hook == null) {
            throw new IllegalArgumentException("hook must not be null (ModuleBootstrap.onClose)");
        }
        closeHooks.add(hook);
    }

    /**
     * 当前插件实例，供模块懒初始化时注册监听器等取用。
     *
     * @return 已登记的插件实例，未启用时抛 {@link IllegalStateException}
     */
    public static JavaPlugin plugin() {
        final JavaPlugin current = plugin;
        if (current == null) {
            throw new IllegalStateException("ZeoliteLib is not enabled");
        }
        return current;
    }

    /** 是否处于就绪状态（install 之后、clear 之前）。 */
    public static boolean isReady() {
        return plugin != null;
    }

    /** 当前 install 代次号，仅供 {@link LazyModuleHost} 比对缓存是否属于本次 enable。 */
    static int generation() {
        return generation;
    }
}

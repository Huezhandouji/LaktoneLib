/**
 * 小游戏模块系统，在小游戏上持久存在，不同于阶段流转后即结束。
 * <p>在制作你的游戏模块时，应该继承 {@link GameModule} 然后覆写钩子，这是 {@link IGameModule} 的标准基类实现，
 * 而不是直接继承 {@link IGameModule} 。
 * <p>如果需要，你也可以自己实现模块管理器和模块基类！请继承 {@link IGameModule} 和 {@link IGameModuleManager} 。
 */
package com.laktone.minigame.module;
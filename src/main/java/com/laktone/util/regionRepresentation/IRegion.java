package com.laktone.util.regionRepresentation;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

/**
 * 所有区域表示的顶层父接口。只含有世界与无世界区域共有的方法。
 */
public interface IRegion {

    /**
     * 判断位置是否在区域内。无世界区域只看坐标，不区分世界。
     *
     * @param location 位置
     * @return 在区域内返回 true
     */
    boolean contains(@NotNull Location location);

    /**
     * 体积。
     *
     * @return 体积，区域退化为 平面 / 线段 / 点 时为 0
     */
    double volume();
}

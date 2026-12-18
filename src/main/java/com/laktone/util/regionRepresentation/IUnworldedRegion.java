package com.laktone.util.regionRepresentation;

import lombok.val;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 无所属世界的区域。只表示几何形状，不区分世界。
 */
public interface IUnworldedRegion extends IRegion {

    /**
     * 判断坐标是否在区域内。各形状只需实现这一个判定。
     *
     * @param x x 坐标
     * @param y y 坐标
     * @param z z 坐标
     * @return 在区域内返回 true
     */
    boolean contains(double x, double y, double z);

    /**
     * 判断向量是否在区域内。
     *
     * @param vector 向量
     * @return 在区域内返回 true
     */
    default boolean contains(@NotNull Vector vector) {
        Objects.requireNonNull(vector, "vector");
        return contains(vector.getX(), vector.getY(), vector.getZ());
    }

    /**
     * 判断位置是否在区域内。只看坐标，不区分世界。
     *
     * @param location 位置
     * @return 在区域内返回 true
     */
    @Override
    default boolean contains(@NotNull Location location) {
        // 不访问 world。位置所属世界已卸载时 getWorld 会抛异常
        Objects.requireNonNull(location, "location");
        return contains(location.getX(), location.getY(), location.getZ());
    }

    /**
     * 中心点。
     *
     * @return 新建的 {@link Vector}
     */
    @NotNull
    Vector center();

    /**
     * 在区域内均匀采样一个随机点。
     *
     * @return 位于本区域内的新建 {@link Vector}
     */
    @NotNull
    Vector randomPoint();

    /**
     * 绑定到世界，得到对应的有世界区域。
     *
     * @param world 所属世界
     * @return 新建的有世界区域
     */
    @NotNull
    IWorldedRegion toWorldedRegion(@NotNull World world);

    /**
     * 从配置部分解析无世界区域。world 字段被忽略。
     *
     * @param section 区域配置部分
     * @return 解析出的区域，无法解析时返回 null
     */
    @Nullable
    static IUnworldedRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section);
        val type = section.getString("type");
        if (type == null) return null;
        switch (type) {
            case "cube" -> {
                return UnworldedCubeRegion.parseFromConfigurationSection(section);
            }
            case "sphere" -> {
                return UnworldedSphereRegion.parseFromConfigurationSection(section);
            }
        }
        return null;
    }
}

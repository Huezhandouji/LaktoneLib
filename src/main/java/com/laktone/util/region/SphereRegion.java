package com.laktone.util.region;

import com.laktone.util.config.LakConfigUtil;

import lombok.val;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 表示一个在一个世界中的球体区域。由世界与一个不区分世界的 {@link UnworldedSphereRegion} 确定。
 * <p>几何判定、采样与体积全部交给 {@link UnworldedSphereRegion}，本类只负责世界。
 */
public final class SphereRegion implements IWorldedRegion {

    private final World world;
    private final UnworldedSphereRegion shape;

    private SphereRegion(@NotNull World world, @NotNull UnworldedSphereRegion shape) {
        this.world = world;
        this.shape = shape;
    }

    /**
     * 由世界、球心与半径创建。
     *
     * @param world  所属世界
     * @param center 球心位置
     * @param radius 半径，允许 0，禁止负数
     * @return 球体区域
     * @throws NullPointerException     world 或 center 为 null
     * @throws IllegalArgumentException radius 为负 / NaN / Infinity，或球心任一分量为 NaN / Infinity
     */
    public static @NotNull SphereRegion of(@NotNull World world, @NotNull Vector center, double radius) {
        Objects.requireNonNull(world, "world");
        return of(world, UnworldedSphereRegion.of(center, radius));
    }

    /**
     * 把一个不区分世界的球体区域绑定到世界。
     *
     * @param world 所属世界
     * @param shape 球体区域
     * @return 球体区域
     * @throws NullPointerException world 或 shape 为 null
     */
    public static @NotNull SphereRegion of(@NotNull World world, @NotNull UnworldedSphereRegion shape) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(shape, "shape");
        return new SphereRegion(world, shape);
    }

    /**
     * 从配置部分解析。配置格式见包文档。
     *
     * @param section 区域配置部分
     * @return 解析出的球体区域，无法解析时返回 null
     */
    public static @Nullable SphereRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        val world = LakConfigUtil.readWorld(section);
        if (world == null) return null;
        val shape = UnworldedSphereRegion.parseFromConfigurationSection(section);
        if (shape == null) return null;
        return of(world, shape);
    }

    /**
     * 所属世界。
     *
     * @return 世界
     */
    @Override
    public @NotNull World getWorld() {
        return world;
    }

    /**
     * 中心点位置。
     *
     * @return 新建副本
     */
    @Override
    public @NotNull Location center() {
        return shape.center().toLocation(world);
    }

    /**
     * 半径。
     *
     * @return 半径值
     */
    public double getRadius() {
        return shape.getRadius();
    }

    /**
     * 判断位置是否在球体内。要求与本区域同世界，含边界。
     *
     * @param location 位置
     * @return 在球体内返回 true
     */
    @Override
    public boolean contains(@NotNull Location location) {
        Objects.requireNonNull(location, "location");
        return sameWorld(location) && shape.contains(location);
    }

    /**
     * 位置所属世界已卸载时 getWorld 会抛异常，这样的位置视为不在本区域内。
     */
    private boolean sameWorld(@NotNull Location location) {
        try {
            return world.equals(location.getWorld());
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    /**
     * 在球体内均匀采样一个随机点。
     *
     * @return 位于本球体区域内的新建 {@link Location}
     */
    @Override
    public @NotNull Location randomPoint() {
        return shape.randomPoint().toLocation(world);
    }

    /**
     * 体积。
     *
     * @return 体积，半径为 0 时为 0
     */
    @Override
    public double volume() {
        return shape.volume();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SphereRegion other)) {
            return false;
        }
        return world.equals(other.world) && shape.equals(other.shape);
    }

    @Override
    public int hashCode() {
        int result = world.hashCode();
        result = 31 * result + shape.hashCode();
        return result;
    }

    @Override
    public String toString() {
        val center = shape.center();
        return "SphereRegion[world=" + world.getName()
                + ", center=(" + center.getX() + ", " + center.getY() + ", " + center.getZ()
                + "), radius=" + shape.getRadius() + "]";
    }
}

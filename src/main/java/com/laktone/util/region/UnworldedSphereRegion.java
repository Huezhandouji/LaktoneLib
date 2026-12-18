package com.laktone.util.region;

import com.laktone.util.config.LakConfigUtil;

import lombok.val;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 表示一个球体区域。包含 {@link Vector} 中心点和半径，不区分世界。
 * <p>半径 >= 0。当半径等于0时，退化为一个点。
 */
public final class UnworldedSphereRegion implements IUnworldedRegion {

    private final Vector center;
    private final double radius;

    private UnworldedSphereRegion(Vector center, double radius) {
        if (Double.isNaN(radius) || Double.isInfinite(radius) || radius < 0) {
            throw new IllegalArgumentException("UnworldedSphereRegion radius must be finite and non-negative: " + radius);
        }
        // Vector 是可变对象，存副本而不是直接持有调用方传入的实例
        this.center = center.clone();
        this.radius = radius;
    }

    /**
     * 由球心与半径创建。
     *
     * @param center 球心位置
     * @param radius 半径，允许 0，禁止负数
     * @return 球体区域
     * @throws NullPointerException     center 为 null
     * @throws IllegalArgumentException radius 为负 / NaN / Infinity，或球心任一分量为 NaN / Infinity
     */
    public static @NotNull UnworldedSphereRegion of(@NotNull Vector center, double radius) {
        Objects.requireNonNull(center, "center");
        double x = center.getX();
        double y = center.getY();
        double z = center.getZ();
        if (Double.isNaN(x) || Double.isInfinite(x)
                || Double.isNaN(y) || Double.isInfinite(y)
                || Double.isNaN(z) || Double.isInfinite(z)) {
            throw new IllegalArgumentException("UnworldedSphereRegion center components must be finite!");
        }
        return new UnworldedSphereRegion(center, radius);
    }

    /**
     * 从配置部分解析。配置格式见包文档。
     *
     * @param section 区域配置部分
     * @return 解析出的球体区域，无法解析时返回 null
     */
    public static @Nullable UnworldedSphereRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section, "section");
        if (!"sphere".equals(section.getString("type"))) return null;
        val center = LakConfigUtil.readVector(section, "center");
        if (center == null) return null;
        val radius = LakConfigUtil.readNumber(section, "radius");
        if (radius == null) return null;
        try {
            return of(center, radius);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * 中心点。
     *
     * @return 新建副本
     */
    @Override
    public @NotNull Vector center() {
        return center.clone();
    }

    /**
     * 半径。
     *
     * @return 半径值
     */
    public double getRadius() {
        return radius;
    }

    /**
     * 判断坐标是否在球体内。含边界。
     *
     * @param x x 坐标
     * @param y y 坐标
     * @param z z 坐标
     * @return 在球体内返回 true
     */
    @Override
    public boolean contains(double x, double y, double z) {
        double dx = x - center.getX();
        double dy = y - center.getY();
        double dz = z - center.getZ();
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /**
     * 在球体内均匀采样一个随机点。
     *
     * @return 位于本球体区域内的新建 {@link Vector}
     */
    @Override
    public @NotNull Vector randomPoint() {
        // 球体内均匀采样，球面均匀方向（球坐标）× 半径按体积分布（r ∝ cbrt(u)）
        // radius == 0 时 cbrt(0) == 0，恒返回球心，无需特判
        double theta = 2 * Math.PI * Math.random();
        double phi = Math.acos(2 * Math.random() - 1);
        double r = radius * Math.cbrt(Math.random());
        double sinPhi = Math.sin(phi);
        return new Vector(
                center.getX() + r * sinPhi * Math.cos(theta),
                center.getY() + r * sinPhi * Math.sin(theta),
                center.getZ() + r * Math.cos(phi));
    }

    /**
     * 绑定到世界。
     *
     * @param world 所属世界
     * @return 球体区域
     * @throws NullPointerException world 为 null
     */
    @Override
    public @NotNull SphereRegion toWorldedRegion(@NotNull World world) {
        return SphereRegion.of(world, this);
    }

    /**
     * 体积。
     *
     * @return 体积，半径为 0 时为 0
     */
    @Override
    public double volume() {
        return 4d / 3d * Math.PI * radius * radius * radius;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UnworldedSphereRegion other)) {
            return false;
        }
        return center.equals(other.center) && radius == other.radius;
    }

    @Override
    public int hashCode() {
        int result = center.hashCode();
        result = 31 * result + Double.hashCode(radius);
        return result;
    }

    @Override
    public String toString() {
        return "UnworldedSphereRegion[center=(" + center.getX() + ", " + center.getY() + ", " + center.getZ()
                + "), radius=" + radius + "]";
    }
}

package com.laktone.util.regionRepresentation;

import lombok.val;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 表示一个球体区域。包含 {@link Location} 中心点和半径。
 * <p>半径 >= 0。当半径等于0时，退化为一个点。
 */
public final class SphereRegion implements IRegion {
    @Nullable
    private final World world;
    private final double centerX;
    private final double centerY;
    private final double centerZ;
    private final double radius;

    private SphereRegion(@Nullable World world, double centerX, double centerY, double centerZ, double radius) {
        if (Double.isNaN(radius) || Double.isInfinite(radius) || radius < 0) {
            throw new IllegalArgumentException("SphereRegion radius must be finite and non-negative: " + radius);
        }
        this.world = world;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.radius = radius;
    }

    /**
     * 由球心与半径创建。
     *
     * @param center 球心位置。包含世界信息，忽略 yaw / pitch
     * @param radius 半径，允许 0，禁止负数
     * @return 球体区域
     * @throws NullPointerException     center 为 null
     * @throws IllegalArgumentException radius 为负 / NaN / Infinity，或球心任一分量为 NaN / Infinity
     */
    public static @NotNull SphereRegion of(@NotNull Location center, double radius) {
        Objects.requireNonNull(center, "center");
        double x = center.getX();
        double y = center.getY();
        double z = center.getZ();
        if (Double.isNaN(x) || Double.isInfinite(x)
                || Double.isNaN(y) || Double.isInfinite(y)
                || Double.isNaN(z) || Double.isInfinite(z)) {
            throw new IllegalArgumentException("SphereRegion center components must be finite!");
        }
        return new SphereRegion(center.getWorld(), x, y, z, radius);
    }

    /**
     * 从配置部分解析。
     * <p>section 需要符合以下格式:
     * <pre>
     * xxx_sphere_region:
     *   type: "sphere"
     *   world: "world"
     *   center:
     *     x: double
     *     y: double
     *     z: double
     *   # 允许 0（退化为点），不允许为 负 / NaN / Infinity
     *   radius: double
     * </pre>
     * @param section 区域配置部分
     * @return 解析出的球体区域。无法解析时（缺少参数或参数不合法）返回 null
     */
    public static SphereRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section);
        try {
            val worldStr = section.getString("world");
            if (worldStr == null) return null;
            val world = Bukkit.getWorld(worldStr);
            if (world == null) return null;

            val type = section.getString("type");
            if (type == null || !type.equals("sphere")) return null;

            val centre = section.getVector("center");
            if (centre == null) return null;
            val radius = section.getDouble("radius");

            return SphereRegion.of(centre.toLocation(world), radius);
        }
        catch (RuntimeException ignored) {
            return null;
        }

    }

    /**
     * 球心位置。
     *
     * @return 新建副本
     */
    @Override
    public @NotNull Location getCenter() {
        return new Location(world, centerX, centerY, centerZ);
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
     * 判断位置是否在球体内。要求与球心同世界，含边界。
     *
     * @param location 位置
     * @return 在球体内返回 true
     */
    @Override
    public boolean contains(@NotNull Location location) {
        Objects.requireNonNull(location, "location");
        double dx = location.getX() - centerX;
        double dy = location.getY() - centerY;
        double dz = location.getZ() - centerZ;
        return Objects.equals(world, location.getWorld())
                && dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /**
     * 在球体内均匀采样一个随机点。
     *
     * @return 位于本球体区域内的新 {@link Location}
     */
    @Override
    public @NotNull Location randomPoint() {
        // 球体内均匀采样：球面均匀方向（球坐标）× 半径按体积分布（r ∝ cbrt(u))
        // radius == 0 时 cbrt(0) == 0，恒返回球心，无需特判
        double theta = 2 * Math.PI * Math.random();
        double phi = Math.acos(2 * Math.random() - 1);
        double r = radius * Math.cbrt(Math.random());
        double sinPhi = Math.sin(phi);
        return new Location(
                world,
                centerX + r * sinPhi * Math.cos(theta),
                centerY + r * sinPhi * Math.sin(theta),
                centerZ + r * Math.cos(phi));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SphereRegion other)) {
            return false;
        }
        return Objects.equals(world, other.world)
                && centerX == other.centerX && centerY == other.centerY
                && centerZ == other.centerZ && radius == other.radius;
    }

    @Override
    public int hashCode() {
        int result = Objects.hashCode(world);
        result = 31 * result + Double.hashCode(centerX);
        result = 31 * result + Double.hashCode(centerY);
        result = 31 * result + Double.hashCode(centerZ);
        result = 31 * result + Double.hashCode(radius);
        return result;
    }

    @Override
    public String toString() {
        String worldName = world != null ? world.getName() : "null";
        return "SphereRegion[world=" + worldName
                + ", center=(" + centerX + ", " + centerY + ", " + centerZ + "), radius=" + radius + "]";
    }
}

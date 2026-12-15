package com.laktone.util.regionRepresentation;

import lombok.val;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * 表示一个在一个世界中的区域。
 */
public interface IRegion {

    boolean contains(@NotNull Location location);

    @NotNull
    Location getCenter();

    @NotNull
    Location randomPoint();

    /**
     * 从配置部分解析一个区域。
     * @param section 区域配置部分
     * @return 解析出的区域，无法解析时返回 null
     */
    static IRegion parseFromConfigurationSection(@NotNull ConfigurationSection section) {
        Objects.requireNonNull(section);
        val type = section.getString("type");
        if (type == null) return null;
        switch (type) {
            case "cube" -> {
                return CubeRegion.parseFromConfigurationSection(section);
            }
            case "sphere" -> {
                return SphereRegion.parseFromConfigurationSection(section);
            }
        }
        return null;
    }
}

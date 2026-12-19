package com.laktone.util.config;

import com.laktone.util.region.IRegion;
import com.laktone.util.region.IUnworldedRegion;
import com.laktone.util.region.IWorldedRegion;
import lombok.val;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 带路径的配置读取器。包着一个 {@link ConfigurationSection}，并记着这个配置部分在配置里的路径。
 * <p>每个读取方法要么返回合法的值，要么抛出 message 形如 {@code <路径>: <原因>} 的
 * {@link InvalidConfigurationException}。路径由读取器按自己的位置生成，随嵌套累积，列表元素带下标：
 * <pre>{@code
 * lobby.countdown: expected a positive integer, got 0
 * specific_config.stages[2].region: invalid region of type "cub"
 * arena.lobby: invalid region: world "wrold" is not loaded
 * }</pre>
 * <p>标量读取方法各有两个重载：只传键的是必填项，缺失即报错；多传一个默认值的是可选项，键缺失或留空时返回默认值，
 * 写了但类型不对或越界照样报错。向量、区域与子配置部分的可选形式是 {@link #vectorOrNull(String)}、
 * {@link #regionOrNull(String)} 等带 OrNull 的方法与 {@link #sectionOrNull(String)}，缺失时返回 null。
 * <p>区域有三种读法：{@link #region(String)} 有世界区域与无世界区域都读，按配置里写没写 world 键来分；
 * {@link #unworldedRegion(String)} 与 {@link #worldedRegion(String)} 只读其中一种。
 * <p>{@link LakConfigUtil} 读不到时返回 null，本类在读取失败时直接抛出带路径的异常。向量与区域仍交给
 * {@link LakConfigUtil} 与 {@link IUnworldedRegion}、{@link IWorldedRegion} 解析，本类只负责报错。
 * <p>无状态且不可变，不加载、不保存任何文件：一次解析里创建，用完即弃。
 * <pre>{@code
 * val reader = ConfigReader.of(config, "");
 * val countdown = reader.section("lobby").positiveLong("countdown");
 * val waypoints = reader.section("path").list("points", ConfigReader::vector);
 * }</pre>
 */
public final class ConfigReader {

    // 向量的三个分量名，读不出来时用于逐分量报错
    private static final String[] VECTOR_COMPONENTS = {"x", "y", "z"};

    private final ConfigurationSection section;

    // 本配置部分在配置里的路径；根配置部分为空串
    private final String path;

    private ConfigReader(@NotNull ConfigurationSection section, @NotNull String path) {
        this.section = section;
        this.path = path;
    }

    // ===== 创建 =====

    /**
     * 创建读取器。
     *
     * @param section 要读取的配置部分
     * @param path    该配置部分在配置里的路径，只用于拼报错信息；根配置部分传空串
     * @return 读取器
     */
    @NotNull
    public static ConfigReader of(@NotNull ConfigurationSection section, @NotNull String path) {
        Objects.requireNonNull(section, "section");
        Objects.requireNonNull(path, "path");
        return new ConfigReader(section, path);
    }

    /**
     * 本读取器对应的路径，根配置部分为空串。
     *
     * @return 路径
     */
    @NotNull
    public String path() {
        return path;
    }

    // ===== 键与子配置部分 =====

    /**
     * 判断键下是否有值。键不存在或留空都算没有。
     *
     * @param key 键
     * @return 有值返回 true
     */
    public boolean has(@NotNull String key) {
        return section.get(key) != null;
    }

    /**
     * 取键下必填的子配置部分。
     *
     * @param key 键
     * @return 以该子配置部分为节点的读取器，路径为 {@code <本路径>.<键>}
     * @throws InvalidConfigurationException 键缺失，或键下不是映射
     */
    @NotNull
    public ConfigReader section(@NotNull String key) throws InvalidConfigurationException {
        return new ConfigReader(requireSection(key, "expected a section"), join(path, key));
    }

    /**
     * 取键下可选的子配置部分。
     *
     * @param key 键
     * @return 以该子配置部分为节点的读取器；键缺失或留空时返回 null
     * @throws InvalidConfigurationException 键下有值但不是映射
     */
    @Nullable
    public ConfigReader sectionOrNull(@NotNull String key) throws InvalidConfigurationException {
        return has(key) ? section(key) : null;
    }

    // ===== 列表 =====

    /**
     * 取键下必填的列表并逐个元素解析。元素须是映射，解析器收到的是以该元素为节点的读取器，
     * 路径为 {@code <本路径>.<键>[<下标>]}。
     *
     * @param key     键
     * @param element 元素解析器
     * @param <T>     元素类型
     * @return 不可变的列表，顺序同配置
     * @throws InvalidConfigurationException 键缺失、键下不是列表、某个元素不是映射，或元素解析器抛出的异常
     */
    public <T> @NotNull List<T> list(@NotNull String key, @NotNull ElementParser<T> element)
            throws InvalidConfigurationException {
        Objects.requireNonNull(element, "element");
        return readList(key, (item, fullPath) -> element.parse(mappingReader(item, fullPath)));
    }

    /**
     * 取键下可选的列表并逐个元素解析，元素规则同 {@link #list(String, ElementParser)}。
     *
     * @param key     键
     * @param element 元素解析器
     * @param def     键缺失或留空时返回的默认列表
     * @param <T>     元素类型
     * @return 不可变的列表
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public <T> @NotNull List<T> list(@NotNull String key, @NotNull ElementParser<T> element, @NotNull List<T> def)
            throws InvalidConfigurationException {
        return has(key) ? list(key, element) : List.copyOf(def);
    }

    /**
     * 取键下必填的字符串列表，元素路径为 {@code <本路径>.<键>[<下标>]}。
     *
     * @param key 键
     * @return 不可变的字符串列表，顺序同配置
     * @throws InvalidConfigurationException 键缺失、键下不是列表，或某个元素不是字符串
     */
    public @NotNull List<String> stringList(@NotNull String key) throws InvalidConfigurationException {
        return readList(key, ConfigReader::parseString);
    }

    /**
     * 取键下可选的字符串列表。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认列表
     * @return 不可变的字符串列表
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public @NotNull List<String> stringList(@NotNull String key, @NotNull List<String> def)
            throws InvalidConfigurationException {
        return has(key) ? stringList(key) : List.copyOf(def);
    }

    // ===== 标量 =====

    /**
     * 读键下必填的字符串。
     *
     * @param key 键
     * @return 字符串
     * @throws InvalidConfigurationException 键缺失，或键下不是字符串
     */
    public @NotNull String string(@NotNull String key) throws InvalidConfigurationException {
        return read(key, ConfigReader::parseString);
    }

    /**
     * 读键下可选的字符串。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 字符串
     * @throws InvalidConfigurationException 键下有值但不是字符串
     */
    public @NotNull String string(@NotNull String key, @NotNull String def) throws InvalidConfigurationException {
        return read(key, ConfigReader::parseString, def);
    }

    /**
     * 读键下必填的布尔值。只认 true / false，写成 "yes" 之类的字符串算不合法。
     *
     * @param key 键
     * @return 布尔值
     * @throws InvalidConfigurationException 键缺失，或键下不是布尔值
     */
    public boolean bool(@NotNull String key) throws InvalidConfigurationException {
        return read(key, ConfigReader::parseBoolean);
    }

    /**
     * 读键下可选的布尔值。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 布尔值
     * @throws InvalidConfigurationException 键下有值但不是布尔值
     */
    public boolean bool(@NotNull String key, boolean def) throws InvalidConfigurationException {
        return read(key, ConfigReader::parseBoolean, def);
    }

    /**
     * 读键下必填的整数，可为负。小数须为整数值（3.0 可以，3.5 不行）。
     *
     * @param key 键
     * @return 整数
     * @throws InvalidConfigurationException 键缺失、键下不是整数，或超出 int 范围
     */
    public int intOf(@NotNull String key) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseInt(value, fullPath, Integer.MIN_VALUE, "expected an integer"));
    }

    /**
     * 读键下可选的整数，规则同 {@link #intOf(String)}。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 整数
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public int intOf(@NotNull String key, int def) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseInt(value, fullPath, Integer.MIN_VALUE, "expected an integer"), def);
    }

    /**
     * 读键下必填的正整数（大于 0）。
     *
     * @param key 键
     * @return 正整数
     * @throws InvalidConfigurationException 键缺失、键下不是整数，或不是正数
     */
    public int positiveInt(@NotNull String key) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseInt(value, fullPath, 1, "expected a positive integer"));
    }

    /**
     * 读键下可选的正整数，规则同 {@link #positiveInt(String)}。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 正整数
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public int positiveInt(@NotNull String key, int def) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseInt(value, fullPath, 1, "expected a positive integer"), def);
    }

    /**
     * 读键下必填的非负整数（不小于 0）。
     *
     * @param key 键
     * @return 非负整数
     * @throws InvalidConfigurationException 键缺失、键下不是整数，或为负数
     */
    public int nonNegativeInt(@NotNull String key) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseInt(value, fullPath, 0, "expected a non-negative integer"));
    }

    /**
     * 读键下可选的非负整数，规则同 {@link #nonNegativeInt(String)}。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 非负整数
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public int nonNegativeInt(@NotNull String key, int def) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseInt(value, fullPath, 0, "expected a non-negative integer"), def);
    }

    /**
     * 读键下必填的正长整数（大于 0），适合以 tick 计的时长。
     *
     * @param key 键
     * @return 正长整数
     * @throws InvalidConfigurationException 键缺失、键下不是整数，或不是正数
     */
    public long positiveLong(@NotNull String key) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseLong(value, fullPath, 1, "expected a positive integer"));
    }

    /**
     * 读键下可选的正长整数，规则同 {@link #positiveLong(String)}。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 正长整数
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public long positiveLong(@NotNull String key, long def) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseLong(value, fullPath, 1, "expected a positive integer"), def);
    }

    /**
     * 读键下必填的非负长整数（不小于 0）。
     *
     * @param key 键
     * @return 非负长整数
     * @throws InvalidConfigurationException 键缺失、键下不是整数，或为负数
     */
    public long nonNegativeLong(@NotNull String key) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseLong(value, fullPath, 0, "expected a non-negative integer"));
    }

    /**
     * 读键下可选的非负长整数，规则同 {@link #nonNegativeLong(String)}。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 非负长整数
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public long nonNegativeLong(@NotNull String key, long def) throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseLong(value, fullPath, 0, "expected a non-negative integer"), def);
    }

    /**
     * 读键下必填的小数，整数与小数均可，须为有限值。
     *
     * @param key 键
     * @return 小数
     * @throws InvalidConfigurationException 键缺失、键下不是数值，或为 NaN / Infinity
     */
    public double doubleOf(@NotNull String key) throws InvalidConfigurationException {
        return read(key, ConfigReader::parseDouble);
    }

    /**
     * 读键下可选的小数，规则同 {@link #doubleOf(String)}。
     *
     * @param key 键
     * @param def 键缺失或留空时返回的默认值
     * @return 小数
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public double doubleOf(@NotNull String key, double def) throws InvalidConfigurationException {
        return read(key, ConfigReader::parseDouble, def);
    }

    /**
     * 读键下必填的枚举常量。常量名忽略大小写，{@code red} 与 {@code RED} 都对应 {@code Team.RED}。
     *
     * @param key  键
     * @param type 枚举类型
     * @param <E>  枚举类型
     * @return 枚举常量
     * @throws InvalidConfigurationException 键缺失，或键下不是该枚举的常量名
     */
    public <E extends Enum<E>> @NotNull E enumOf(@NotNull String key, @NotNull Class<E> type)
            throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseEnum(value, type, fullPath));
    }

    /**
     * 读键下可选的枚举常量，规则同 {@link #enumOf(String, Class)}。
     *
     * @param key  键
     * @param type 枚举类型
     * @param def  键缺失或留空时返回的默认值
     * @param <E>  枚举类型
     * @return 枚举常量
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    public <E extends Enum<E>> @NotNull E enumOf(@NotNull String key, @NotNull Class<E> type, @NotNull E def)
            throws InvalidConfigurationException {
        return read(key, (value, fullPath) -> parseEnum(value, type, fullPath), def);
    }

    // ===== 向量与区域 =====

    /**
     * 读键下必填的向量。向量须写成含 x y z 三个数值的映射。
     *
     * @param key 键
     * @return 向量
     * @throws InvalidConfigurationException 键缺失、键下不是映射，或某个分量不是数值
     */
    public @NotNull Vector vector(@NotNull String key) throws InvalidConfigurationException {
        return parseVector(requireSection(key, "expected a vector"), join(path, key));
    }

    /**
     * 读键下可选的向量，格式同 {@link #vector(String)}。
     *
     * @param key 键
     * @return 向量；键缺失或留空时返回 null
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    @Nullable
    public Vector vectorOrNull(@NotNull String key) throws InvalidConfigurationException {
        return has(key) ? vector(key) : null;
    }

    /**
     * 把本节点自身读成向量。用于列表元素这类"节点即值"的场合，格式同 {@link #vector(String)}。
     *
     * @return 向量
     * @throws InvalidConfigurationException 本节点不是合法的向量
     */
    public @NotNull Vector vector() throws InvalidConfigurationException {
        return parseVector(section, displayPath());
    }

    /**
     * 读键下必填的区域，有世界区域与无世界区域均可。写了 world 键的按有世界区域读，规则同 {@link #worldedRegion(String)}；
     * 没写的按无世界区域读，规则同 {@link #unworldedRegion(String)}。
     *
     * @param key 键
     * @return 区域
     * @throws InvalidConfigurationException 键缺失、键下不是映射，或不是合法的区域
     */
    public @NotNull IRegion region(@NotNull String key) throws InvalidConfigurationException {
        return parseRegion(requireSection(key, "expected a region"), join(path, key));
    }

    /**
     * 读键下可选的区域，规则同 {@link #region(String)}。
     *
     * @param key 键
     * @return 区域；键缺失或留空时返回 null
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    @Nullable
    public IRegion regionOrNull(@NotNull String key) throws InvalidConfigurationException {
        return has(key) ? region(key) : null;
    }

    /**
     * 把本节点自身读成区域。用于列表元素这类"节点即值"的场合，规则同 {@link #region(String)}。
     *
     * @return 区域
     * @throws InvalidConfigurationException 本节点不是合法的区域
     */
    public @NotNull IRegion region() throws InvalidConfigurationException {
        return parseRegion(section, displayPath());
    }

    /**
     * 读键下必填的无世界区域，格式见 {@link IUnworldedRegion#parseFromConfigurationSection(ConfigurationSection)}。
     * 写了 world 键也无妨，照常忽略。
     *
     * @param key 键
     * @return 区域
     * @throws InvalidConfigurationException 键缺失、键下不是映射，或不是合法的无世界区域
     */
    public @NotNull IUnworldedRegion unworldedRegion(@NotNull String key) throws InvalidConfigurationException {
        return parseUnworldedRegion(requireSection(key, "expected an unworlded region"), join(path, key));
    }

    /**
     * 读键下可选的无世界区域，格式同 {@link #unworldedRegion(String)}。
     *
     * @param key 键
     * @return 区域；键缺失或留空时返回 null
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    @Nullable
    public IUnworldedRegion unworldedRegionOrNull(@NotNull String key) throws InvalidConfigurationException {
        return has(key) ? unworldedRegion(key) : null;
    }

    /**
     * 把本节点自身读成无世界区域。用于列表元素这类"节点即值"的场合，格式同 {@link #unworldedRegion(String)}。
     *
     * @return 区域
     * @throws InvalidConfigurationException 本节点不是合法的无世界区域
     */
    public @NotNull IUnworldedRegion unworldedRegion() throws InvalidConfigurationException {
        return parseUnworldedRegion(section, displayPath());
    }

    /**
     * 读键下必填的有世界区域，格式见 {@link IWorldedRegion#parseFromConfigurationSection(ConfigurationSection)}。
     * world 键必填且对应世界须已加载。
     *
     * @param key 键
     * @return 区域
     * @throws InvalidConfigurationException 键缺失、键下不是映射、world 缺失或对应世界未加载，或不是合法的有世界区域
     */
    public @NotNull IWorldedRegion worldedRegion(@NotNull String key) throws InvalidConfigurationException {
        return parseWorldedRegion(requireSection(key, "expected a worlded region"), join(path, key));
    }

    /**
     * 读键下可选的有世界区域，格式同 {@link #worldedRegion(String)}。
     *
     * @param key 键
     * @return 区域；键缺失或留空时返回 null
     * @throws InvalidConfigurationException 键下有值但不合法
     */
    @Nullable
    public IWorldedRegion worldedRegionOrNull(@NotNull String key) throws InvalidConfigurationException {
        return has(key) ? worldedRegion(key) : null;
    }

    /**
     * 把本节点自身读成有世界区域。用于列表元素这类"节点即值"的场合，格式同 {@link #worldedRegion(String)}。
     *
     * @return 区域
     * @throws InvalidConfigurationException 本节点不是合法的有世界区域
     */
    public @NotNull IWorldedRegion worldedRegion() throws InvalidConfigurationException {
        return parseWorldedRegion(section, displayPath());
    }

    // ===== 报错 =====

    /**
     * 生成针对键下某项语义问题的异常，例如"列表不能为空"。由调用方在判断出问题后抛出。
     *
     * @param key    键
     * @param reason 问题描述
     * @return message 为 {@code <本路径>.<键>: <问题描述>} 的异常
     */
    @NotNull
    public InvalidConfigurationException invalid(@NotNull String key, @NotNull String reason) {
        return fail(join(path, key), reason);
    }

    /**
     * 生成针对本节点自身语义问题的异常，由调用方在判断出问题后抛出。
     *
     * @param reason 问题描述
     * @return message 为 {@code <本路径>: <问题描述>} 的异常
     */
    @NotNull
    public InvalidConfigurationException invalid(@NotNull String reason) {
        return fail(displayPath(), reason);
    }

    // ===== 列表元素解析器 =====

    /**
     * 列表元素的解析器。
     *
     * @param <T> 元素类型
     */
    @FunctionalInterface
    public interface ElementParser<T> {

        /**
         * 解析一个列表元素。
         *
         * @param element 以该元素为节点的读取器
         * @return 解析结果，不能为 null
         * @throws InvalidConfigurationException 元素不合法，message 应带路径（可用 {@link ConfigReader#invalid} 生成）
         */
        @NotNull T parse(@NotNull ConfigReader element) throws InvalidConfigurationException;

    }

    // ===== 内部：读取 =====

    // 内部用的解析器：收到原始值与它的完整路径
    @FunctionalInterface
    private interface ItemParser<T> {

        T parse(@Nullable Object item, String fullPath) throws InvalidConfigurationException;

    }

    // 读键下必填的值
    private <T> T read(@NotNull String key, @NotNull ItemParser<T> parser) throws InvalidConfigurationException {
        return parser.parse(section.get(key), join(path, key));
    }

    // 读键下可选的值，键缺失时用默认值
    private <T> T read(@NotNull String key, @NotNull ItemParser<T> parser, @NotNull T def)
            throws InvalidConfigurationException {
        return has(key) ? read(key, parser) : Objects.requireNonNull(def, "def");
    }

    private <T> @NotNull List<T> readList(@NotNull String key, @NotNull ItemParser<T> parser)
            throws InvalidConfigurationException {
        val fullPath = join(path, key);
        val value = section.get(key);
        if (value == null) {
            throw missing(fullPath);
        }
        if (!(value instanceof List<?> items)) {
            throw mismatch(fullPath, value, "expected a list");
        }
        val result = new ArrayList<T>(items.size());
        for (int i = 0; i < items.size(); i++) {
            val parsed = parser.parse(items.get(i), fullPath + "[" + i + "]");
            result.add(Objects.requireNonNull(parsed, "list element parser returned null"));
        }
        return List.copyOf(result);
    }

    // 列表里的映射取出来是 Map 而不是 ConfigurationSection，包一层才能按配置部分读取
    private static @NotNull ConfigReader mappingReader(@Nullable Object item, String fullPath)
            throws InvalidConfigurationException {
        if (!(item instanceof Map<?, ?> map)) {
            throw mismatch(fullPath, item, "expected a section");
        }
        val holder = new MemoryConfiguration();
        return new ConfigReader(holder.createSection("value", map), fullPath);
    }

    // 键下必填的子配置部分
    @NotNull
    private ConfigurationSection requireSection(@NotNull String key, String expectation)
            throws InvalidConfigurationException {
        val value = section.get(key);
        if (value == null) {
            throw missing(join(path, key));
        }
        val sub = section.getConfigurationSection(key);
        if (sub == null) {
            throw mismatch(join(path, key), value, expectation);
        }
        return sub;
    }

    // 子键的完整路径：根节点下直接是键名，否则以 . 相连
    private static String join(String parent, String key) {
        return parent.isEmpty() ? key : parent + "." + key;
    }

    // 用于报错的路径：根节点显示为 <root>
    private String displayPath() {
        return path.isEmpty() ? "<root>" : path;
    }

    // ===== 内部：各类型的判定，value 是原始值，fullPath 是它的完整路径 =====

    private static @NotNull String parseString(@Nullable Object value, String fullPath)
            throws InvalidConfigurationException {
        if (value instanceof String string) {
            return string;
        }
        throw mismatch(fullPath, value, "expected a string");
    }

    private static boolean parseBoolean(@Nullable Object value, String fullPath)
            throws InvalidConfigurationException {
        if (value instanceof Boolean bool) {
            return bool;
        }
        throw mismatch(fullPath, value, "expected a boolean");
    }

    private static int parseInt(@Nullable Object value, String fullPath, long min, String expectation)
            throws InvalidConfigurationException {
        val integral = parseIntegral(value, fullPath, Integer.MIN_VALUE, Integer.MAX_VALUE, "integer out of int range");
        if (integral < min) {
            throw mismatch(fullPath, value, expectation);
        }
        return (int) integral;
    }

    private static long parseLong(@Nullable Object value, String fullPath, long min, String expectation)
            throws InvalidConfigurationException {
        val integral = parseIntegral(value, fullPath, Long.MIN_VALUE, Long.MAX_VALUE, "integer out of long range");
        if (integral < min) {
            throw mismatch(fullPath, value, expectation);
        }
        return integral;
    }

    // 数值的整数形式并检查取值范围。不是整数按 "expected an integer" 报错，超出范围按 outOfRange 报错
    private static long parseIntegral(@Nullable Object value, String fullPath, long min, long max,
                                      String outOfRange) throws InvalidConfigurationException {
        if (value == null) {
            throw missing(fullPath);
        }
        val integral = integralOf(value);
        if (integral == null) {
            // 放不进 long 的大整数也是整数，只是超出了范围
            val tooLarge = value instanceof BigInteger big && big.bitLength() >= 64;
            throw mismatch(fullPath, value, tooLarge ? outOfRange : "expected an integer");
        }
        if (integral < min || integral > max) {
            throw mismatch(fullPath, value, outOfRange);
        }
        return integral;
    }

    // 数值的整数形式：整数类型直接取，小数须为整数值（3.0 可以，3.5 不行）。不是整数时返回 null
    @Nullable
    private static Long integralOf(@NotNull Object value) {
        if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
            return ((Number) value).longValue();
        }
        if (value instanceof BigInteger big) {
            return big.bitLength() < 64 ? big.longValue() : null;
        }
        if (value instanceof Double || value instanceof Float) {
            val number = ((Number) value).doubleValue();
            // 以 double 表示的整数须有限、无小数部分，且绝对值不超过 2^53 才能被 long 精确表示
            if (Double.isFinite(number) && number == Math.rint(number) && Math.abs(number) <= 0x1.0p53) {
                return (long) number;
            }
        }
        return null;
    }

    private static double parseDouble(@Nullable Object value, String fullPath)
            throws InvalidConfigurationException {
        if (value == null) {
            throw missing(fullPath);
        }
        if (value instanceof Number number) {
            val result = number.doubleValue();
            if (Double.isFinite(result)) {
                return result;
            }
        }
        throw mismatch(fullPath, value, "expected a finite number");
    }

    private static <E extends Enum<E>> @NotNull E parseEnum(@Nullable Object value, @NotNull Class<E> type,
                                                            String fullPath) throws InvalidConfigurationException {
        val constants = Objects.requireNonNull(type.getEnumConstants(), "type must be an enum");
        if (value instanceof String name) {
            for (val constant : constants) {
                if (constant.name().equalsIgnoreCase(name)) {
                    return constant;
                }
            }
        }
        throw mismatch(fullPath, value, "expected one of " + Arrays.toString(constants));
    }

    private static @NotNull Vector parseVector(@NotNull ConfigurationSection section, String fullPath)
            throws InvalidConfigurationException {
        val vector = LakConfigUtil.readVector(section);
        if (vector != null) {
            return vector;
        }
        // 读不出来时逐分量定位，报出具体是哪个分量的问题
        for (val component : VECTOR_COMPONENTS) {
            if (!(section.get(component) instanceof Number)) {
                throw mismatch(join(fullPath, component), section.get(component), "expected a number");
            }
        }
        throw fail(fullPath, "invalid vector");
    }

    // 写了 world 就是有世界区域，没写就是无世界区域
    private static @NotNull IRegion parseRegion(@NotNull ConfigurationSection section, String fullPath)
            throws InvalidConfigurationException {
        return section.get("world") == null
                ? parseUnworldedRegion(section, fullPath)
                : parseWorldedRegion(section, fullPath);
    }

    private static @NotNull IUnworldedRegion parseUnworldedRegion(@NotNull ConfigurationSection section, String fullPath)
            throws InvalidConfigurationException {
        val region = IUnworldedRegion.parseFromConfigurationSection(section);
        if (region != null) {
            return region;
        }
        throw invalidRegion(section, fullPath);
    }

    // 有世界区域的解析器读不出世界时同样只返回 null，补查 world，把"世界没加载"与"形状写错"分开报
    private static @NotNull IWorldedRegion parseWorldedRegion(@NotNull ConfigurationSection section, String fullPath)
            throws InvalidConfigurationException {
        val region = IWorldedRegion.parseFromConfigurationSection(section);
        if (region != null) {
            return region;
        }
        if (section.get("type") != null && LakConfigUtil.readWorld(section) == null) {
            val world = section.get("world");
            throw fail(fullPath, world == null
                    ? "invalid region: missing world"
                    : "invalid region: world " + describe(world) + " is not loaded");
        }
        throw invalidRegion(section, fullPath);
    }

    // 区域解析器读不出来时一律返回 null，这里补上 type 是否写了，报出具体是哪种情况
    private static @NotNull InvalidConfigurationException invalidRegion(@NotNull ConfigurationSection section,
                                                                       String fullPath) {
        val type = section.getString("type");
        if (type == null) {
            return fail(fullPath, "invalid region: missing type");
        }
        return fail(fullPath, "invalid region of type " + describe(type) + " (unknown type or malformed fields)");
    }

    // ===== 内部：异常 =====

    private static @NotNull InvalidConfigurationException missing(String fullPath) {
        return fail(fullPath, "missing");
    }

    private static @NotNull InvalidConfigurationException mismatch(String fullPath, @Nullable Object value,
                                                                   String expectation) {
        return value == null ? missing(fullPath) : fail(fullPath, expectation + ", got " + describe(value));
    }

    private static @NotNull InvalidConfigurationException fail(String fullPath, String reason) {
        return new InvalidConfigurationException(fullPath + ": " + reason);
    }

    // 报错信息里对原始值的描述
    private static String describe(@Nullable Object value) {
        if (value == null) {
            return "nothing";
        }
        if (value instanceof String string) {
            return "\"" + string + "\"";
        }
        if (value instanceof Map<?, ?> || value instanceof ConfigurationSection) {
            return "a section";
        }
        if (value instanceof List<?>) {
            return "a list";
        }
        if (value instanceof Boolean || value instanceof Number) {
            return value.toString();
        }
        return value.getClass().getSimpleName();
    }

}

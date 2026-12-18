package com.zeolite.inventoryMenu;

import com.zeolite.internal.ZeoliteEvent;
import com.zeolite.inventoryMenu.internal.MenuHolder;
import com.zeolite.item.event.ZeoliteInventoryClickEvent;
import com.zeolite.item.event.ZeoliteInventoryDragEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 菜单抽象基类。配置随时可改：改动在下一次 createInventory() 生效，已打开的视图经 refresh 更新。
 */
public abstract class InventoryMenu<M extends InventoryMenu<M>> {

    /** 空格 = 空槽位，也作"无字符"的返回值。 */
    private static final char EMPTY = ' ';

    private Component title;
    private boolean handLocked = true;

    /** 字符布局，每行恰好 getRowWidth() 个字符。 */
    private final List<char[]> layout = new ArrayList<>();

    // 物品配置：静态存实例（放入时克隆），动态存每次构建重新生成的 Supplier
    private final Map<Character, ItemStack> charItems = new LinkedHashMap<>();
    private final Map<Character, Supplier<ItemStack>> charSuppliers = new LinkedHashMap<>();
    private final Map<Integer, ItemStack> slotItems = new LinkedHashMap<>();
    private final Map<Integer, Supplier<ItemStack>> slotSuppliers = new LinkedHashMap<>();

    // 回调绑定：绑定式（char/slot，命中自动取消）与全局式
    private final List<CharClickBinding> charClicks = new ArrayList<>();
    private final List<SlotClickBinding> slotClicks = new ArrayList<>();
    private final List<GlobalClickBinding> globalClicks = new ArrayList<>();
    private final List<Consumer<ZeoliteInventoryDragEvent>> dragListeners = new ArrayList<>();
    private final List<Consumer<Inventory>> buildCallbacks = new ArrayList<>();
    private final List<Consumer<InventoryCloseEvent>> closeCallbacks = new ArrayList<>();

    /** 配置版本：布局、物品、绑定式点击回调、onBuild 每改一次自增，视图据此识别过期。 */
    private int revision;

    /**
     * @param title 标题，null 视为空标题
     */
    protected InventoryMenu(Component title) {
        this.title = title == null ? Component.empty() : title;
    }

    // ===== 子类扩展契约 =====

    /** 创建空容器（不含物品与回调）：箱子按尺寸、漏斗/铁砧按 InventoryType，标题用 {@link #getTitle()} 取。 */
    protected abstract Inventory createContainer(MenuHolder holder);

    /** 布局每行字符数：箱子 9、漏斗 5、铁砧 3。 */
    protected abstract int getRowWidth();

    /** 容器总槽位数；未完成必要配置时为 0，createInventory() 拒绝。 */
    public abstract int getSize();

    /** 创建菜单身份载体；默认 {@code new MenuHolder(this)}，子类按需覆写。 */
    protected MenuHolder createMenuHolder() {
        return new MenuHolder(this);
    }

    /** {@link #map(String...)} 应用后的钩子（如 ChestMenu 据布局行数抬升 rows），基类空实现。 */
    protected void onMapApplied(int rowCount) {
    }

    /** 流式链式的自类型返回（子类以自身类型参数化基类，静态类型不收窄）。 */
    @SuppressWarnings("unchecked")
    protected final M self() {
        return (M) this;
    }

    // ===== 基础配置 =====

    /** 设置标题；null 视为空标题。 */
    public M title(Component title) {
        this.title = title == null ? Component.empty() : title;
        return self();
    }

    public Component getTitle() {
        return title;
    }

    /** 是否锁定交互，默认 true（全锁）；可储存菜单置 false。 */
    public M handLocked(boolean locked) {
        this.handLocked = locked;
        return self();
    }

    public boolean isHandLocked() {
        return handLocked;
    }

    // ===== 布局 =====

    /** 字符画布局：每行恰好 getRowWidth() 个字符，空格为空槽位；超出容器大小时抛出。 */
    public M map(String... rows) {
        if (rows == null || rows.length == 0) {
            throw new IllegalArgumentException("map requires at least one row (InventoryMenu.map)");
        }
        int width = getRowWidth();
        this.layout.clear();
        for (String row : rows) {
            if (row == null || row.length() != width) {
                throw new IllegalArgumentException("each layout row must be exactly " + width + " chars, got: \"" + row + "\" (InventoryMenu.map)");
            }
            this.layout.add(row.toCharArray());
        }
        onMapApplied(rows.length);
        if (rows.length * width > getSize()) {
            throw new IllegalArgumentException("layout of " + rows.length + " rows = " + (rows.length * width)
                + " slots exceeds container size " + getSize() + " (InventoryMenu.map)");
        }
        revision++;
        return self();
    }

    /** 槽位对应字符；布局范围外（含玩家背包槽位）返回 {@code ' '}。 */
    public char getSlot(int slot) {
        if (slot < 0) {
            return EMPTY;
        }
        int width = getRowWidth();
        int row = slot / width;
        if (row >= layout.size()) {
            return EMPTY;
        }
        return layout.get(row)[slot % width];
    }

    /** 字符对应全部槽位；无命中返回空列表。 */
    public List<Integer> getSlots(char bind) {
        List<Integer> slots = new ArrayList<>();
        int width = getRowWidth();
        for (int row = 0; row < layout.size(); row++) {
            char[] line = layout.get(row);
            for (int col = 0; col < width; col++) {
                if (line[col] == bind) {
                    slots.add(row * width + col);
                }
            }
        }
        return slots;
    }

    /** 字符对应第一个槽位；无命中返回 -1。 */
    public int getFirstSlot(char bind) {
        List<Integer> slots = getSlots(bind);
        return slots.isEmpty() ? -1 : slots.get(0);
    }

    // ===== 物品 =====

    /** 按字符设置静态物品，同字符全部槽位各放一份副本；null 解除绑定。 */
    public M set(char bind, ItemStack item) {
        checkBindChar(bind);
        if (item == null) {
            charItems.remove(bind);
        } else {
            charItems.put(bind, item);
        }
        charSuppliers.remove(bind);
        revision++;
        return self();
    }

    /** 按字符设置动态物品：每次构建重新生成，返回 null 则留空；与静态互斥、后设生效。 */
    public M setSupplier(char bind, Supplier<ItemStack> itemSupplier) {
        checkBindChar(bind);
        if (itemSupplier == null) {
            throw new IllegalArgumentException("itemSupplier must not be null (InventoryMenu.setSupplier)");
        }
        charSuppliers.put(bind, itemSupplier);
        charItems.remove(bind);
        revision++;
        return self();
    }

    /** 按字符设置静态物品并绑定点击回调（= set + onClick）。 */
    public M set(char bind, ItemStack item, Consumer<ZeoliteInventoryClickEvent> clickListener) {
        set(bind, item);
        onClick(bind, clickListener);
        return self();
    }

    /** 按槽位设置静态物品（覆盖同槽位字符物品）；null 解除绑定。 */
    public M set(int slot, ItemStack item) {
        checkSlot(slot);
        if (item == null) {
            slotItems.remove(slot);
        } else {
            slotItems.put(slot, item);
        }
        slotSuppliers.remove(slot);
        revision++;
        return self();
    }

    /** 按槽位设置动态物品：每次构建重新生成，返回 null 则留空；与静态互斥、后设生效。 */
    public M setSupplier(int slot, Supplier<ItemStack> itemSupplier) {
        checkSlot(slot);
        if (itemSupplier == null) {
            throw new IllegalArgumentException("itemSupplier must not be null (InventoryMenu.setSupplier)");
        }
        slotSuppliers.put(slot, itemSupplier);
        slotItems.remove(slot);
        revision++;
        return self();
    }

    /** 按槽位设置静态物品并绑定点击回调。 */
    public M set(int slot, ItemStack item, Consumer<ZeoliteInventoryClickEvent> clickListener) {
        set(slot, item);
        onClick(slot, clickListener);
        return self();
    }

    // ===== 回调 =====

    /** 绑定字符点击：命中即自动取消，不处理拖拽；只匹配菜单本体槽位。 */
    public M onClick(char bind, Consumer<ZeoliteInventoryClickEvent> listener) {
        checkBindChar(bind);
        checkListener(listener);
        charClicks.add(new CharClickBinding(bind, listener));
        revision++;
        return self();
    }

    /** 绑定 rawSlot 点击：命中即自动取消，不处理拖拽；rawSlot 覆盖整个视图（含玩家背包）。 */
    public M onClick(int rawSlot, Consumer<ZeoliteInventoryClickEvent> listener) {
        checkSlot(rawSlot);
        checkListener(listener);
        slotClicks.add(new SlotClickBinding(rawSlot, listener));
        revision++;
        return self();
    }

    /** 全局点击回调（= {@code onClick(true, listener)}）。 */
    public M onClick(Consumer<ZeoliteInventoryClickEvent> listener) {
        return onClick(true, listener);
    }

    /** 全局点击回调：视图内所有点击都收到，在绑定式回调之后执行；lock 为 true 时自动取消。 */
    public M onClick(boolean lock, Consumer<ZeoliteInventoryClickEvent> listener) {
        checkListener(listener);
        globalClicks.add(new GlobalClickBinding(lock, listener));
        return self();
    }

    /** 拖拽回调：视图内拖拽都收到，不自动取消，是否拦截由回调决定。 */
    public M onDrag(Consumer<ZeoliteInventoryDragEvent> listener) {
        checkListener(listener);
        dragListeners.add(listener);
        return self();
    }

    /** 构建回调：createInventory() 填充物品之后同步执行，每次构建都执行。 */
    public M onBuild(Consumer<Inventory> listener) {
        checkListener(listener);
        buildCallbacks.add(listener);
        revision++;
        return self();
    }

    /** 关闭回调：玩家关闭/菜单切换/服务器关闭时触发，收到原生事件。 */
    public M onClose(Consumer<InventoryCloseEvent> listener) {
        checkListener(listener);
        closeCallbacks.add(listener);
        return self();
    }

    // ===== 创建与打开 =====

    /**
     * 创建并装配 Inventory：依次 createMenuHolder、createContainer 回绑、渲染。
     * <p>每次调用产生全新 Inventory，按调用时的配置渲染；异常原样上抛。
     */
    public Inventory createInventory() {
        if (getSize() <= 0) {
            throw new IllegalStateException("container size undetermined, complete setup before createInventory (title: " + titleText() + ")");
        }
        if (layout.size() * getRowWidth() > getSize()) {
            throw new IllegalStateException("layout of " + layout.size() + " rows = " + (layout.size() * getRowWidth())
                + " slots exceeds container size " + getSize() + " (title: " + titleText() + ")");
        }
        MenuHolder holder = createMenuHolder();
        Inventory inventory = createContainer(holder);
        holder.bind(inventory);
        render(holder);
        return inventory;
    }

    /** 创建并打开菜单（先确保模块初始化）；主线程专用。 */
    public Inventory open(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("player must not be null (InventoryMenu.open)");
        }
        // 首次使用即初始化菜单模块（注册点击/拖拽/关闭路由）
        InventoryMenuManager.get();
        Inventory inventory = createInventory();
        player.openInventory(inventory);
        return inventory;
    }

    // ===== 刷新 =====

    /**
     * 原地重渲染本菜单的视图：清空后按当前配置重新填充并执行 onBuild 回调。
     * <p>不改标题与尺寸，二者的改动在下一次 createInventory() 生效。
     */
    public M refresh(Inventory view) {
        refreshView(requireHolder(view));
        return self();
    }

    /** 玩家当前打开的视图属于本菜单则原地刷新，否则忽略。 */
    public M refresh(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("player must not be null (InventoryMenu.refresh)");
        }
        MenuHolder holder = MenuHolder.holderOf(player.getOpenInventory().getTopInventory());
        if (holder != null && holder.getMenu() == this) {
            refreshView(holder);
        }
        return self();
    }

    /** 所有正在查看本菜单的玩家视图原地刷新；任一视图尺寸不符则整体抛出、一个不动。 */
    public M refreshAll() {
        List<MenuHolder> holders = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            MenuHolder holder = MenuHolder.holderOf(player.getOpenInventory().getTopInventory());
            if (holder != null && holder.getMenu() == this && !holders.contains(holder)) {
                holders.add(holder);
            }
        }
        for (MenuHolder holder : holders) {
            checkRefreshable(holder.getInventory());
        }
        for (MenuHolder holder : holders) {
            refreshView(holder);
        }
        return self();
    }

    // ===== 事件路由：包内可见，仅供 InventoryMenuManager 调用 =====

    /** 点击分发，依次为过期视图兜底、handLocked 默认取消、字符绑定、槽位绑定、全局回调；后写覆盖先写。 */
    void handleClick(ZeoliteInventoryClickEvent zEvent) {
        if (rejectIfStale(zEvent.getInventory(), zEvent)) {
            return;
        }
        // handLocked 先取消，回调可 setCanceled(false) 放行，回调的决定是最终决定
        if (handLocked) {
            zEvent.setCanceled(true);
        }
        char clicked = getSlot(zEvent.getRawSlot());
        for (CharClickBinding binding : charClicks) {
            if (binding.bind() == clicked) {
                zEvent.setCanceled(true);
                binding.listener().accept(zEvent);
            }
        }
        for (SlotClickBinding binding : slotClicks) {
            if (binding.rawSlot() == zEvent.getRawSlot()) {
                zEvent.setCanceled(true);
                binding.listener().accept(zEvent);
            }
        }
        for (GlobalClickBinding binding : globalClicks) {
            if (binding.lock()) {
                zEvent.setCanceled(true);
            }
            binding.listener().accept(zEvent);
        }
    }

    /** 拖拽分发：先做过期视图兜底；handLocked 时涉及菜单本体的拖拽默认取消，回调可覆盖。 */
    void handleDrag(ZeoliteInventoryDragEvent zEvent) {
        if (rejectIfStale(zEvent.getInventory(), zEvent)) {
            return;
        }
        // 纯玩家背包内的拖拽不动菜单物品，放行
        if (handLocked && zEvent.affectsTopInventory()) {
            zEvent.setCanceled(true);
        }
        for (Consumer<ZeoliteInventoryDragEvent> listener : dragListeners) {
            listener.accept(zEvent);
        }
    }

    /** 关闭分发（MenuListener 经 Manager 转发）。 */
    void handleClose(InventoryCloseEvent event) {
        for (Consumer<InventoryCloseEvent> listener : closeCallbacks) {
            listener.accept(event);
        }
    }

    // ===== 内部工具 =====

    // 填充顺序：字符静态、字符动态、槽位动态、槽位静态，后填充覆盖先填充
    private void fillItems(Inventory inventory) {
        int width = getRowWidth();
        for (int row = 0; row < layout.size(); row++) {
            char[] line = layout.get(row);
            for (int col = 0; col < width; col++) {
                char bind = line[col];
                if (bind == EMPTY) {
                    continue;
                }
                int slot = row * width + col;
                ItemStack item = charItems.get(bind);
                if (item != null) {
                    inventory.setItem(slot, item.clone());
                    continue;
                }
                Supplier<ItemStack> supplier = charSuppliers.get(bind);
                if (supplier != null) {
                    placeSupplied(inventory, slot, supplier.get());
                }
            }
        }
        for (Map.Entry<Integer, Supplier<ItemStack>> entry : slotSuppliers.entrySet()) {
            placeSupplied(inventory, entry.getKey(), entry.getValue().get());
        }
        for (Map.Entry<Integer, ItemStack> entry : slotItems.entrySet()) {
            checkSlotInRange(entry.getKey(), inventory.getSize());
            inventory.setItem(entry.getKey(), entry.getValue().clone());
        }
    }

    private void placeSupplied(Inventory inventory, int slot, ItemStack item) {
        // Supplier 返回 null = 本次该槽位留空
        if (item == null) {
            return;
        }
        checkSlotInRange(slot, inventory.getSize());
        inventory.setItem(slot, item.clone());
    }

    private void checkSlotInRange(int slot, int size) {
        if (slot >= size) {
            throw new IndexOutOfBoundsException("slot " + slot + " exceeds menu size " + size + " (title: " + titleText() + ")");
        }
    }

    // 版本在 onBuild 之后记录，回调里改配置也算已渲染
    private void render(MenuHolder holder) {
        Inventory view = holder.getInventory();
        fillItems(view);
        for (Consumer<Inventory> callback : buildCallbacks) {
            callback.accept(view);
        }
        holder.markRendered(revision);
    }

    private void refreshView(MenuHolder holder) {
        Inventory view = holder.getInventory();
        checkRefreshable(view);
        view.clear();
        render(holder);
    }

    private void checkRefreshable(Inventory view) {
        if (view.getSize() != getSize()) {
            throw new IllegalStateException("cannot refresh a " + view.getSize() + "-slot view, menu size is now "
                + getSize() + "; reopen the menu instead (title: " + titleText() + ")");
        }
    }

    private MenuHolder requireHolder(Inventory view) {
        MenuHolder holder = MenuHolder.holderOf(view);
        if (holder == null || holder.getMenu() != this) {
            throw new IllegalArgumentException(view == null
                ? "view must not be null (InventoryMenu.refresh)"
                : "view does not belong to this menu (InventoryMenu.refresh, title: " + titleText() + ")");
        }
        return holder;
    }

    // 过期视图（渲染后配置改过而未刷新）上玩家看到的是旧界面，按新配置分发会触发错误的回调，
    // 所以取消本次操作并刷新，不触发回调
    private boolean rejectIfStale(Inventory view, ZeoliteEvent zEvent) {
        MenuHolder holder = MenuHolder.holderOf(view);
        if (holder == null || holder.getMenu() != this || !holder.isStale(revision)) {
            return false;
        }
        zEvent.setCanceled(true);
        boolean sizeMatches = view.getSize() == getSize();
        if (sizeMatches) {
            refreshView(holder);
        }
        Bukkit.getLogger().warning("[ZeoliteLib:inventory_menu_manager] click/drag on stale view: config changed without refresh, "
            + (sizeMatches ? "view refreshed" : "size changed, reopen required") + " (title: " + titleText() + ")");
        return true;
    }

    // 异常信息里标题以纯文本呈现，避免 Component#toString 的结构化噪音
    private String titleText() {
        return PlainTextComponentSerializer.plainText().serialize(title);
    }

    private void checkBindChar(char bind) {
        if (bind == EMPTY) {
            throw new IllegalArgumentException("space is reserved for empty slots and cannot be a bind char (InventoryMenu)");
        }
    }

    private void checkSlot(int slot) {
        if (slot < 0) {
            throw new IllegalArgumentException("slot must not be negative, got: " + slot + " (InventoryMenu)");
        }
    }

    private void checkListener(Consumer<?> listener) {
        if (listener == null) {
            throw new IllegalArgumentException("listener must not be null (InventoryMenu)");
        }
    }

    // 回调绑定载体
    private record CharClickBinding(char bind, Consumer<ZeoliteInventoryClickEvent> listener) {
    }

    private record SlotClickBinding(int rawSlot, Consumer<ZeoliteInventoryClickEvent> listener) {
    }

    private record GlobalClickBinding(boolean lock, Consumer<ZeoliteInventoryClickEvent> listener) {
    }
}

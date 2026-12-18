package com.laktone.minigame.event.builtin;

import com.laktone.minigame.event.MgBukkitForwardedCancellableEvent;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;

/**
 * 方块被玩家破坏，对应 Bukkit 的 BlockBreakEvent。可取消。
 */
public class MgBlockBreakEvent extends MgBukkitForwardedCancellableEvent<BlockBreakEvent> {

    public MgBlockBreakEvent(BlockBreakEvent rawEvent) {
        super(rawEvent);
    }

    public Player getRawPlayer() {
        return getRawEvent().getPlayer();
    }

    public Block getRawBlock() {
        return getRawEvent().getBlock();
    }

}

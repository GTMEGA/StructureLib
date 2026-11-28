package com.gtnewhorizon.structurelib.events;

import com.gtnewhorizon.structurelib.structure.BlockInfo;

import net.minecraft.item.ItemStack;

public interface BlockPlacerProvider {
    BlockInfo getInfo(BlockInfo info);

    /**
     * @param stack info gotten from getInfo
     *
     * @return the stack associated with that info
     */
    ItemStack getCurrentStack(BlockInfo stack);

    /**
     * Reduce items associated with stack to be reduced with 1
     *
     * @param stack info gotten from getInfo
     */
    void decreaseCurrent(BlockInfo stack);

    /**
     * @param stack stack info gotten from getInfo
     *
     * @return if that info still has items associated with it
     */
    boolean canPlaceCurrent(BlockInfo stack);
}

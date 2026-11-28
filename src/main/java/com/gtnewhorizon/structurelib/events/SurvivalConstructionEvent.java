package com.gtnewhorizon.structurelib.events;

import com.gtnewhorizon.structurelib.structure.BlockInfo;
import lombok.RequiredArgsConstructor;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import cpw.mods.fml.common.eventhandler.Event;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Fired off when a player begins building a multiblock using the blueprint
 */
@RequiredArgsConstructor
public class SurvivalConstructionEvent extends Event {
    /**
     * The player initiating the structure construction
     */
    public final EntityPlayer player;

    /**
     * The item the player is holding
     */
    public final ItemStack itemStack;

    /**
     * The world the player is in
     */
    public final World world;

    /**
     * The location of the multiblock controller
     */
    public final int x, y, z;


    public static class Start extends SurvivalConstructionEvent {
        /**
         * Limit to how many blocks can be placed this call
         */
        public int placeLimit;
        /**
         * External provider for blocks that can be placed
         */
        public BlockPlacerProvider extraProvider = null;

        public Start(EntityPlayer player, ItemStack itemStack, World world, int x, int y, int z, int limit) {
            super(player, itemStack, world, x, y, z);
            placeLimit = limit;
        }
    }

    public static class End extends SurvivalConstructionEvent {
        public End(EntityPlayer player, ItemStack itemStack, World world, int x, int y, int z) {
            super(player, itemStack, world, x, y, z);
        }
    }
}

package com.gtnewhorizon.structurelib.alignment.constructable;

import com.gtnewhorizon.structurelib.StructureLib;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.IAlignment;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.events.BlockPlacerProvider;
import com.gtnewhorizon.structurelib.events.SurvivalConstructionEvent;
import com.gtnewhorizon.structurelib.item.ItemBlockInfoProvider;
import com.gtnewhorizon.structurelib.item.IBlockInfoProvider;
import com.gtnewhorizon.structurelib.structure.BlockInfo;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.util.Vec3Impl;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import lombok.RequiredArgsConstructor;
import lombok.val;
import lombok.var;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;

public class ConstructableUtility {
    private static final int LIMIT = 16;

    private ConstructableUtility() {

    }

    public static boolean handle(ItemStack aStack, EntityPlayer aPlayer, World aWorld, int aX, int aY, int aZ, int aSide) {
        StructureLibAPI.startHinting(aWorld);
        boolean ret = handle0(aStack, aPlayer, aWorld, aX, aY, aZ, aSide);
        StructureLibAPI.endHinting(aWorld);
        return ret;
    }

    private static boolean handle0(ItemStack aStack, EntityPlayer aPlayer, World aWorld, int aX, int aY, int aZ, int aSide) {
        TileEntity tTileEntity = aWorld.getTileEntity(aX, aY, aZ);
        if (tTileEntity == null || aPlayer instanceof FakePlayer) {
            return aPlayer instanceof EntityPlayerMP;
        }
        if (aPlayer instanceof EntityPlayerMP) {
            //struct gen
            if (aPlayer.isSneaking()) {
                if (aPlayer.capabilities.isCreativeMode) {
                    if (tTileEntity instanceof IConstructableProvider) {
                        IConstructable constructable = ((IConstructableProvider) tTileEntity).getConstructable();
                        if (constructable != null) {
                            constructable.construct(aStack, false);
                        }
                    } else if (tTileEntity instanceof IConstructable) {
                        ((IConstructable) tTileEntity).construct(aStack, false);
                    } else if (IMultiblockInfoContainer.contains(tTileEntity.getClass())) {
                        IMultiblockInfoContainer<TileEntity> iMultiblockInfoContainer = IMultiblockInfoContainer.get(tTileEntity.getClass());
                        if (tTileEntity instanceof IAlignment) {
                            iMultiblockInfoContainer.construct(aStack, false, tTileEntity,
                                    ((IAlignment) tTileEntity).getExtendedFacing());
                        } else {
                            iMultiblockInfoContainer.construct(aStack, false, tTileEntity,
                                    ExtendedFacing.of(ForgeDirection.getOrientation(aSide)));
                        }
                    }
                } else {
                    ICallbackable<?> callbackable = null;

                    if (tTileEntity instanceof ICallbackable) {
                        callbackable = (ICallbackable<?>) tTileEntity;
                    } else if (tTileEntity instanceof ICallbackableProvider) {
                        callbackable = ((ICallbackableProvider) tTileEntity).getCallbackable();
                    }

                    if (callbackable != null) {
                        val callback = new OnElementScanCallback();

                        val startEvent = new SurvivalConstructionEvent.Start(aPlayer, aStack, aWorld, aX, aY, aZ, LIMIT);
                        MinecraftForge.EVENT_BUS.post(startEvent);

                        callbackable.runCallback(aPlayer, aX, aY, aZ, aStack, callback);

                        var placedBlocks = 0;

                        val blockInfoSet = callback.blocksToPlace.keySet();

                        val inventoryProvider = new InventoryProvider(aPlayer.inventory);

                        main_loop:
                        for (var iterator = blockInfoSet.iterator(); placedBlocks < startEvent.placeLimit && iterator.hasNext(); ) {
                            val blockInfoToCheck = iterator.next();
                            if (blockInfoToCheck.block == null || blockInfoToCheck.block == Blocks.air) continue;

                            BlockInfo blockInfoToUse = null;
                            BlockPlacerProvider currentProvider = null;

                            if (startEvent.extraProvider != null) {
                                blockInfoToUse = startEvent.extraProvider.getInfo(blockInfoToCheck);
                                currentProvider = startEvent.extraProvider;
                            }
                            if (blockInfoToUse == null) {
                                blockInfoToUse = inventoryProvider.getInfo(blockInfoToCheck);
                                currentProvider = inventoryProvider;
                            }
                            if (blockInfoToUse == null) continue;

                            // blockInfoToUse might not be *exactly* the same as blockInfoToCheck
                            val positions = callback.blocksToPlace.get(blockInfoToCheck);

                            while (!positions.isEmpty()) {
                                if (placedBlocks >= startEvent.placeLimit) {
                                    break main_loop;
                                }

                                val position = positions.poll();

                                val x = position.get0();
                                val y = position.get1();
                                val z = position.get2();

                                val block = aWorld.getBlock(x, y, z);

                                if ((block.isAir(aWorld, x, y, z) || block.isReplaceable(aWorld, x, y, z)) && currentProvider.canPlaceCurrent(blockInfoToUse)) {
                                    val didPlace = aWorld.setBlock(x, y, z, blockInfoToUse.block, blockInfoToUse.meta, 3);

                                    if (didPlace) {
                                        blockInfoToUse.block.onBlockPlacedBy(aWorld, x, y, z, aPlayer, currentProvider.getCurrentStack(blockInfoToUse));
                                        blockInfoToUse.block.onPostBlockPlaced(aWorld, x, y, z, blockInfoToUse.meta);

                                        currentProvider.decreaseCurrent(blockInfoToUse);
                                        placedBlocks++;
                                    }
                                }
                            }
                        }

                        if (placedBlocks > 0) {
                            aPlayer.inventoryContainer.detectAndSendChanges();
                        }

                        val endEvent = new SurvivalConstructionEvent.End(aPlayer, aStack, aWorld, aX, aY, aZ);
                        MinecraftForge.EVENT_BUS.post(endEvent);
                    }
                }
            }
            return true;
        } else if (StructureLib.isCurrentPlayer(aPlayer)) {//particles and text client side
            if (!aPlayer.isSneaking()) {
                if (tTileEntity instanceof IConstructableProvider) {
                    IConstructable constructable = ((IConstructableProvider) tTileEntity).getConstructable();
                    if (constructable != null) {
                        constructable.construct(aStack, true);
                        StructureLib.addClientSideChatMessages(constructable.getStructureDescription(aStack));
                    }
                } else if (tTileEntity instanceof IConstructable) {
                    IConstructable constructable = (IConstructable) tTileEntity;
                    constructable.construct(aStack, true);
                    StructureLib.addClientSideChatMessages(constructable.getStructureDescription(aStack));
                    return false;
                } else if (IMultiblockInfoContainer.contains(tTileEntity.getClass())) {
                    IMultiblockInfoContainer<TileEntity> iMultiblockInfoContainer = IMultiblockInfoContainer.get(tTileEntity.getClass());
                    if (tTileEntity instanceof IAlignment) {
                        iMultiblockInfoContainer.construct(aStack, true, tTileEntity,
                                ((IAlignment) tTileEntity).getExtendedFacing());
                    } else {
                        iMultiblockInfoContainer.construct(aStack, true, tTileEntity,
                                ExtendedFacing.of(ForgeDirection.getOrientation(aSide)));
                    }
                    StructureLib.addClientSideChatMessages(IMultiblockInfoContainer.get(tTileEntity.getClass()).getDescription(aStack));
                    return false;
                }
            } else {
                if (!aPlayer.capabilities.isCreativeMode) {
                    ICallbackable<?> callbackable = null;

                    if (tTileEntity instanceof ICallbackableProvider) {
                        callbackable = ((ICallbackableProvider) tTileEntity).getCallbackable();
                    } else if (tTileEntity instanceof ICallbackable<?>) {
                        callbackable = (ICallbackable<?>) tTileEntity;
                    }

                    if (callbackable != null) {
                        aPlayer.swingItem();
                    }
                }
            }
        }
        return false;
    }


    private static class InventoryProvider implements BlockPlacerProvider {
        InventoryPlayer inventory;
        int currentIndex = 0;
        BlockInfo lastInfo = null;

        public InventoryProvider(InventoryPlayer inventory) {
            this.inventory = inventory;
        }

        @Override
        public BlockInfo getInfo(BlockInfo info) {
            if (lastInfo != info) currentIndex = 0;
            for (currentIndex = 0; currentIndex < inventory.mainInventory.length; currentIndex++) {
                val itemstack = inventory.mainInventory[currentIndex];

                if (itemstack == null) {
                    continue;
                }
                IBlockInfoProvider blockInfoProvider = null;

                if (itemstack.getItem() instanceof IBlockInfoProvider) {
                    blockInfoProvider = ((IBlockInfoProvider) itemstack.getItem());
                } else if (itemstack.getItem() != null && ItemBlock.class.equals(itemstack.getItem().getClass())) {
                    blockInfoProvider = new ItemBlockInfoProvider(itemstack);
                }

                if (blockInfoProvider == null) {
                    continue;
                }

                if (!blockInfoProvider.matches(itemstack, info)) {
                    continue;
                }

                return blockInfoProvider.getBlockInfo(itemstack);
            }
            return null;
        }

        @Override
        public boolean canPlaceCurrent(BlockInfo stack) {
            if (currentIndex >= inventory.mainInventory.length) return false;
            return inventory.mainInventory[currentIndex] != null;
        }

        @Override
        public void decreaseCurrent(BlockInfo stack) {
            inventory.decrStackSize(currentIndex, 1);
        }

        @Override
        public ItemStack getCurrentStack(BlockInfo stack) {
            return inventory.mainInventory[currentIndex];
        }
    }

    @SuppressWarnings("rawtypes")
    private static class OnElementScanCallback implements IStructureDefinition.Callback {
        final Map<BlockInfo, Queue<Vec3Impl>> blocksToPlace;

        public OnElementScanCallback() {
            this.blocksToPlace = new Object2ObjectArrayMap<>();
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public boolean onElementScan(int x, int y, int z,
                                     int a, int b, int c,
                                     World world,
                                     Object o,
                                     IStructureElement iStructureElement,
                                     boolean scanSuccessful) {
            if (scanSuccessful) {
                return true;
            }

            val blockInfoList = iStructureElement.getBlockInfo(o, world, x, y, z);

            val position = new Vec3Impl(x, y, z);

            for (val blockInfo : blockInfoList) {
                this.blocksToPlace.computeIfAbsent(blockInfo, key -> new ArrayDeque<>())
                                  .add(position);
            }

            return true;
        }
    }

    @RequiredArgsConstructor
    private static class ExtendedBlockInfo {
        final BlockInfo[] blockInfo;
        final Vec3Impl position;
    }
}

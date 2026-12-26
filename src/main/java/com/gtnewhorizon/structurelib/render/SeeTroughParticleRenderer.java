package com.gtnewhorizon.structurelib.render;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrays;
import lombok.val;
import org.lwjgl.opengl.GL11;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

import java.util.ArrayList;

import static net.minecraft.client.particle.EffectRenderer.particleTextures;

public class SeeTroughParticleRenderer {
    public static final SeeTroughParticleRenderer INSTANCE = new SeeTroughParticleRenderer();

    //TODO should be a circular array list
    private static final int MAX_FX = 8192;
    ObjectArrayList<EntityFX>[] layerLists = new ObjectArrayList[3];

    public SeeTroughParticleRenderer() {
        layerLists[0] = new ObjectArrayList<>();
        layerLists[1] = new ObjectArrayList<>();
        layerLists[2] = new ObjectArrayList<>();
    }

    public void addFX(EntityFX fx) {
        if (fx == null) return;
        int layer = fx.getFXLayer();
        if (layer < 0 || layer > layerLists.length) {
            return;
        }
        if (layerLists[layer].size() > MAX_FX) {
            layerLists[layer].remove(0);
        }
        layerLists[layer].add(fx);
    }

    public void removeFX(EntityFX fx) {
        if (fx == null) return;
        int layer = fx.getFXLayer();
        if (layer < 0 || layer > layerLists.length) {
            return;
        }
        layerLists[layer].remove(fx);
    }

    public void clear() {
        for (val list : layerLists) {
            list.clear();
        }
    }

    public int light = 0xFF_FF_FF_FF;

    @SubscribeEvent
    public void onWorldRenderTick(RenderWorldLastEvent event) {
        float rotX = ActiveRenderInfo.rotationX;
        float rotZ = ActiveRenderInfo.rotationZ;
        float rotYZ = ActiveRenderInfo.rotationYZ;
        float rotXY = ActiveRenderInfo.rotationXY;
        float rotXZ = ActiveRenderInfo.rotationXZ;

        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDepthMask(false);
        Tessellator tessellator = Tessellator.instance;

        int light = 0x00_00_00_C0;

        for (int i = 0; i < layerLists.length; i++) {
            if (i == 0) Minecraft.getMinecraft().renderEngine.bindTexture(particleTextures);
            else if (i == 1) Minecraft.getMinecraft().renderEngine.bindTexture(TextureMap.locationBlocksTexture);
            else if (i == 2) Minecraft.getMinecraft().renderEngine.bindTexture(TextureMap.locationItemsTexture);
            tessellator.startDrawingQuads();
            try {
                for (val fx : layerLists[i]) {
                    tessellator.setBrightness(light);
                    fx.renderParticle(tessellator, event.partialTicks, rotX, rotXZ, rotZ, rotYZ, rotXY);
                }
            } finally {
                tessellator.draw();
            }
        }
        GL11.glPopMatrix();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        val player = Minecraft.getMinecraft().thePlayer;
        if (player == null) return;
        if (event.phase == TickEvent.Phase.END) return;
        for (val list : layerLists) {
            val it = list.iterator();
            while (it.hasNext()) {
                val fx = it.next();
                try {
                    fx.onUpdate();
                } catch (Exception ignore) {
                    it.remove();
                    continue;
                }
                if (fx.isDead) {
                    it.remove();
                }
            }
            ObjectArrays.quickSort(list.elements(),0, list.size(),(a,b) -> {
                double aDist = 0;
                double bDist = 0;
                {
                    double x = a.posX - player.posX;
                    double y = a.posY - player.posY;
                    double z = a.posZ - player.posZ;
                    aDist = x*x + y*y + z*z;
                }
                {
                    double x = b.posX - player.posX;
                    double y = b.posY - player.posY;
                    double z = b.posZ - player.posZ;
                    bDist = x*x + y*y + z*z;
                }
                return (int) (bDist - aDist);
            });
        }
    }
}

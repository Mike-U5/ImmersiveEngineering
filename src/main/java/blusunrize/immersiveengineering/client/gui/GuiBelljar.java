package blusunrize.immersiveengineering.client.gui;

import java.util.ArrayList;

import org.lwjgl.opengl.GL11;

import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBelljar;
import blusunrize.immersiveengineering.common.gui.ContainerBelljar;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.StatCollector;

public class GuiBelljar extends GuiContainer
{
	private static final String TEXTURE = "immersiveengineering:textures/gui/belljar.png";
	TileEntityBelljar tile;
	public GuiBelljar(InventoryPlayer inventoryPlayer, TileEntityBelljar tile)
	{
		super(new ContainerBelljar(inventoryPlayer, tile));
		this.tile = tile;
	}

	@Override
	public void drawScreen(int mx, int my, float partial)
	{
		super.drawScreen(mx, my, partial);
		ArrayList<String> tooltip = new ArrayList<String>();
		ClientUtils.handleGuiTank(tile.tank, guiLeft+8,guiTop+8, 16,47, 176,30,20,51, mx,my, TEXTURE, tooltip);
		if(!tooltip.isEmpty())
			tooltip.add(StatCollector.translateToLocalFormatted("gui.ImmersiveEngineering.belljar.water", ((ContainerBelljar)inventorySlots).waterPercent+"%"));
		if(mx>=guiLeft+30&&mx<guiLeft+37 && my>=guiTop+22&&my<guiTop+68)
			tooltip.add(StatCollector.translateToLocalFormatted("gui.ImmersiveEngineering.belljar.fertilizer", ((ContainerBelljar)inventorySlots).fertilizerPercent+"%"));
		if(mx>guiLeft+158&&mx<guiLeft+165 && my>guiTop+22&&my<guiTop+68)
			tooltip.add(tile.energyStorage.getEnergyStored()+"/"+tile.energyStorage.getMaxEnergyStored()+" RF");
		if(!tooltip.isEmpty())
		{
			ClientUtils.drawHoveringText(tooltip, mx, my, fontRendererObj, guiLeft+xSize,-1);
			RenderHelper.enableGUIStandardItemLighting();
		}
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float f, int mx, int my)
	{
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glEnable(GL11.GL_BLEND);
		ClientUtils.bindTexture(TEXTURE);
		this.drawTexturedModalRect(guiLeft,guiTop, 0, 0, xSize, ySize);
		GL11.glDisable(GL11.GL_BLEND);

		ClientUtils.handleGuiTank(tile.tank, guiLeft+8,guiTop+8, 16,47, 176,30,20,51, mx,my, TEXTURE, null);
		int fertilizer = 46*((ContainerBelljar)inventorySlots).fertilizerPercent/100;
		ClientUtils.drawGradientRect(guiLeft+30,guiTop+22+(46-fertilizer), guiLeft+37,guiTop+68, 0xff95ed00, 0xff8a5a00);

		int stored = (int)(46*(tile.energyStorage.getEnergyStored()/(float)tile.energyStorage.getMaxEnergyStored()));
		ClientUtils.drawGradientRect(guiLeft+158,guiTop+22+(46-stored), guiLeft+165,guiTop+68, 0xffb51500, 0xff600b00);
	}
}

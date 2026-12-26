package blusunrize.immersiveengineering.client.gui;

import java.util.ArrayList;

import org.lwjgl.opengl.GL11;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMixer;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMixer.MixerProcess;
import blusunrize.immersiveengineering.common.gui.ContainerMixer;
import blusunrize.immersiveengineering.common.util.Lib;
import blusunrize.immersiveengineering.common.util.network.MessageTileSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

public class GuiMixer extends GuiContainer
{
	private static final String TEXTURE = "immersiveengineering:textures/gui/mixer.png";
	private static final int TANK_X = 76;
	private static final int TANK_Y = 11;
	private static final int TANK_W = 58;
	private static final int TANK_H = 47;

	TileEntityMixer tile;
	public GuiMixer(InventoryPlayer inventoryPlayer, TileEntityMixer tile)
	{
		super(new ContainerMixer(inventoryPlayer, tile));
		this.tile = tile;
		this.ySize = 167;
	}

	@Override
	public void initGui()
	{
		super.initGui();
		this.buttonList.clear();
		this.buttonList.add(new ButtonOutput(0, guiLeft+106,guiTop+61));
	}
	@Override
	protected void actionPerformed(GuiButton button)
	{
		if(button.id==0)
		{
			tile.outputAll = !tile.outputAll;
			NBTTagCompound tag = new NBTTagCompound();
			tag.setBoolean("outputAll", tile.outputAll);
			ImmersiveEngineering.packetHandler.sendToServer(new MessageTileSync(tile, tag));
		}
	}

	@Override
	public void drawScreen(int mx, int my, float partial)
	{
		super.drawScreen(mx, my, partial);
		ArrayList<String> tooltip = new ArrayList<String>();

		if(mx>=guiLeft+TANK_X&&mx<guiLeft+TANK_X+TANK_W && my>=guiTop+TANK_Y&&my<guiTop+TANK_Y+TANK_H)
		{
			if(tile.tank.getFluidTypes()==0)
			{
				tooltip.add(StatCollector.translateToLocal(Lib.GUI+"empty"));
				tooltip.add("0/"+tile.tank.getCapacity()+"mB");
			}
			else
			{
				int amount = 0;
				for(int i=tile.tank.getFluidTypes()-1; i>=0; i--)
				{
					FluidStack fs = tile.tank.fluids.get(i);
					int bottom = getFluidY(amount);
					amount += fs.amount;
					if(my>=getFluidY(amount) && my<bottom)
					{
						tooltip.add(fs.getLocalizedName());
						tooltip.add(EnumChatFormatting.GRAY.toString()+fs.amount+"/"+tile.tank.getCapacity()+"mB");
					}
				}
			}
		}
		if(mx>=guiLeft+158&&mx<guiLeft+165 && my>=guiTop+22&&my<guiTop+68)
			tooltip.add(tile.energyStorage.getEnergyStored()+"/"+tile.energyStorage.getMaxEnergyStored()+" RF");
		if(mx>=guiLeft+106&&mx<guiLeft+136 && my>=guiTop+61&&my<guiTop+77)
			tooltip.add(StatCollector.translateToLocal(Lib.GUI+"mixer.output"+(tile.outputAll?"All":"Single")));

		if(!tooltip.isEmpty())
		{
			ClientUtils.drawHoveringText(tooltip, mx, my, fontRendererObj, guiLeft+xSize,-1);
			RenderHelper.enableGUIStandardItemLighting();
		}
	}
	/**
	 * @return the height on screen up to which the tank is filled by the given amount
	 */
	private int getFluidY(int amount)
	{
		return guiTop+TANK_Y+TANK_H-(int)(TANK_H*(amount/(float)tile.tank.getCapacity()));
	}

	@Override
	protected void drawGuiContainerBackgroundLayer(float f, int mx, int my)
	{
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		ClientUtils.bindTexture(TEXTURE);
		this.drawTexturedModalRect(guiLeft,guiTop, 0, 0, xSize, ySize);

		for(MixerProcess process : tile.processQueue)
		{
			int h = Math.max(1, (int)((1-process.tick/(float)process.maxTicks)*16));
			for(int slot : process.slots)
				this.drawTexturedModalRect(guiLeft+24+slot%2*21,guiTop+7+slot/2*18+(16-h), 176,16-h, 2,h);
		}

		int stored = (int)(46*(tile.energyStorage.getEnergyStored()/(float)tile.energyStorage.getMaxEnergyStored()));
		ClientUtils.drawGradientRect(guiLeft+158,guiTop+22+(46-stored), guiLeft+165,guiTop+68, 0xffb51500, 0xff600b00);

		int amount = 0;
		for(int i=tile.tank.getFluidTypes()-1; i>=0; i--)
		{
			FluidStack fs = tile.tank.fluids.get(i);
			int bottom = getFluidY(amount);
			amount += fs.amount;
			int top = getFluidY(amount);
			if(bottom>top)
				ClientUtils.drawRepeatedFluidIcon(fs, guiLeft+TANK_X,top, TANK_W,bottom-top);
		}
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private class ButtonOutput extends GuiButton
	{
		ButtonOutput(int id, int x, int y)
		{
			super(id, x, y, 30,16, "");
		}
		@Override
		public void drawButton(Minecraft mc, int mx, int my)
		{
			ClientUtils.bindTexture(TEXTURE);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			this.drawTexturedModalRect(xPosition,yPosition, 176,tile.outputAll?98:82, width,height);
		}
	}
}

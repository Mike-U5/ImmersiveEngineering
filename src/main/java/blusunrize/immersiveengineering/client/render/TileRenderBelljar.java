package blusunrize.immersiveengineering.client.render;

import org.lwjgl.opengl.GL11;

import blusunrize.immersiveengineering.api.tool.BelljarHandler;
import blusunrize.immersiveengineering.api.tool.BelljarHandler.IPlantHandler;
import blusunrize.immersiveengineering.api.tool.BelljarHandler.RenderedBlock;
import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.client.models.ModelIEObj;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.BlockMetalDevices2;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBelljar;
import blusunrize.immersiveengineering.common.util.chickenbones.Matrix4;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStem;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.model.obj.WavefrontObject;

public class TileRenderBelljar extends TileRenderIE
{
	ModelIEObj model = new ModelIEObj("immersiveengineering:models/belljar.obj")
	{
		@Override
		public IIcon getBlockIcon(String groupName)
		{
			return IEContent.blockMetalDevice2.getIcon(0, BlockMetalDevices2.META_belljar);
		}
	};
	//Kept apart from the main model because its texture depends on the soil
	WavefrontObject soilModel = ClientUtils.getModel("immersiveengineering:models/belljar_soil.obj");

	@Override
	public void renderStatic(TileEntity tile, Tessellator tes, Matrix4 translationMatrix, Matrix4 rotationMatrix)
	{
		TileEntityBelljar belljar = (TileEntityBelljar)tile;
		translationMatrix.translate(.5, 0, .5);
		rotationMatrix.rotate(Math.toRadians(belljar.facing==3?180: belljar.facing==4?90: belljar.facing==5?-90: 0), 0,1,0);

		if(BlockRenderMetalDevices2.renderPass==1)
			model.render(tile, tes, translationMatrix, rotationMatrix, 0, false, "base_glass","dome_glass");
		else
		{
			model.render(tile, tes, translationMatrix, rotationMatrix, 0, false, "base","dome");
			ClientUtils.renderStaticWavefrontModelWithIcon(tile, soilModel, getSoilIcon(belljar.getStackInSlot(TileEntityBelljar.SLOT_SOIL)), tes, translationMatrix, rotationMatrix, 0, false, 1,1,1);
		}
	}

	private static IIcon getSoilIcon(ItemStack soil)
	{
		RenderedBlock block = BelljarHandler.getSoilTexture(soil);
		IIcon icon = block!=null?block.block.getIcon(1, block.meta): null;
		//An empty cloche shows its wooden tray
		return icon!=null?icon: IEContent.blockTreatedWood.getIcon(1, 0);
	}

	@Override
	public void renderDynamic(TileEntity tile, double x, double y, double z, float f)
	{
		TileEntityBelljar belljar = (TileEntityBelljar)tile;
		if(belljar.dummy || belljar.getWorldObj()==null)
			return;
		IPlantHandler handler = belljar.getCurrentPlantHandler();
		if(handler==null)
			return;
		ItemStack seed = belljar.getStackInSlot(TileEntityBelljar.SLOT_SEED);
		ItemStack soil = belljar.getStackInSlot(TileEntityBelljar.SLOT_SOIL);
		RenderedBlock[] plant = handler.getRenderedPlant(seed, soil, belljar.growth, belljar);
		if(plant==null)
			return;

		ClientUtils.bindAtlas(0);
		RenderHelper.disableStandardItemLighting();
		GL11.glColor4f(1,1,1,1);
		GL11.glPushMatrix();
		float scale = handler.getRenderSize(seed, soil, belljar.growth, belljar);
		GL11.glTranslated(x+(1-scale)/2, y+.125, z+(1-scale)/2);
		GL11.glScalef(scale, scale, scale);
		RenderBlocks renderer = new RenderBlocks(belljar.getWorldObj());
		for(RenderedBlock block : plant)
			if(block!=null)
			{
				GL11.glPushMatrix();
				GL11.glTranslatef(block.x, block.y, block.z);
				GL11.glScalef(block.scale, block.scale, block.scale);
				renderPlantBlock(renderer, belljar, block.block, block.meta);
				GL11.glPopMatrix();
			}
		GL11.glPopMatrix();
		RenderHelper.enableStandardItemLighting();
	}

	/**
	 * Renders the block at 0,0,0. The regular world rendering can't be used, since it takes the metadata from the world
	 */
	private static void renderPlantBlock(RenderBlocks renderer, TileEntityBelljar tile, Block block, int meta)
	{
		Tessellator tes = Tessellator.instance;
		//Reeds are tinted by the biome, everything else by its metadata
		int colour = block==Blocks.reeds?block.colorMultiplier(tile.getWorldObj(), tile.xCoord,tile.yCoord,tile.zCoord): block.getRenderColor(meta);
		float r = (colour>>16&255)/255f;
		float g = (colour>>8&255)/255f;
		float b = (colour&255)/255f;

		tes.startDrawingQuads();
		tes.setBrightness(block.getMixedBrightnessForBlock(tile.getWorldObj(), tile.xCoord,tile.yCoord+1,tile.zCoord));
		tes.setColorOpaque_F(r,g,b);
		int type = block.getRenderType();
		if(block instanceof BlockStem)
		{
			if(meta<7)
				renderer.renderBlockStemSmall(block, meta, (meta*2+2)/16d, 0,-.0625,0);
			else
			{
				renderer.renderBlockStemSmall(block, meta, .5, 0,-.0625,0);
				renderer.renderBlockStemBig((BlockStem)block, meta, 1, 1, 0,-.0625,0);
			}
		}
		else if(type==6)
			renderer.renderBlockCropsImpl(block, meta, 0,-.0625,0);
		else if(type==1)
			renderer.drawCrossedSquares(block.getIcon(0, meta), 0,0,0, 1);
		else
		{
			//The sides of a cactus are inset
			double inset = type==13?.0625: 0;
			renderer.setRenderBounds(0,0,0, 1,1,1);
			tes.setColorOpaque_F(r*.5f,g*.5f,b*.5f);
			renderer.renderFaceYNeg(block, 0,0,0, block.getIcon(0, meta));
			tes.setColorOpaque_F(r,g,b);
			renderer.renderFaceYPos(block, 0,0,0, block.getIcon(1, meta));
			tes.setColorOpaque_F(r*.8f,g*.8f,b*.8f);
			renderer.renderFaceZNeg(block, 0,0,inset, block.getIcon(2, meta));
			renderer.renderFaceZPos(block, 0,0,-inset, block.getIcon(3, meta));
			tes.setColorOpaque_F(r*.6f,g*.6f,b*.6f);
			renderer.renderFaceXNeg(block, inset,0,0, block.getIcon(4, meta));
			renderer.renderFaceXPos(block, -inset,0,0, block.getIcon(5, meta));
		}
		tes.draw();
	}
}

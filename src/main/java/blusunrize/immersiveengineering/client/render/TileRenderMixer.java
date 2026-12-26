package blusunrize.immersiveengineering.client.render;

import org.lwjgl.opengl.GL11;

import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.client.models.ModelIEObj;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.BlockMetalMultiblocks;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMixer;
import blusunrize.immersiveengineering.common.blocks.multiblocks.MultiblockMixer;
import blusunrize.immersiveengineering.common.util.chickenbones.Matrix4;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.model.obj.Vertex;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

public class TileRenderMixer extends TileRenderIE
{
	ModelIEObj model = new ModelMixer("immersiveengineering:models/mixer.obj");
	ModelIEObj modelAgitator = new ModelMixer("immersiveengineering:models/mixer_agitator.obj");

	@Override
	public void renderStatic(TileEntity tile, Tessellator tes, Matrix4 translationMatrix, Matrix4 rotationMatrix)
	{
		TileEntityMixer mixer = (TileEntityMixer)tile;
		translationMatrix.translate(.5, 0, .5);
		rotationMatrix.rotate(Math.toRadians(getRotation(mixer.facing)), 0,1,0);
		if(mixer.mirrored)
			translationMatrix.scale(new Vertex(mixer.facing<4?-1:1,1,mixer.facing>3?-1:1));
		model.render(tile, tes, translationMatrix, rotationMatrix, 0, mixer.mirrored);

		//Without a world, there is no dynamic rendering
		if(tile.getWorldObj()==null)
		{
			ForgeDirection back = ForgeDirection.getOrientation(mixer.facing).getOpposite();
			ForgeDirection right = MultiblockMixer.getRight(mixer.facing, false);
			translationMatrix.translate((back.offsetX+right.offsetX)*.5, 0, (back.offsetZ+right.offsetZ)*.5);
			modelAgitator.render(tile, tes, translationMatrix, rotationMatrix, 0, mixer.mirrored);
		}
	}

	private static int getRotation(int facing)
	{
		return facing==2?180: facing==4?-90: facing==5?90: 0;
	}

	@Override
	public void renderDynamic(TileEntity tile, double x, double y, double z, float f)
	{
		TileEntityMixer mixer = (TileEntityMixer)tile;
		if(!mixer.formed || mixer.pos!=TileEntityMixer.POS_MASTER)
			return;

		//Center of the vat
		ForgeDirection back = ForgeDirection.getOrientation(mixer.facing).getOpposite();
		ForgeDirection right = MultiblockMixer.getRight(mixer.facing, mixer.mirrored);
		GL11.glPushMatrix();
		GL11.glTranslated(x+.5+(back.offsetX+right.offsetX)*.5, y, z+.5+(back.offsetZ+right.offsetZ)*.5);
		GL11.glColor4f(1,1,1,1);
		RenderHelper.disableStandardItemLighting();

		GL11.glPushMatrix();
		GL11.glRotatef(mixer.agitatorRotation-(mixer.active?(1-f)*9:0), 0,1,0);
		ClientUtils.bindAtlas(0);
		Tessellator tes = ClientUtils.tes();
		tes.startDrawingQuads();
		modelAgitator.render(tile, tes, new Matrix4(), new Matrix4(), 0, false);
		tes.draw();
		GL11.glPopMatrix();

		int light = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord+1, tile.zCoord, 0);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light%65536, light/65536);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT);
		GL11.glEnable(GL11.GL_BLEND);
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glTranslatef(0,-.125f,0);
		GL11.glScalef(.0625f,1,.0625f);
		GL11.glRotatef(90, 1,0,0);
		for(int i=mixer.tank.getFluidTypes()-1; i>=0; i--)
		{
			FluidStack fs = mixer.tank.fluids.get(i);
			float height = fs.amount/(float)mixer.tank.getCapacity()*1.125f;
			GL11.glTranslatef(0,0,-height);
			//The bottom of the vat is narrower
			float w = i<mixer.tank.getFluidTypes()-1||height>=.125?26: 16+height/.0125f;
			ClientUtils.drawRepeatedFluidIcon(fs, -w/2,-w/2, w,w);
		}
		GL11.glPopAttrib();
		RenderHelper.enableStandardItemLighting();
		GL11.glPopMatrix();
	}

	private static class ModelMixer extends ModelIEObj
	{
		ModelMixer(String path)
		{
			super(path);
		}
		@Override
		public IIcon getBlockIcon(String groupName)
		{
			return IEContent.blockMetalMultiblocks.getIcon(0, BlockMetalMultiblocks.META_mixer);
		}
	}
}

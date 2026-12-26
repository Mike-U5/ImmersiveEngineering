package blusunrize.immersiveengineering.common.blocks.multiblocks;

import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.BlockMetalDecoration;
import blusunrize.immersiveengineering.common.blocks.metal.BlockMetalDevices2;
import blusunrize.immersiveengineering.common.blocks.metal.BlockMetalMultiblocks;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMixer;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public class MultiblockMixer implements IMultiblock
{
	public static MultiblockMixer instance = new MultiblockMixer();
	/** height, length (front to back), width */
	static final ItemStack[][][] structure;
	static{
		ItemStack light = new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_lightEngineering);
		ItemStack heavy = new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_heavyEngineering);
		ItemStack scaffold = new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_scaffolding);
		ItemStack sheet = new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_sheetMetal);
		ItemStack fence = new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_fence);
		ItemStack pipe = new ItemStack(IEContent.blockMetalDevice2,1,BlockMetalDevices2.META_fluidPipe);
		structure = new ItemStack[][][]{
			{{light,pipe,scaffold}, {pipe,pipe,scaffold}, {scaffold,scaffold,scaffold}},
			{{light,null,heavy}, {light,sheet,sheet}, {null,sheet,sheet}},
			{{null,null,null}, {fence,light,null}, {null,null,null}}
		};
	}

	@Override
	public ItemStack[][][] getStructureManual()
	{
		return structure;
	}
	@Override
	@SideOnly(Side.CLIENT)
	public boolean overwriteBlockRender(ItemStack stack, int iterator)
	{
		return false;
	}
	@Override
	@SideOnly(Side.CLIENT)
	public boolean canRenderFormedStructure()
	{
		return true;
	}
	@Override
	@SideOnly(Side.CLIENT)
	public void renderFormedStructure()
	{
		TileEntityMixer tile = new TileEntityMixer();
		tile.formed = true;
		tile.pos = TileEntityMixer.POS_MASTER;
		tile.facing = 4;
		ClientUtils.bindAtlas(0);
		ClientUtils.tes().startDrawingQuads();
		ClientUtils.tes().setTranslation(-.5,-.5,-.5);
		ClientUtils.handleStaticTileRenderer(tile, false);
		ClientUtils.tes().setTranslation(0,0,0);
		ClientUtils.tes().draw();
	}
	@Override
	public float getManualScale()
	{
		return 13;
	}

	@Override
	public String getUniqueName()
	{
		return "IE:Mixer";
	}

	@Override
	public boolean isBlockTrigger(Block b, int meta)
	{
		return b==IEContent.blockMetalDecoration && meta==BlockMetalDecoration.META_sheetMetal;
	}

	@Override
	public boolean createStructure(World world, int x, int y, int z, int side, EntityPlayer player)
	{
		if(side==0||side==1)
			return false;
		boolean mirrored = false;
		if(!structureCheck(world, x, y, z, side, false))
		{
			mirrored = true;
			if(!structureCheck(world, x, y, z, side, true))
				return false;
		}

		for(int pos=0; pos<27; pos++)
			if(getStack(pos)!=null)
			{
				int[] offset = getOffset(pos, side, mirrored);
				world.setBlock(x+offset[0],y+offset[1],z+offset[2], IEContent.blockMetalMultiblocks, BlockMetalMultiblocks.META_mixer, 0x3);
				TileEntity te = world.getTileEntity(x+offset[0],y+offset[1],z+offset[2]);
				if(te instanceof TileEntityMixer)
				{
					TileEntityMixer tile = (TileEntityMixer)te;
					tile.facing = side;
					tile.formed = true;
					tile.pos = pos;
					tile.offset = offset;
					tile.mirrored = mirrored;
					tile.markDirty();
					world.markBlockForUpdate(tile.xCoord,tile.yCoord,tile.zCoord);
				}
			}
		return true;
	}

	boolean structureCheck(World world, int x, int y, int z, int side, boolean mirrored)
	{
		for(int pos=0; pos<27; pos++)
		{
			ItemStack stack = getStack(pos);
			if(stack==null)
				continue;
			int[] offset = getOffset(pos, side, mirrored);
			if(world.getBlock(x+offset[0],y+offset[1],z+offset[2])!=Block.getBlockFromItem(stack.getItem()) || world.getBlockMetadata(x+offset[0],y+offset[1],z+offset[2])!=stack.getItemDamage())
				return false;
		}
		return true;
	}

	public static ItemStack getStack(int pos)
	{
		return pos<0||pos>=27?null: structure[pos/9][pos%9/3][pos%3];
	}
	/**
	 * @param facing the side the front of the machine points to
	 * @return the distance between the master and the given position
	 */
	public static int[] getOffset(int pos, int facing, boolean mirrored)
	{
		int l = pos%9/3-1;
		int w = pos%3-1;
		ForgeDirection back = ForgeDirection.getOrientation(facing).getOpposite();
		ForgeDirection right = getRight(facing, mirrored);
		return new int[]{back.offsetX*l+right.offsetX*w, pos/9-1, back.offsetZ*l+right.offsetZ*w};
	}
	/**
	 * @return the direction in which the width increases. For a player looking at the front, that's their right, unless mirrored
	 */
	public static ForgeDirection getRight(int facing, boolean mirrored)
	{
		ForgeDirection right = ForgeDirection.getOrientation(facing).getOpposite().getRotation(ForgeDirection.UP);
		return mirrored?right.getOpposite(): right;
	}

	@Override
	public ItemStack[] getTotalMaterials()
	{
		return new ItemStack[]{
				new ItemStack(IEContent.blockMetalDecoration,5,BlockMetalDecoration.META_scaffolding),
				new ItemStack(IEContent.blockMetalDevice2,3,BlockMetalDevices2.META_fluidPipe),
				new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_heavyEngineering),
				new ItemStack(IEContent.blockMetalDecoration,4,BlockMetalDecoration.META_lightEngineering),
				new ItemStack(IEContent.blockMetalDecoration,4,BlockMetalDecoration.META_sheetMetal),
				new ItemStack(IEContent.blockMetalDecoration,1,BlockMetalDecoration.META_fence)};
	}
}

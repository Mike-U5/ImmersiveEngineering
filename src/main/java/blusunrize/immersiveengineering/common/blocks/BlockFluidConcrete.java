package blusunrize.immersiveengineering.common.blocks;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.Random;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;

/**
 * Liquid concrete spreads like any other fluid, then hardens after a while
 * 
 * @author BluSunrize - 22.01.2017
 */
public class BlockFluidConcrete extends BlockFluidClassic
{
	/** Enough time to spread as far as possible */
	private static final int HARDENING_TIME = 300;
	private static final int MAX_HARDENED_BLOCKS = 512;
	@SideOnly(Side.CLIENT)
	private IIcon iconStill;
	@SideOnly(Side.CLIENT)
	private IIcon iconFlow;

	public BlockFluidConcrete(Fluid fluid)
	{
		super(fluid, Material.water);
		//A random tick would harden the source ahead of time
		this.setTickRandomly(false);
		this.setBlockName("ImmersiveEngineering.fluidConcrete");
		GameRegistry.registerBlock(this, "fluidConcrete");
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void registerBlockIcons(IIconRegister iconRegister)
	{
		iconStill = iconRegister.registerIcon("immersiveengineering:fluid/concrete_still");
		iconFlow = iconRegister.registerIcon("immersiveengineering:fluid/concrete_flow");
	}
	@Override
	@SideOnly(Side.CLIENT)
	public IIcon getIcon(int side, int meta)
	{
		return side<2?iconStill: iconFlow;
	}

	@Override
	public void onBlockAdded(World world, int x, int y, int z)
	{
		if(world.getBlockMetadata(x, y, z)==0)
		{
			//There can only be one scheduled update per block. For sources that is the hardening, so they have to flow right now
			world.scheduleBlockUpdate(x, y, z, this, HARDENING_TIME);
			super.updateTick(world, x, y, z, world.rand);
		}
		else
			super.onBlockAdded(world, x, y, z);
	}
	@Override
	public void onNeighborBlockChange(World world, int x, int y, int z, Block block)
	{
		if(world.getBlockMetadata(x, y, z)==0)
			world.scheduleBlockUpdate(x, y, z, this, HARDENING_TIME);
		else
			super.onNeighborBlockChange(world, x, y, z, block);
	}
	@Override
	public void updateTick(World world, int x, int y, int z, Random rand)
	{
		if(world.getBlockMetadata(x, y, z)==0)
			harden(world, x, y, z);
		else
			super.updateTick(world, x, y, z, rand);
	}

	/**
	 * Hardens the source and everything that flowed from it. This is done in one go, since the flow would recede without its source
	 */
	private void harden(World world, int x, int y, int z)
	{
		HashSet<ChunkCoordinates> found = new HashSet<ChunkCoordinates>();
		LinkedList<ChunkCoordinates> queue = new LinkedList<ChunkCoordinates>();
		ChunkCoordinates start = new ChunkCoordinates(x, y, z);
		found.add(start);
		queue.add(start);
		while(!queue.isEmpty() && found.size()<MAX_HARDENED_BLOCKS)
		{
			ChunkCoordinates cc = queue.removeFirst();
			for(int i=0; i<6; i++)
			{
				ChunkCoordinates next = new ChunkCoordinates(cc.posX+(i==4?-1:i==5?1:0), cc.posY+(i==0?-1:i==1?1:0), cc.posZ+(i==2?-1:i==3?1:0));
				//Other sources have their own timer
				if(world.blockExists(next.posX,next.posY,next.posZ) && world.getBlock(next.posX,next.posY,next.posZ)==this && world.getBlockMetadata(next.posX,next.posY,next.posZ)!=0 && found.add(next))
					queue.add(next);
			}
		}
		//Neighbours are only notified once everything is solid
		for(ChunkCoordinates cc : found)
		{
			int level = world.getBlockMetadata(cc.posX,cc.posY,cc.posZ);
			if(level<=1)
				world.setBlock(cc.posX,cc.posY,cc.posZ, IEContent.blockStoneDecoration, 4, 2);
			else if(level<5)
				world.setBlock(cc.posX,cc.posY,cc.posZ, IEContent.blockStoneSlabs, 1, 2);
			else
				world.setBlock(cc.posX,cc.posY,cc.posZ, Blocks.air, 0, 2);
		}
		for(ChunkCoordinates cc : found)
			world.notifyBlocksOfNeighborChange(cc.posX,cc.posY,cc.posZ, world.getBlock(cc.posX,cc.posY,cc.posZ));
	}

	@Override
	public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity)
	{
		if(!world.isRemote && entity instanceof EntityLivingBase)
			((EntityLivingBase)entity).addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 20, 3));
	}
}

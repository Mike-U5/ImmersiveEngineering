package blusunrize.immersiveengineering.api.tool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.oredict.OreDictionary;

/**
 * @author BluSunrize - 09.03.2017
 * <p>
 * A handler for plantgrowth within the belljars/cloches<br>
 * Backported from the 1.10 version of the mod
 */
public class BelljarHandler
{
	private static final List<IPlantHandler> handlers = new ArrayList<IPlantHandler>();
	private static final List<SoilTexture> soilTextures = new ArrayList<SoilTexture>();
	private static final List<ItemStack> fertilizers = new ArrayList<ItemStack>();

	public static void registerHandler(IPlantHandler handler)
	{
		handlers.add(handler);
	}
	public static IPlantHandler getHandler(ItemStack seed)
	{
		if(seed==null)
			return null;
		for(IPlantHandler handler : handlers)
			if(handler.isValid(seed))
				return handler;
		return null;
	}

	/**
	 * Makes the given soil use the top texture of a different block, e.g. dirt being displayed as farmland
	 */
	public static void registerSoilTexture(ItemStack soil, Block block, int meta)
	{
		soilTextures.add(new SoilTexture(soil, new RenderedBlock(block, meta)));
	}
	/**
	 * @return the block whose top texture represents the soil, or null if the soil isn't a block
	 */
	public static RenderedBlock getSoilTexture(ItemStack soil)
	{
		if(soil==null)
			return null;
		for(SoilTexture texture : soilTextures)
			if(OreDictionary.itemMatches(texture.soil, soil, false))
				return texture.block;
		Block block = Block.getBlockFromItem(soil.getItem());
		return block==null||block==Blocks.air?null: new RenderedBlock(block, soil.getItem().getMetadata(soil.getItemDamage()));
	}

	/**
	 * Allows the item to be used to speed up the growth of plants
	 */
	public static void registerFertilizer(ItemStack fertilizer)
	{
		fertilizers.add(fertilizer);
	}
	public static boolean isFertilizer(ItemStack stack)
	{
		if(stack!=null)
			for(ItemStack fertilizer : fertilizers)
				if(OreDictionary.itemMatches(fertilizer, stack, false))
					return true;
		return false;
	}

	public interface IPlantHandler
	{
		/** How long the default plants take to grow with an unmodified growth step */
		int DEFAULT_GROWTH_TIME = 160;

		boolean isValid(ItemStack seed);
		boolean isCorrectSoil(ItemStack seed, ItemStack soil);
		/** @return the growth to add per tick, a plant is fully grown at 1. The Garden Cloche scales this, so that {@link #DEFAULT_GROWTH_TIME} becomes the time set in the config */
		float getGrowthStep(ItemStack seed, ItemStack soil, float growth, TileEntity tile);
		ItemStack[] getOutput(ItemStack seed, ItemStack soil, TileEntity tile);
		/** @return the growth value after the plant was harvested */
		float resetGrowth(ItemStack seed, ItemStack soil, float growth, TileEntity tile);
		/** @return the blocks making up the plant, or null to render nothing. Only called on the client */
		RenderedBlock[] getRenderedPlant(ItemStack seed, ItemStack soil, float growth, TileEntity tile);
		/** @return the scale of the entire plant */
		float getRenderSize(ItemStack seed, ItemStack soil, float growth, TileEntity tile);
	}

	/**
	 * A block, positioned and scaled relative to the soil. A block of scale 1 at 0,0,0 fills the space above the soil
	 */
	public static class RenderedBlock
	{
		public final Block block;
		public final int meta;
		public final float x;
		public final float y;
		public final float z;
		public final float scale;

		public RenderedBlock(Block block, int meta)
		{
			this(block, meta, 0,0,0, 1);
		}
		public RenderedBlock(Block block, int meta, float x, float y, float z, float scale)
		{
			this.block = block;
			this.meta = meta;
			this.x = x;
			this.y = y;
			this.z = z;
			this.scale = scale;
		}
	}

	private static class SoilTexture
	{
		final ItemStack soil;
		final RenderedBlock block;
		SoilTexture(ItemStack soil, RenderedBlock block)
		{
			this.soil = soil;
			this.block = block;
		}
	}

	protected static class PlantEntry
	{
		public final ItemStack seed;
		public final ItemStack[] output;
		public final ItemStack soil;
		public final Block block;
		public final int maxMeta;
		PlantEntry(ItemStack seed, ItemStack[] output, ItemStack soil, Block block, int maxMeta)
		{
			this.seed = seed;
			this.output = output;
			this.soil = soil;
			this.block = block;
			this.maxMeta = maxMeta;
		}
	}

	public static class DefaultPlantHandler implements IPlantHandler
	{
		private final List<PlantEntry> entries = new ArrayList<PlantEntry>();

		/**
		 * @param block the block used to render the plant
		 * @param maxMeta the metadata of the fully grown block, 0 if it has no growth stages
		 */
		public void register(ItemStack seed, ItemStack[] output, ItemStack soil, Block block, int maxMeta)
		{
			entries.add(new PlantEntry(seed, output, soil, block, maxMeta));
		}
		protected PlantEntry getEntry(ItemStack seed)
		{
			if(seed!=null)
				for(PlantEntry entry : entries)
					if(OreDictionary.itemMatches(entry.seed, seed, false))
						return entry;
			return null;
		}

		@Override
		public boolean isValid(ItemStack seed)
		{
			return getEntry(seed)!=null;
		}
		@Override
		public boolean isCorrectSoil(ItemStack seed, ItemStack soil)
		{
			PlantEntry entry = getEntry(seed);
			return entry!=null && soil!=null && OreDictionary.itemMatches(entry.soil, soil, false);
		}
		@Override
		public float getGrowthStep(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return .00625f;
		}
		@Override
		public ItemStack[] getOutput(ItemStack seed, ItemStack soil, TileEntity tile)
		{
			PlantEntry entry = getEntry(seed);
			return entry!=null?entry.output: new ItemStack[0];
		}
		@Override
		public float resetGrowth(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return 0;
		}
		@Override
		public RenderedBlock[] getRenderedPlant(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			PlantEntry entry = getEntry(seed);
			if(entry==null)
				return null;
			return new RenderedBlock[]{new RenderedBlock(entry.block, getMeta(entry, growth))};
		}
		@Override
		public float getRenderSize(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return .875f;
		}

		protected static int getMeta(PlantEntry entry, float growth)
		{
			return Math.max(0, Math.min(entry.maxMeta, Math.round(entry.maxMeta*growth)));
		}
	}

	/** Regular crops, growing through their metadata stages */
	public static final DefaultPlantHandler cropHandler = new DefaultPlantHandler();
	/** Stems, which stay in place when the fruit is harvested */
	public static final DefaultPlantHandler stemHandler = new DefaultPlantHandler()
	{
		@Override
		public float getGrowthStep(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return growth<.5f?.00625f:.003125f;
		}
		@Override
		public float resetGrowth(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return .5f;
		}
		@Override
		public RenderedBlock[] getRenderedPlant(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			PlantEntry entry = getEntry(seed);
			if(entry==null)
				return null;
			//The stem is moved to the side to make space for the fruit
			RenderedBlock stem = new RenderedBlock(entry.block, getMeta(entry, 2*growth), -.25f,0,0, 1);
			Block fruit = growth>.5f && entry.output.length>0? Block.getBlockFromItem(entry.output[0].getItem()): null;
			if(fruit==null || fruit==Blocks.air)
				return new RenderedBlock[]{stem};
			float scale = (Math.min(growth, 1)-.5f)*.5f;
			return new RenderedBlock[]{stem, new RenderedBlock(fruit, entry.output[0].getItemDamage(), .6875f-scale/2,.5f-scale,.5f-scale/2, scale)};
		}
		@Override
		public float getRenderSize(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return 1;
		}
	};
	/** Plants that grow by stacking blocks on top of each other */
	public static final DefaultPlantHandler stackingHandler = new DefaultPlantHandler()
	{
		@Override
		public RenderedBlock[] getRenderedPlant(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			PlantEntry entry = getEntry(seed);
			if(entry==null)
				return null;
			return new RenderedBlock[]{new RenderedBlock(entry.block, 0), new RenderedBlock(entry.block, 0, 0,1,0, 1)};
		}
		@Override
		public float getRenderSize(ItemStack seed, ItemStack soil, float growth, TileEntity tile)
		{
			return .6875f;
		}
	};

	static
	{
		registerHandler(cropHandler);
		registerHandler(stemHandler);
		registerHandler(stackingHandler);

		ItemStack dirt = new ItemStack(Blocks.dirt);
		ItemStack sand = new ItemStack(Blocks.sand);
		ItemStack mycelium = new ItemStack(Blocks.mycelium);
		registerSoilTexture(dirt, Blocks.farmland, 7);
		registerFertilizer(new ItemStack(Items.dye, 1, 15));

		cropHandler.register(new ItemStack(Items.wheat_seeds), new ItemStack[]{new ItemStack(Items.wheat)}, dirt, Blocks.wheat, 7);
		cropHandler.register(new ItemStack(Items.potato), new ItemStack[]{new ItemStack(Items.potato,2)}, dirt, Blocks.potatoes, 7);
		cropHandler.register(new ItemStack(Items.carrot), new ItemStack[]{new ItemStack(Items.carrot,2)}, dirt, Blocks.carrots, 7);
		cropHandler.register(new ItemStack(Items.nether_wart), new ItemStack[]{new ItemStack(Items.nether_wart,2)}, new ItemStack(Blocks.soul_sand), Blocks.nether_wart, 3);
		cropHandler.register(new ItemStack(Blocks.red_mushroom), new ItemStack[]{new ItemStack(Blocks.red_mushroom,2)}, mycelium, Blocks.red_mushroom, 0);
		cropHandler.register(new ItemStack(Blocks.brown_mushroom), new ItemStack[]{new ItemStack(Blocks.brown_mushroom,2)}, mycelium, Blocks.brown_mushroom, 0);

		stemHandler.register(new ItemStack(Items.pumpkin_seeds), new ItemStack[]{new ItemStack(Blocks.pumpkin)}, dirt, Blocks.pumpkin_stem, 7);
		stemHandler.register(new ItemStack(Items.melon_seeds), new ItemStack[]{new ItemStack(Blocks.melon_block)}, dirt, Blocks.melon_stem, 7);

		stackingHandler.register(new ItemStack(Items.reeds), new ItemStack[]{new ItemStack(Items.reeds,2)}, sand, Blocks.reeds, 0);
		stackingHandler.register(new ItemStack(Blocks.cactus), new ItemStack[]{new ItemStack(Blocks.cactus,2)}, sand, Blocks.cactus, 0);
	}
}

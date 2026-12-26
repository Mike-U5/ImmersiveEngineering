package blusunrize.immersiveengineering.common.crafting;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;

import blusunrize.immersiveengineering.api.ApiUtils;
import blusunrize.immersiveengineering.api.crafting.MixerRecipe;
import blusunrize.immersiveengineering.common.util.FluidPotion;
import net.minecraft.init.Items;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionHelper;
import net.minecraftforge.fluids.FluidStack;

/**
 * Allows the Mixer to brew potions, using the same rules as the Brewing Stand
 * 
 * @author BluSunrize - 22.02.2017
 */
public class MixerRecipePotion extends MixerRecipe
{
	private static final int AWKWARD = 16;
	private static final int VOLUME = 1000;
	private static final int ENERGY = 6400;

	public MixerRecipePotion()
	{
		super(FluidPotion.getFluidForPotion(AWKWARD, VOLUME), FluidPotion.getFluidForPotion(0, VOLUME), new Object[]{Items.nether_wart}, ENERGY);
	}

	@Override
	public MixerRecipe getMatch(FluidStack fluid, ItemStack... components)
	{
		int input = FluidPotion.getPotionMeta(fluid);
		if(input<0 || fluid.amount<VOLUME || (input==0&&fluid.tag!=null))
			return null;
		for(ItemStack reagent : components)
		{
			MixerRecipe recipe = getRecipe(input, reagent);
			if(recipe!=null)
				return recipe;
		}
		return null;
	}

	private static MixerRecipe getRecipe(int input, ItemStack reagent)
	{
		int output = brew(input, reagent);
		if(output==input)
			return null;
		return new MixerRecipe(FluidPotion.getFluidForPotion(output, VOLUME), FluidPotion.getFluidForPotion(input, VOLUME), new Object[]{ApiUtils.copyStackWithAmount(reagent, 1)}, ENERGY);
	}

	/**
	 * @return the metadata of the resulting potion, the input if the reagent has no use
	 */
	static int brew(int input, ItemStack reagent)
	{
		if(reagent==null || !reagent.getItem().isPotionIngredient(reagent))
			return input;
		int output = PotionHelper.applyIngredient(input, reagent.getItem().getPotionEffect(reagent));
		if(output==input || output==0)
			return input;
		List inEffects = Items.potionitem.getEffects(input);
		List outEffects = Items.potionitem.getEffects(output);
		boolean hasEffect = outEffects!=null && !outEffects.isEmpty();
		//Mundane, thick and similar potions are useless, so ingredients aren't wasted on them
		if(!hasEffect)
			return input==0 && output==AWKWARD?output: input;
		if(!outEffects.equals(inEffects) || (!ItemPotion.isSplash(input)&&ItemPotion.isSplash(output)))
			return output;
		return input;
	}

	@Override
	public List<MixerRecipe> getDisplayRecipes()
	{
		ItemStack[] reagents = {new ItemStack(Items.nether_wart), new ItemStack(Items.sugar), new ItemStack(Items.ghast_tear), new ItemStack(Items.spider_eye), new ItemStack(Items.fermented_spider_eye), new ItemStack(Items.speckled_melon), new ItemStack(Items.magma_cream), new ItemStack(Items.blaze_powder), new ItemStack(Items.golden_carrot), new ItemStack(Items.fish, 1, 3), new ItemStack(Items.redstone), new ItemStack(Items.glowstone_dust), new ItemStack(Items.gunpowder)};
		List<MixerRecipe> list = new ArrayList<MixerRecipe>();
		HashSet<Integer> known = new HashSet<Integer>();
		LinkedList<Integer> queue = new LinkedList<Integer>();
		known.add(0);
		queue.add(0);
		while(!queue.isEmpty())
		{
			int input = queue.removeFirst();
			for(ItemStack reagent : reagents)
			{
				MixerRecipe recipe = getRecipe(input, reagent);
				if(recipe==null)
					continue;
				list.add(recipe);
				int output = FluidPotion.getPotionMeta(recipe.fluidOutput);
				if(known.add(output))
					queue.add(output);
			}
		}
		return list;
	}
}

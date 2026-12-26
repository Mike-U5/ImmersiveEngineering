package blusunrize.immersiveengineering.api.crafting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import blusunrize.immersiveengineering.api.ApiUtils;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/**
 * @author BluSunrize - 20.02.2016
 * <br>
 * The recipe for the Mixer
 */
public class MixerRecipe
{
	public static double energyModifier = 1;
	public static double timeModifier = 1;

	/** ItemStacks or Lists of ItemStacks, as returned by {@link ApiUtils#convertToValidRecipeInput(Object)} */
	public final Object[] itemInputs;
	public final FluidStack fluidInput;
	public final FluidStack fluidOutput;
	/** Total energy, in RF */
	public final int energy;
	/** Duration in ticks */
	public final int time;

	/**
	 * @param itemInputs ItemStacks, Items, Blocks or OreDictionary names. The size of ItemStacks is respected
	 * @param energy total RF used. The recipe takes one tick per mB of output
	 */
	public MixerRecipe(FluidStack fluidOutput, FluidStack fluidInput, Object[] itemInputs, int energy)
	{
		this.fluidOutput = fluidOutput;
		this.fluidInput = fluidInput;
		this.itemInputs = new Object[itemInputs==null?0:itemInputs.length];
		for(int i=0; i<this.itemInputs.length; i++)
			this.itemInputs[i] = ApiUtils.convertToValidRecipeInput(itemInputs[i]);
		this.energy = (int)Math.floor(energy*energyModifier);
		this.time = Math.max(1, (int)Math.floor(fluidOutput.amount*timeModifier));
	}

	public static ArrayList<MixerRecipe> recipeList = new ArrayList<MixerRecipe>();
	/**
	 * @return the added recipe, or null if one of the inputs is an OreDictionary name without any items
	 */
	public static MixerRecipe addRecipe(FluidStack fluidOutput, FluidStack fluidInput, Object[] itemInputs, int energy)
	{
		MixerRecipe recipe = new MixerRecipe(fluidOutput, fluidInput, itemInputs, energy);
		if(!recipe.isValid())
			return null;
		recipeList.add(recipe);
		return recipe;
	}
	public boolean isValid()
	{
		for(Object o : itemInputs)
			if(o==null)
				return false;
		return true;
	}

	public static MixerRecipe findRecipe(FluidStack fluid, ItemStack... components)
	{
		if(fluid!=null)
			for(MixerRecipe recipe : recipeList)
			{
				MixerRecipe match = recipe.getMatch(fluid, components);
				if(match!=null)
					return match;
			}
		return null;
	}
	public static List<MixerRecipe> removeRecipes(FluidStack output)
	{
		List<MixerRecipe> list = new ArrayList<MixerRecipe>();
		Iterator<MixerRecipe> it = recipeList.iterator();
		while(it.hasNext())
		{
			MixerRecipe recipe = it.next();
			if(recipe.fluidOutput.isFluidEqual(output))
			{
				list.add(recipe);
				it.remove();
			}
		}
		return list;
	}

	/**
	 * @return the recipe to perform with the given fluid and items, null if they don't match.
	 * Usually the recipe itself, but can be overridden to create recipes dynamically
	 */
	public MixerRecipe getMatch(FluidStack fluid, ItemStack... components)
	{
		return fluid.containsFluid(this.fluidInput) && getItemUsage(components)!=null?this: null;
	}

	/**
	 * @return recipes to be shown in NEI
	 */
	public List<MixerRecipe> getDisplayRecipes()
	{
		List<MixerRecipe> list = new ArrayList<MixerRecipe>();
		list.add(this);
		return list;
	}

	/**
	 * @return the amount of items that will be taken from each of the given stacks, null if they are not sufficient
	 */
	public int[] getItemUsage(ItemStack... components)
	{
		int[] usage = new int[components.length];
		for(Object input : itemInputs)
		{
			int required = input instanceof ItemStack?((ItemStack)input).stackSize: 1;
			for(int i=0; i<components.length && required>0; i++)
				if(components[i]!=null && components[i].stackSize>usage[i] && ApiUtils.stackMatchesObject(components[i], input))
				{
					int taken = Math.min(required, components[i].stackSize-usage[i]);
					usage[i] += taken;
					required -= taken;
				}
			if(required>0)
				return null;
		}
		return usage;
	}
}

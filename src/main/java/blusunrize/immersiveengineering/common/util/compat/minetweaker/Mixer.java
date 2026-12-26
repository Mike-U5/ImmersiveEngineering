package blusunrize.immersiveengineering.common.util.compat.minetweaker;

import java.util.List;

import blusunrize.immersiveengineering.api.crafting.MixerRecipe;
import minetweaker.IUndoableAction;
import minetweaker.MineTweakerAPI;
import minetweaker.api.item.IIngredient;
import minetweaker.api.liquid.ILiquidStack;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenClass("mods.immersiveengineering.Mixer")
public class Mixer
{
	@ZenMethod
	public static void addRecipe(ILiquidStack output, ILiquidStack fluidInput, IIngredient[] itemInputs, int energy)
	{
		if(output==null || fluidInput==null || itemInputs==null)
			return;
		Object[] inputs = MTHelper.toObjects(itemInputs);
		for(int i=0; i<inputs.length; i++)
		{
			if(inputs[i]==null)
			{
				MineTweakerAPI.logError("Invalid item input for Mixer recipe: "+itemInputs[i]);
				return;
			}
			if(inputs[i] instanceof ItemStack && itemInputs[i].getAmount()>0)
			{
				inputs[i] = ((ItemStack)inputs[i]).copy();
				((ItemStack)inputs[i]).stackSize = itemInputs[i].getAmount();
			}
		}
		MixerRecipe recipe = new MixerRecipe(MTHelper.toFluidStack(output), MTHelper.toFluidStack(fluidInput), inputs, energy);
		if(recipe.isValid())
			MineTweakerAPI.apply(new Add(recipe));
		else
			MineTweakerAPI.logError("Mixer recipe uses an ore dictionary entry without items");
	}

	private static class Add implements IUndoableAction
	{
		private final MixerRecipe recipe;
		public Add(MixerRecipe recipe)
		{
			this.recipe = recipe;
		}
		@Override
		public void apply()
		{
			//Added before the potions, which would otherwise take precedence
			MixerRecipe.recipeList.add(0, recipe);
		}
		@Override
		public boolean canUndo()
		{
			return true;
		}
		@Override
		public void undo()
		{
			MixerRecipe.recipeList.remove(recipe);
		}
		@Override
		public String describe()
		{
			return "Adding Mixer Recipe for " + recipe.fluidOutput.getLocalizedName();
		}
		@Override
		public String describeUndo()
		{
			return "Removing Mixer Recipe for " + recipe.fluidOutput.getLocalizedName();
		}
		@Override
		public Object getOverrideKey()
		{
			return null;
		}
	}

	@ZenMethod
	public static void removeRecipe(ILiquidStack output)
	{
		if(output!=null)
			MineTweakerAPI.apply(new Remove(MTHelper.toFluidStack(output)));
	}
	private static class Remove implements IUndoableAction
	{
		private final FluidStack output;
		List<MixerRecipe> removedRecipes;
		public Remove(FluidStack output)
		{
			this.output = output;
		}
		@Override
		public void apply()
		{
			removedRecipes = MixerRecipe.removeRecipes(output);
		}
		@Override
		public void undo()
		{
			if(removedRecipes!=null)
				MixerRecipe.recipeList.addAll(0, removedRecipes);
		}
		@Override
		public String describe()
		{
			return "Removing Mixer Recipes for " + output.getLocalizedName();
		}
		@Override
		public String describeUndo()
		{
			return "Re-Adding Mixer Recipes for " + output.getLocalizedName();
		}
		@Override
		public Object getOverrideKey()
		{
			return null;
		}
		@Override
		public boolean canUndo()
		{
			return true;
		}
	}
}

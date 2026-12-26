package blusunrize.immersiveengineering.client.nei;

import static codechicken.lib.gui.GuiDraw.changeTexture;
import static codechicken.lib.gui.GuiDraw.drawTexturedModalRect;
import static codechicken.lib.gui.GuiDraw.getMousePosition;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import org.lwjgl.opengl.GL11;

import blusunrize.immersiveengineering.api.crafting.MixerRecipe;
import blusunrize.immersiveengineering.client.ClientUtils;
import blusunrize.immersiveengineering.common.util.Utils;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;

public class NEIMixerHandler extends TemplateRecipeHandler
{
	private static final Rectangle INPUT = new Rectangle(15,8, 18,47);
	private static final Rectangle OUTPUT = new Rectangle(130,8, 18,47);

	public class CachedMixerRecipe extends CachedRecipe
	{
		final ArrayList<PositionedStack> inputs = new ArrayList<PositionedStack>();
		final FluidStack fluidInput;
		final FluidStack fluidOutput;
		final int energy;
		public CachedMixerRecipe(MixerRecipe recipe)
		{
			for(int i=0; i<recipe.itemInputs.length; i++)
				inputs.add(new PositionedStack(recipe.itemInputs[i], 46+i%2*20, 8+i/2*20));
			fluidInput = recipe.fluidInput;
			fluidOutput = recipe.fluidOutput;
			energy = recipe.energy;
		}
		@Override
		public List<PositionedStack> getIngredients()
		{
			return getCycledIngredients(cycleticks/20, inputs);
		}
		@Override
		public PositionedStack getResult()
		{
			return null;
		}
	}

	private static List<MixerRecipe> getAllRecipes()
	{
		List<MixerRecipe> list = new ArrayList<MixerRecipe>();
		for(MixerRecipe recipe : MixerRecipe.recipeList)
			list.addAll(recipe.getDisplayRecipes());
		return list;
	}

	@Override
	public void loadTransferRects()
	{
		transferRects.add(new RecipeTransferRect(new Rectangle(94,22, 24,18), "ieMixer"));
	}
	@Override
	public void loadCraftingRecipes(String outputId, Object... results)
	{
		if(outputId.equals(getOverlayIdentifier()))
		{
			for(MixerRecipe recipe : getAllRecipes())
				this.arecipes.add(new CachedMixerRecipe(recipe));
			return;
		}
		if(outputId.equals("liquid") && results!=null && results.length>0 && results[0] instanceof FluidStack)
			addRecipesFor((FluidStack)results[0]);
		super.loadCraftingRecipes(outputId, results);
	}
	@Override
	public void loadCraftingRecipes(ItemStack result)
	{
		addRecipesFor(FluidContainerRegistry.getFluidForFilledItem(result));
	}
	private void addRecipesFor(FluidStack output)
	{
		if(output!=null)
			for(MixerRecipe recipe : getAllRecipes())
				if(recipe.fluidOutput.isFluidEqual(output))
					this.arecipes.add(new CachedMixerRecipe(recipe));
	}
	@Override
	public void loadUsageRecipes(String inputId, Object... ingredients)
	{
		if(inputId.equals("liquid") && ingredients!=null && ingredients.length>0 && ingredients[0] instanceof FluidStack)
			for(MixerRecipe recipe : getAllRecipes())
				if(recipe.fluidInput.isFluidEqual((FluidStack)ingredients[0]))
					this.arecipes.add(new CachedMixerRecipe(recipe));
		super.loadUsageRecipes(inputId, ingredients);
	}
	@Override
	public void loadUsageRecipes(ItemStack ingredient)
	{
		if(ingredient==null)
			return;
		FluidStack fs = FluidContainerRegistry.getFluidForFilledItem(ingredient);
		for(MixerRecipe recipe : getAllRecipes())
		{
			boolean matches = recipe.fluidInput.isFluidEqual(fs);
			for(Object input : recipe.itemInputs)
				matches |= Utils.stackMatchesObject(ingredient, input);
			if(matches)
				this.arecipes.add(new CachedMixerRecipe(recipe));
		}
	}

	@Override
	public String getRecipeName()
	{
		return StatCollector.translateToLocal("tile.ImmersiveEngineering.metalMultiblock.mixer.name");
	}
	@Override
	public String getGuiTexture()
	{
		return "immersiveengineering:textures/gui/fluidProducer.png";
	}
	@Override
	public String getOverlayIdentifier()
	{
		return "ieMixer";
	}
	@Override
	public int recipiesPerPage()
	{
		return 2;
	}

	@Override
	public void drawBackground(int recipe)
	{
		GL11.glPushMatrix();
		GL11.glColor4f(1, 1, 1, 1);
		CachedMixerRecipe r = (CachedMixerRecipe)this.arecipes.get(recipe%arecipes.size());
		for(PositionedStack stack : r.inputs)
			ClientUtils.drawSlot(stack.relx,stack.rely, 16,16);
		drawTank(INPUT, r.fluidInput);
		drawTank(OUTPUT, r.fluidOutput);

		int timer = 60;
		GL11.glColor4f(1, 1, 1, 1);
		changeTexture("textures/gui/container/furnace.png");
		drawTexturedModalRect(96,23, 82,35, 20,16);
		drawTexturedModalRect(96,23, 179,14, (int)((cycleticks%timer)/(float)timer*20),16);
		String s = r.energy+" RF";
		ClientUtils.font().drawString(s, 106-ClientUtils.font().getStringWidth(s)/2, 45, 0x777777, false);
		GL11.glPopMatrix();
	}
	private void drawTank(Rectangle rect, FluidStack fluid)
	{
		ClientUtils.drawSlot(rect.x+1,rect.y+15, rect.width,rect.height);
		ClientUtils.drawRepeatedFluidIcon(fluid, rect.x,rect.y, rect.width,rect.height);
	}

	private FluidStack getFluidAtMouse(GuiRecipe gui, int recipe)
	{
		Point mouse = getMousePosition();
		Point offset = gui.getRecipePosition(recipe);
		Point relMouse = new Point(mouse.x-(gui.width-176)/2-offset.x, mouse.y-(gui.height-166)/2-offset.y);
		CachedMixerRecipe r = (CachedMixerRecipe)this.arecipes.get(recipe%arecipes.size());
		return INPUT.contains(relMouse)?r.fluidInput: OUTPUT.contains(relMouse)?r.fluidOutput: null;
	}
	@Override
	public boolean keyTyped(GuiRecipe gui, char keyChar, int keyCode, int recipe)
	{
		FluidStack fluid = getFluidAtMouse(gui, recipe);
		if(fluid!=null)
		{
			if(keyCode==NEIClientConfig.getKeyBinding("gui.recipe") && GuiCraftingRecipe.openRecipeGui("liquid", new Object[]{fluid}))
				return true;
			if(keyCode==NEIClientConfig.getKeyBinding("gui.usage") && GuiUsageRecipe.openRecipeGui("liquid", new Object[]{fluid}))
				return true;
		}
		return super.keyTyped(gui, keyChar, keyCode, recipe);
	}
	@Override
	public boolean mouseClicked(GuiRecipe gui, int button, int recipe)
	{
		FluidStack fluid = getFluidAtMouse(gui, recipe);
		if(fluid!=null)
		{
			if(button==0 && GuiCraftingRecipe.openRecipeGui("liquid", new Object[]{fluid}))
				return true;
			if(button==1 && GuiUsageRecipe.openRecipeGui("liquid", new Object[]{fluid}))
				return true;
		}
		return super.mouseClicked(gui, button, recipe);
	}
	@Override
	public List<String> handleItemTooltip(GuiRecipe gui, ItemStack stack, List<String> currenttip, int recipe)
	{
		FluidStack fluid = getFluidAtMouse(gui, recipe);
		if(fluid!=null)
		{
			currenttip.add(fluid.getLocalizedName());
			currenttip.add(EnumChatFormatting.GRAY.toString()+fluid.amount+" mB");
		}
		return currenttip;
	}
}

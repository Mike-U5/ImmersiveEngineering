package blusunrize.immersiveengineering.client.nei;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import blusunrize.immersiveengineering.client.ClientUtils;
import codechicken.nei.guihook.IContainerInputHandler;
import codechicken.nei.guihook.IContainerTooltipHandler;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

/**
 * Shows all recipes of a machine when its name at the top of the recipe GUI is clicked, like JEI does
 */
public class NEIRecipeTitleHandler implements IContainerInputHandler, IContainerTooltipHandler
{
	private static final int GUI_WIDTH = 176;
	private static final int GUI_HEIGHT = 166;
	/** Half of the space between the buttons next to the name */
	private static final int MAX_HALF_WIDTH = 56;

	/** Only IE's own recipes are handled, other mods might not support being opened like this */
	private final Set<String> identifiers = new HashSet<String>();

	public void addHandler(TemplateRecipeHandler handler)
	{
		identifiers.add(handler.getOverlayIdentifier());
	}

	/**
	 * @return the handler whose name is at the given position, or null
	 */
	private TemplateRecipeHandler getHandlerAt(GuiContainer gui, int mx, int my)
	{
		if(!(gui instanceof GuiRecipe))
			return null;
		List<? extends IRecipeHandler> handlers = ((GuiRecipe)gui).getCurrentRecipeHandlers();
		int type = ((GuiRecipe)gui).recipetype;
		if(type<0 || type>=handlers.size() || !(handlers.get(type) instanceof TemplateRecipeHandler))
			return null;
		TemplateRecipeHandler handler = (TemplateRecipeHandler)handlers.get(type);
		if(!identifiers.contains(handler.getOverlayIdentifier()))
			return null;
		int halfWidth = Math.min(MAX_HALF_WIDTH, ClientUtils.font().getStringWidth(handler.getRecipeName())/2+1);
		int x = mx-(gui.width-GUI_WIDTH)/2-GUI_WIDTH/2;
		int y = my-(gui.height-GUI_HEIGHT)/2;
		return Math.abs(x)<=halfWidth && y>=3 && y<15?handler: null;
	}

	@Override
	public boolean mouseClicked(GuiContainer gui, int mx, int my, int button)
	{
		TemplateRecipeHandler handler = button==0?getHandlerAt(gui, mx, my): null;
		if(handler==null || !GuiCraftingRecipe.openRecipeGui(handler.getOverlayIdentifier()))
			return false;
		//The Arc Furnace has several categories that are opened together, so the clicked one has to be selected
		if(Minecraft.getMinecraft().currentScreen instanceof GuiRecipe)
		{
			GuiRecipe opened = (GuiRecipe)Minecraft.getMinecraft().currentScreen;
			List<? extends IRecipeHandler> handlers = opened.getCurrentRecipeHandlers();
			for(int i=0; i<handlers.size(); i++)
				if(handlers.get(i).getRecipeName().equals(handler.getRecipeName()))
				{
					opened.recipetype = i;
					opened.refreshPage();
					break;
				}
		}
		return true;
	}

	@Override
	public List<String> handleTooltip(GuiContainer gui, int mx, int my, List<String> currenttip)
	{
		if(getHandlerAt(gui, mx, my)!=null)
			currenttip.add(StatCollector.translateToLocal("gui.ImmersiveEngineering.nei.showAll"));
		return currenttip;
	}

	@Override
	public List<String> handleItemDisplayName(GuiContainer gui, ItemStack stack, List<String> currenttip)
	{
		return currenttip;
	}
	@Override
	public List<String> handleItemTooltip(GuiContainer gui, ItemStack stack, int mx, int my, List<String> currenttip)
	{
		return currenttip;
	}
	@Override
	public boolean keyTyped(GuiContainer gui, char keyChar, int keyCode)
	{
		return false;
	}
	@Override
	public void onKeyTyped(GuiContainer gui, char keyChar, int keyCode)
	{
	}
	@Override
	public boolean lastKeyTyped(GuiContainer gui, char keyChar, int keyCode)
	{
		return false;
	}
	@Override
	public void onMouseClicked(GuiContainer gui, int mx, int my, int button)
	{
	}
	@Override
	public void onMouseUp(GuiContainer gui, int mx, int my, int button)
	{
	}
	@Override
	public boolean mouseScrolled(GuiContainer gui, int mx, int my, int scrolled)
	{
		return false;
	}
	@Override
	public void onMouseScrolled(GuiContainer gui, int mx, int my, int scrolled)
	{
	}
	@Override
	public void onMouseDragged(GuiContainer gui, int mx, int my, int button, long heldTime)
	{
	}
}

package blusunrize.immersiveengineering.common.util;

import java.util.List;

import blusunrize.immersiveengineering.common.IEContent;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionHelper;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/**
 * A fluid version of potions. The type of the potion is the metadata of the vanilla item, stored in the FluidStack's tag
 * 
 * @author BluSunrize - 22.02.2017
 */
public class FluidPotion extends Fluid
{
	private static final String KEY = "Potion";
	/** A bucket of potion fills three bottles, like brewing it would */
	public static final int BOTTLE_VOLUME = 333;

	public FluidPotion(String fluidName)
	{
		super(fluidName);
	}

	/**
	 * @return the fluid for the given metadata of a potion item, water for 0
	 */
	public static FluidStack getFluidForPotion(int potionMeta, int amount)
	{
		if(potionMeta==0)
			return new FluidStack(FluidRegistry.WATER, amount);
		FluidStack stack = new FluidStack(IEContent.fluidPotion, amount);
		stack.tag = new NBTTagCompound();
		stack.tag.setInteger(KEY, potionMeta);
		return stack;
	}
	/**
	 * @return the metadata of the potion item, 0 for water, -1 if the fluid is not a potion
	 */
	public static int getPotionMeta(FluidStack stack)
	{
		if(stack==null)
			return -1;
		if(stack.getFluid()==FluidRegistry.WATER)
			return 0;
		return stack.getFluid()==IEContent.fluidPotion && stack.tag!=null && stack.tag.hasKey(KEY)?stack.tag.getInteger(KEY): -1;
	}
	/**
	 * @return the filled bottle, null if the item is no bottle or the fluid is not a sufficient amount of potion
	 */
	public static ItemStack fillBottle(ItemStack bottle, FluidStack fluid)
	{
		int meta = getPotionMeta(fluid);
		if(meta<=0 || fluid.amount<BOTTLE_VOLUME || bottle==null || bottle.getItem()!=Items.glass_bottle)
			return null;
		return new ItemStack(Items.potionitem, 1, meta);
	}

	@Override
	public String getLocalizedName(FluidStack stack)
	{
		int meta = getPotionMeta(stack);
		return meta>0?new ItemStack(Items.potionitem, 1, meta).getDisplayName(): super.getLocalizedName(stack);
	}
	@Override
	public int getColor(FluidStack stack)
	{
		int meta = getPotionMeta(stack);
		if(meta<=0)
			return super.getColor(stack);
		List effects = Items.potionitem.getEffects(meta);
		//Awkward potions have no effect and would otherwise look like water
		return effects==null||effects.isEmpty()?0x385dc6: PotionHelper.calcPotionLiquidColor(effects);
	}
}

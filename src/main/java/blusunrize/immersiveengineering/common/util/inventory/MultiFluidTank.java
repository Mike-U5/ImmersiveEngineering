package blusunrize.immersiveengineering.common.util.inventory;

import java.util.ArrayList;
import java.util.Iterator;

import blusunrize.immersiveengineering.common.util.Utils;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidTank;

/**
 * A tank that holds several fluids, which share its capacity
 * 
 * @author BluSunrize - 20.02.2017
 */
public class MultiFluidTank implements IFluidTank
{
	public ArrayList<FluidStack> fluids = new ArrayList<FluidStack>();
	private final int capacity;

	public MultiFluidTank(int capacity)
	{
		this.capacity = capacity;
	}

	public MultiFluidTank readFromNBT(NBTTagCompound nbt)
	{
		fluids.clear();
		NBTTagList tagList = nbt.getTagList("fluids", 10);
		for(int i=0; i<tagList.tagCount(); i++)
		{
			FluidStack fs = FluidStack.loadFluidStackFromNBT(tagList.getCompoundTagAt(i));
			if(fs!=null)
				this.fluids.add(fs);
		}
		return this;
	}
	public NBTTagCompound writeToNBT(NBTTagCompound nbt)
	{
		NBTTagList tagList = new NBTTagList();
		for(FluidStack fs : this.fluids)
			tagList.appendTag(fs.writeToNBT(new NBTTagCompound()));
		nbt.setTag("fluids", tagList);
		return nbt;
	}

	public int getFluidTypes()
	{
		return fluids.size();
	}

	/**
	 * @return the last fluid, which is the one at the bottom of the tank
	 */
	@Override
	public FluidStack getFluid()
	{
		return fluids.isEmpty()?null: fluids.get(fluids.size()-1);
	}
	@Override
	public int getFluidAmount()
	{
		int sum = 0;
		for(FluidStack fs : fluids)
			sum += fs.amount;
		return sum;
	}
	@Override
	public int getCapacity()
	{
		return this.capacity;
	}
	@Override
	public FluidTankInfo getInfo()
	{
		return getInfo(getFluid());
	}
	private FluidTankInfo getInfo(FluidStack fs)
	{
		return new FluidTankInfo(fs==null?null:fs.copy(), this.capacity-getFluidAmount()+(fs==null?0:fs.amount));
	}
	public FluidTankInfo[] getAllInfo()
	{
		if(fluids.isEmpty())
			return new FluidTankInfo[]{getInfo(null)};
		FluidTankInfo[] info = new FluidTankInfo[fluids.size()];
		for(int i=0; i<info.length; i++)
			info[i] = getInfo(fluids.get(fluids.size()-1-i));
		return info;
	}

	@Override
	public int fill(FluidStack resource, boolean doFill)
	{
		if(resource==null)
			return 0;
		int toFill = Math.min(resource.amount, this.capacity-getFluidAmount());
		if(toFill<=0)
			return 0;
		if(doFill)
		{
			//The pressure has to be removed first, or the fluid wouldn't be recognised as the one already in the tank
			FluidStack added = Utils.copyFluidStackWithAmount(resource, toFill, true);
			for(FluidStack fs : this.fluids)
				if(fs.isFluidEqual(added))
				{
					fs.amount += toFill;
					return toFill;
				}
			this.fluids.add(added);
		}
		return toFill;
	}

	public FluidStack drain(FluidStack resource, boolean doDrain)
	{
		if(resource==null)
			return null;
		Iterator<FluidStack> it = this.fluids.iterator();
		while(it.hasNext())
		{
			FluidStack fs = it.next();
			if(fs.isFluidEqual(resource))
			{
				FluidStack drained = new FluidStack(fs, Math.min(resource.amount, fs.amount));
				if(doDrain)
				{
					fs.amount -= drained.amount;
					if(fs.amount<=0)
						it.remove();
				}
				return drained;
			}
		}
		return null;
	}
	@Override
	public FluidStack drain(int maxDrain, boolean doDrain)
	{
		FluidStack fs = getFluid();
		return fs==null?null: drain(new FluidStack(fs, maxDrain), doDrain);
	}
}

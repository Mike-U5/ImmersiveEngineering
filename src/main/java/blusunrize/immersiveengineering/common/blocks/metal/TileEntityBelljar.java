package blusunrize.immersiveengineering.common.blocks.metal;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.api.tool.BelljarHandler;
import blusunrize.immersiveengineering.api.tool.BelljarHandler.IPlantHandler;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.TileEntityIEBase;
import blusunrize.immersiveengineering.common.util.Utils;
import cofh.api.energy.EnergyStorage;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.oredict.OreDictionary;

public class TileEntityBelljar extends TileEntityIEBase implements IEnergyReceiver, ISidedInventory, IFluidHandler
{
	public static final int SLOT_SOIL = 0;
	public static final int SLOT_SEED = 1;
	private static final int[] OUTPUT_SLOTS = {2,3,4,5};
	public static final int SLOT_FERTILIZER = 6;
	private static final int[] BACK_SLOTS = {2,3,4,5,SLOT_FERTILIZER};
	private static final int[] FERTILIZER_SLOTS = {SLOT_FERTILIZER};
	/** Growth is only synced in steps, to not send a packet every tick */
	private static final int GROWTH_SYNC_STEPS = 32;

	public int facing = 2;
	public boolean dummy = false;
	private ItemStack[] inventory = new ItemStack[7];
	public EnergyStorage energyStorage = new EnergyStorage(16000, Math.max(256, Config.getInt("belljar_consumption")));
	public FluidTank tank = new FluidTank(4000);
	/** Remaining ticks of growth before water is taken from the tank again */
	public int waterTime = 0;
	/** Remaining ticks of growth that are sped up by fertilizer */
	public int fertilizerTime = 0;
	public float growth = 0;

	private IPlantHandler curPlantHandler;
	private boolean powered = false;
	private int lastSyncedGrowth = 0;

	@Override
	public void updateEntity()
	{
		if(dummy)
			return;
		if(worldObj.isRemote)
		{
			if(powered && worldObj.rand.nextInt(8)==0)
				ImmersiveEngineering.proxy.spawnRedstoneFX(worldObj, xCoord+.5,yCoord+1.6875,zCoord+.5, .25,.25,.25, 1f, .55f,.1f,.1f);
			return;
		}

		boolean hasPower = energyStorage.getEnergyStored()>0;
		if(hasPower!=powered)
		{
			powered = hasPower;
			worldObj.addBlockEvent(xCoord,yCoord,zCoord, getBlockType(), 2, powered?1:0);
		}

		float oldGrowth = growth;
		updateGrowth();
		if(growth!=oldGrowth)
			this.markDirty();
		int syncGrowth = (int)(growth*GROWTH_SYNC_STEPS);
		if(syncGrowth!=lastSyncedGrowth)
		{
			lastSyncedGrowth = syncGrowth;
			worldObj.addBlockEvent(xCoord,yCoord,zCoord, getBlockType(), 1, syncGrowth);
		}

		if(worldObj.getTotalWorldTime()%8==0)
			ejectOutputs();
	}

	private void updateGrowth()
	{
		ItemStack seed = inventory[SLOT_SEED];
		ItemStack soil = inventory[SLOT_SOIL];
		IPlantHandler handler = getCurrentPlantHandler();
		int consumption = Config.getInt("belljar_consumption");
		if(handler==null || !handler.isCorrectSoil(seed, soil) || energyStorage.extractEnergy(consumption, true)!=consumption || !hasWater())
		{
			growth = 0;
			return;
		}
		energyStorage.extractEnergy(consumption, false);
		if(growth<1)
		{
			float step = handler.getGrowthStep(seed, soil, growth, this)*IPlantHandler.DEFAULT_GROWTH_TIME/Math.max(1, Config.getInt("belljar_growthTime"));
			if(useFertilizer())
				step *= Config.getDouble("belljar_fertilizerModifier");
			growth = Math.min(1, growth+step);
		}
		else if(storeOutputs(handler.getOutput(seed, soil, this)))
			growth = handler.resetGrowth(seed, soil, growth, this);
		else
			return;
		//No water is used while the output is blocked
		waterTime--;
		this.markDirty();
	}

	/**
	 * Waters the plant from the tank if the previous water has been used up
	 * @return false if there is no water left
	 */
	private boolean hasWater()
	{
		if(waterTime>0)
			return true;
		int amount = Math.min(tank.getCapacity(), Config.getInt("belljar_fluid"));
		if(tank.getFluidAmount()<amount)
			return false;
		tank.drain(amount, true);
		waterTime = getMaxWaterTime();
		return true;
	}
	/**
	 * Uses up one tick of fertilizer, taking a new item when the previous one is used up
	 */
	private boolean useFertilizer()
	{
		if(fertilizerTime<=0)
		{
			if(!BelljarHandler.isFertilizer(inventory[SLOT_FERTILIZER]))
				return false;
			decrStackSize(SLOT_FERTILIZER, 1);
			fertilizerTime = getMaxFertilizerTime();
		}
		fertilizerTime--;
		return true;
	}
	public static int getMaxFertilizerTime()
	{
		return Math.max(1, Config.getInt("belljar_fertilizerTime"));
	}
	public static int getMaxWaterTime()
	{
		return Math.max(1, Config.getInt("belljar_waterTime"));
	}

	/**
	 * Stores either all outputs or none of them
	 */
	private boolean storeOutputs(ItemStack[] outputs)
	{
		ItemStack[] result = new ItemStack[inventory.length];
		for(int slot : OUTPUT_SLOTS)
			result[slot] = inventory[slot]==null?null: inventory[slot].copy();
		for(ItemStack output : outputs)
			if(output!=null)
			{
				ItemStack remaining = output.copy();
				for(int slot : OUTPUT_SLOTS)
					if(remaining.stackSize>0 && result[slot]!=null && OreDictionary.itemMatches(result[slot], remaining, true) && ItemStack.areItemStackTagsEqual(result[slot], remaining))
					{
						int moved = Math.min(remaining.stackSize, result[slot].getMaxStackSize()-result[slot].stackSize);
						if(moved>0)
						{
							result[slot].stackSize += moved;
							remaining.stackSize -= moved;
						}
					}
				for(int slot : OUTPUT_SLOTS)
					if(remaining.stackSize>0 && result[slot]==null)
						result[slot] = remaining.splitStack(Math.min(remaining.stackSize, remaining.getMaxStackSize()));
				if(remaining.stackSize>0)
					return false;
			}
		for(int slot : OUTPUT_SLOTS)
			inventory[slot] = result[slot];
		this.markDirty();
		return true;
	}

	private void ejectOutputs()
	{
		ForgeDirection back = ForgeDirection.getOrientation(facing).getOpposite();
		int x = xCoord+back.offsetX;
		int z = zCoord+back.offsetZ;
		if(!worldObj.blockExists(x,yCoord,z))
			return;
		TileEntity target = worldObj.getTileEntity(x,yCoord,z);
		if(!(target instanceof IInventory))
			return;
		boolean changed = false;
		for(int slot : OUTPUT_SLOTS)
			if(inventory[slot]!=null)
			{
				int out = Math.min(inventory[slot].stackSize, 16);
				ItemStack remaining = Utils.insertStackIntoInventory((IInventory)target, Utils.copyStackWithAmount(inventory[slot], out), facing);
				if(remaining!=null)
					out -= remaining.stackSize;
				if(out>0)
				{
					changed = true;
					if((inventory[slot].stackSize -= out)<=0)
						inventory[slot] = null;
				}
			}
		if(changed)
		{
			this.markDirty();
			target.markDirty();
		}
	}

	public IPlantHandler getCurrentPlantHandler()
	{
		if(inventory[SLOT_SEED]==null)
			return null;
		if(curPlantHandler==null || !curPlantHandler.isValid(inventory[SLOT_SEED]))
			curPlantHandler = BelljarHandler.getHandler(inventory[SLOT_SEED]);
		return curPlantHandler;
	}

	/**
	 * @return the lower half of the block, or null if it is missing
	 */
	public TileEntityBelljar getMaster()
	{
		if(!dummy)
			return this;
		TileEntity te = worldObj.getTileEntity(xCoord,yCoord-1,zCoord);
		return te instanceof TileEntityBelljar && !((TileEntityBelljar)te).dummy?(TileEntityBelljar)te: null;
	}

	@Override
	public void readCustomNBT(NBTTagCompound nbt, boolean descPacket)
	{
		facing = nbt.getInteger("facing");
		dummy = nbt.getBoolean("dummy");
		inventory = Utils.readInventory(nbt.getTagList("inventory",10), 7);
		energyStorage.readFromNBT(nbt);
		//An empty tank would not overwrite the previous fluid
		tank.setFluid(null);
		tank.readFromNBT(nbt.getCompoundTag("tank"));
		waterTime = nbt.getInteger("waterTime");
		fertilizerTime = nbt.getInteger("fertilizerTime");
		growth = nbt.getFloat("growth");
		if(descPacket)
		{
			powered = energyStorage.getEnergyStored()>0;
			//Soil and facing are part of the static render
			if(worldObj!=null)
				worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
		}
	}
	@Override
	public void writeCustomNBT(NBTTagCompound nbt, boolean descPacket)
	{
		nbt.setInteger("facing", facing);
		nbt.setBoolean("dummy", dummy);
		nbt.setTag("inventory", Utils.writeInventory(inventory));
		energyStorage.writeToNBT(nbt);
		nbt.setTag("tank", tank.writeToNBT(new NBTTagCompound()));
		nbt.setInteger("waterTime", waterTime);
		nbt.setInteger("fertilizerTime", fertilizerTime);
		nbt.setFloat("growth", growth);
	}

	@Override
	public boolean receiveClientEvent(int id, int arg)
	{
		if(id==1)
		{
			if(worldObj.isRemote)
				growth = arg/(float)GROWTH_SYNC_STEPS;
			return true;
		}
		if(id==2)
		{
			if(worldObj.isRemote)
				powered = arg==1;
			return true;
		}
		return false;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getRenderBoundingBox()
	{
		return AxisAlignedBB.getBoundingBox(xCoord,yCoord,zCoord, xCoord+1,yCoord+2,zCoord+1);
	}

	//Energy is accepted through the top of the upper half
	@Override
	public boolean canConnectEnergy(ForgeDirection from)
	{
		return dummy && from==ForgeDirection.UP;
	}
	@Override
	public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate)
	{
		TileEntityBelljar master = canConnectEnergy(from)?getMaster(): null;
		if(master==null)
			return 0;
		int received = master.energyStorage.receiveEnergy(maxReceive, simulate);
		if(received>0 && !simulate)
			master.markDirty();
		return received;
	}
	@Override
	public int getEnergyStored(ForgeDirection from)
	{
		TileEntityBelljar master = getMaster();
		return master==null?0: master.energyStorage.getEnergyStored();
	}
	@Override
	public int getMaxEnergyStored(ForgeDirection from)
	{
		return energyStorage.getMaxEnergyStored();
	}

	//Water and fertilizer are accepted by the lower half, except from the left and right
	private boolean isInput(ForgeDirection from)
	{
		return !dummy && (from==ForgeDirection.UNKNOWN || from==ForgeDirection.DOWN || from.ordinal()==facing || from.ordinal()==ForgeDirection.OPPOSITES[facing]);
	}
	@Override
	public int fill(ForgeDirection from, FluidStack resource, boolean doFill)
	{
		if(resource==null || !canFill(from, resource.getFluid()))
			return 0;
		//Only the amount matters, so tags like the pressure of pipes are dropped
		int filled = tank.fill(new FluidStack(FluidRegistry.WATER, resource.amount), doFill);
		if(filled>0 && doFill)
			this.markDirty();
		return filled;
	}
	@Override
	public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain)
	{
		return null;
	}
	@Override
	public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain)
	{
		return null;
	}
	@Override
	public boolean canFill(ForgeDirection from, Fluid fluid)
	{
		return isInput(from) && fluid==FluidRegistry.WATER;
	}
	@Override
	public boolean canDrain(ForgeDirection from, Fluid fluid)
	{
		return false;
	}
	@Override
	public FluidTankInfo[] getTankInfo(ForgeDirection from)
	{
		return isInput(from)?new FluidTankInfo[]{tank.getInfo()}: new FluidTankInfo[0];
	}

	@Override
	public int getSizeInventory()
	{
		return dummy?0: inventory.length;
	}
	@Override
	public ItemStack getStackInSlot(int slot)
	{
		return slot>=0&&slot<inventory.length?inventory[slot]: null;
	}
	@Override
	public ItemStack decrStackSize(int slot, int amount)
	{
		ItemStack stack = getStackInSlot(slot);
		if(stack==null)
			return null;
		if(stack.stackSize<=amount)
			setInventorySlotContents(slot, null);
		else
		{
			stack = stack.splitStack(amount);
			this.markDirty();
		}
		return stack;
	}
	@Override
	public ItemStack getStackInSlotOnClosing(int slot)
	{
		return null;
	}
	@Override
	public void setInventorySlotContents(int slot, ItemStack stack)
	{
		if(slot<0 || slot>=inventory.length)
			return;
		inventory[slot] = stack;
		if(stack!=null && stack.stackSize>getInventoryStackLimit())
			stack.stackSize = getInventoryStackLimit();
		this.markDirty();
		//Soil and seed are visible in the world
		if(slot<=SLOT_SEED && worldObj!=null)
			worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
	}
	@Override
	public String getInventoryName()
	{
		return "IEBelljar";
	}
	@Override
	public boolean hasCustomInventoryName()
	{
		return false;
	}
	@Override
	public int getInventoryStackLimit()
	{
		return 64;
	}
	@Override
	public boolean isUseableByPlayer(EntityPlayer player)
	{
		return worldObj.getTileEntity(xCoord,yCoord,zCoord)==this && player.getDistanceSq(xCoord+.5,yCoord+.5,zCoord+.5)<=64;
	}
	@Override
	public void openInventory()
	{
	}
	@Override
	public void closeInventory()
	{
	}
	//Soil and seed have to be inserted by hand, only fertilizer and the products can be automated
	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack)
	{
		return !dummy && slot==SLOT_FERTILIZER && BelljarHandler.isFertilizer(stack);
	}
	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		if(!isInput(ForgeDirection.getOrientation(side)))
			return new int[0];
		return side==ForgeDirection.OPPOSITES[facing]?BACK_SLOTS: FERTILIZER_SLOTS;
	}
	@Override
	public boolean canInsertItem(int slot, ItemStack stack, int side)
	{
		return isItemValidForSlot(slot, stack) && isInput(ForgeDirection.getOrientation(side));
	}
	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side)
	{
		return !dummy && slot>SLOT_SEED && slot!=SLOT_FERTILIZER && side==ForgeDirection.OPPOSITES[facing];
	}
}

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
import net.minecraftforge.oredict.OreDictionary;

public class TileEntityBelljar extends TileEntityIEBase implements IEnergyReceiver, ISidedInventory
{
	public static final int SLOT_SOIL = 0;
	public static final int SLOT_SEED = 1;
	private static final int[] OUTPUT_SLOTS = {2,3,4,5};
	/** Growth is only synced in steps, to not send a packet every tick */
	private static final int GROWTH_SYNC_STEPS = 32;

	public int facing = 2;
	public boolean dummy = false;
	private ItemStack[] inventory = new ItemStack[6];
	public EnergyStorage energyStorage = new EnergyStorage(16000, Math.max(256, Config.getInt("belljar_consumption")));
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
		if(handler==null || !handler.isCorrectSoil(seed, soil) || energyStorage.extractEnergy(consumption, true)!=consumption)
		{
			growth = 0;
			return;
		}
		energyStorage.extractEnergy(consumption, false);
		if(growth<1)
			growth = Math.min(1, growth+handler.getGrowthStep(seed, soil, growth, this));
		else if(storeOutputs(handler.getOutput(seed, soil, this)))
			growth = handler.resetGrowth(seed, soil, growth, this);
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
		inventory = Utils.readInventory(nbt.getTagList("inventory",10), 6);
		energyStorage.readFromNBT(nbt);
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
	//Soil and seed have to be inserted by hand, only the products can be automated
	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack)
	{
		return false;
	}
	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return !dummy && side==ForgeDirection.OPPOSITES[facing]?OUTPUT_SLOTS: new int[0];
	}
	@Override
	public boolean canInsertItem(int slot, ItemStack stack, int side)
	{
		return false;
	}
	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side)
	{
		return !dummy && slot>SLOT_SEED && side==ForgeDirection.OPPOSITES[facing];
	}
}

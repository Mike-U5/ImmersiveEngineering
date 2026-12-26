package blusunrize.immersiveengineering.common.blocks.metal;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.api.crafting.MixerRecipe;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.multiblocks.MultiblockMixer;
import blusunrize.immersiveengineering.common.util.Utils;
import blusunrize.immersiveengineering.common.util.inventory.MultiFluidTank;
import cofh.api.energy.EnergyStorage;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

/**
 * Positions are height*9 + length*3 + width, starting at the lower front left (right, if mirrored)
 */
public class TileEntityMixer extends TileEntityMultiblockPart implements IFluidHandler, IEnergyReceiver, ISidedInventory
{
	public static final int POS_MASTER = 13;
	public static final int POS_FLUID_OUT = 1;
	public static final int POS_FLUID_IN = 3;
	public static final int POS_ENERGY = 9;
	public static final int POS_REDSTONE = 11;
	public static final int POS_ITEMS = 16;
	private static final int[] SLOTS = {0,1,2,3,4,5,6,7};
	private static final int MAX_PROCESSES = 8;
	private static final int OUTPUT_RATE = 80;

	/** The side the front of the machine points to */
	public int facing = 2;
	public MultiFluidTank tank = new MultiFluidTank(8000);
	public EnergyStorage energyStorage = new EnergyStorage(16000);
	public ItemStack[] inventory = new ItemStack[8];
	public ArrayList<MixerProcess> processQueue = new ArrayList<MixerProcess>();
	/** Whether to output all fluids, instead of only the bottom one */
	public boolean outputAll = false;
	/** Whether something was mixed during the last tick, synced to the client */
	public boolean active = false;
	@SideOnly(Side.CLIENT)
	public float agitatorRotation;
	private boolean needsSync = false;

	@Override
	public TileEntityMixer master()
	{
		if(offset[0]==0&&offset[1]==0&&offset[2]==0)
			return null;
		TileEntity te = worldObj.getTileEntity(xCoord-offset[0], yCoord-offset[1], zCoord-offset[2]);
		return te instanceof TileEntityMixer?(TileEntityMixer)te : null;
	}
	/**
	 * @return the master, or this tile if it is the master or if that is missing
	 */
	private TileEntityMixer masterOrSelf()
	{
		TileEntityMixer master = master();
		return master!=null?master: this;
	}

	@Override
	public ItemStack getOriginalBlock()
	{
		ItemStack s = MultiblockMixer.getStack(pos);
		return s!=null?s.copy():null;
	}

	@Override
	public void updateEntity()
	{
		if(!formed || pos!=POS_MASTER)
			return;
		if(worldObj.isRemote)
		{
			if(active)
				updateClient();
			return;
		}

		boolean update = false;
		boolean wasActive = active;
		active = false;
		if(!isRedstonePowered())
		{
			update |= tickProcesses();
			boolean foundRecipe = !processQueue.isEmpty();
			if(startProcesses())
				foundRecipe = update = true;
			if(tank.getFluidTypes()>1 || !foundRecipe || outputAll)
				needsSync |= outputFluids();
		}
		needsSync |= active;
		//Fluids change every tick, but syncing that often would make the client constantly rebuild the chunk
		if(update || active!=wasActive || (needsSync && worldObj.getTotalWorldTime()%8==0))
		{
			needsSync = false;
			this.markDirty();
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}
	private boolean isRedstonePowered()
	{
		int[] rs = MultiblockMixer.getOffset(POS_REDSTONE, facing, mirrored);
		return worldObj.isBlockIndirectlyGettingPowered(xCoord+rs[0], yCoord+rs[1], zCoord+rs[2]);
	}

	/**
	 * @return true if a process was finished or cancelled
	 */
	private boolean tickProcesses()
	{
		boolean removed = false;
		Iterator<MixerProcess> it = processQueue.iterator();
		while(it.hasNext())
		{
			MixerProcess process = it.next();
			if(!process.hasItems(inventory))
			{
				it.remove();
				removed = true;
			}
			else if(process.canProcess(this))
			{
				process.doTick(this);
				active = true;
				if(process.tick>=process.maxTicks)
				{
					it.remove();
					removed = true;
					consumeItems(process);
				}
			}
		}
		if(active)
			this.markDirty();
		return removed;
	}
	private void consumeItems(MixerProcess process)
	{
		for(int i=0; i<process.slots.length; i++)
		{
			int slot = process.slots[i];
			ItemStack stack = inventory[slot];
			ItemStack container = stack.getItem().hasContainerItem(stack)?stack.getItem().getContainerItem(stack): null;
			stack.stackSize -= process.amounts[i];
			if(stack.stackSize<=0)
				inventory[slot] = null;
			if(container!=null)
			{
				container = Utils.copyStackWithAmount(container, process.amounts[i]);
				if(inventory[slot]==null)
					inventory[slot] = container;
				else
					worldObj.spawnEntityInWorld(new EntityItem(worldObj, xCoord+.5,yCoord+2.5,zCoord+.5, container));
			}
		}
	}

	/**
	 * @return true if a new process was started
	 */
	private boolean startProcesses()
	{
		if(energyStorage.getEnergyStored()<=0)
			return false;
		boolean started = false;
		for(FluidStack fs : tank.fluids)
		{
			if(processQueue.size()>=MAX_PROCESSES)
				break;
			FluidStack available = new FluidStack(fs, fs.amount-getReservedAmount(fs));
			if(available.amount<=0)
				continue;
			ItemStack[] components = new ItemStack[inventory.length];
			for(int i=0; i<components.length; i++)
				if(!isSlotInUse(i))
					components[i] = inventory[i];
			MixerRecipe recipe = MixerRecipe.findRecipe(available, components);
			if(recipe==null)
				continue;
			processQueue.add(new MixerProcess(recipe, recipe.getItemUsage(components)));
			started = true;
		}
		return started;
	}
	/**
	 * @return whether the slot contains items that are currently being mixed
	 */
	public boolean isSlotInUse(int slot)
	{
		for(MixerProcess process : processQueue)
			for(int i : process.slots)
				if(i==slot)
					return true;
		return false;
	}
	/**
	 * @return the amount of the given fluid the running processes still need
	 */
	private int getReservedAmount(FluidStack fluid)
	{
		int reserved = 0;
		for(MixerProcess process : processQueue)
			if(process.input.isFluidEqual(fluid))
				reserved += process.input.amount-process.getProgress(process.input, process.tick);
		return reserved;
	}

	private boolean outputFluids()
	{
		if(tank.fluids.isEmpty())
			return false;
		ForgeDirection front = ForgeDirection.getOrientation(facing);
		TileEntity te = Utils.getExistingTileEntity(worldObj, xCoord+front.offsetX*2, yCoord-1, zCoord+front.offsetZ*2);
		if(!(te instanceof IFluidHandler))
			return false;
		IFluidHandler output = (IFluidHandler)te;
		int remaining = OUTPUT_RATE;
		//Copied since draining removes empty fluids from the list
		List<FluidStack> fluids = new ArrayList<FluidStack>();
		if(outputAll)
			fluids.addAll(tank.fluids);
		else
			fluids.add(tank.getFluid());
		for(FluidStack fs : fluids)
		{
			int amount = Math.min(remaining, fs.amount-getReservedAmount(fs));
			if(amount<=0 || !output.canFill(front.getOpposite(), fs.getFluid()))
				continue;
			int accepted = output.fill(front.getOpposite(), new FluidStack(fs, amount), false);
			if(accepted<=0)
				continue;
			int filled = output.fill(front.getOpposite(), new FluidStack(fs, Math.min(amount, accepted)), true);
			if(filled>0)
			{
				tank.drain(new FluidStack(fs, filled), true);
				remaining -= filled;
			}
		}
		return remaining<OUTPUT_RATE;
	}

	@SideOnly(Side.CLIENT)
	private void updateClient()
	{
		agitatorRotation = (agitatorRotation+9)%360;
		if(tank.fluids.isEmpty() || worldObj.rand.nextInt(8)!=0)
			return;
		ForgeDirection back = ForgeDirection.getOrientation(facing).getOpposite();
		ForgeDirection right = MultiblockMixer.getRight(facing, mirrored);
		double r = worldObj.rand.nextFloat()*.8125;
		double angle = worldObj.rand.nextFloat()*2*Math.PI;
		double x = xCoord+.5+(back.offsetX+right.offsetX)*.5+r*Math.cos(angle);
		double y = yCoord-.0625+tank.getFluidAmount()/(float)tank.getCapacity()*1.125;
		double z = zCoord+.5+(back.offsetZ+right.offsetZ)*.5+r*Math.sin(angle);
		ImmersiveEngineering.proxy.spawnMixerFX(worldObj, tank.fluids.get(0), x,y,z);
	}

	@Override
	public void readCustomNBT(NBTTagCompound nbt, boolean descPacket)
	{
		super.readCustomNBT(nbt, descPacket);
		facing = nbt.getInteger("facing");
		if(pos!=POS_MASTER)
			return;
		tank.readFromNBT(nbt.getCompoundTag("tank"));
		energyStorage.readFromNBT(nbt);
		outputAll = nbt.getBoolean("outputAll");
		processQueue.clear();
		NBTTagList processes = nbt.getTagList("processes", 10);
		for(int i=0; i<processes.tagCount(); i++)
		{
			MixerProcess process = MixerProcess.readFromNBT(processes.getCompoundTagAt(i));
			if(process!=null)
				processQueue.add(process);
		}
		if(descPacket)
			active = nbt.getBoolean("active");
		else
			inventory = Utils.readInventory(nbt.getTagList("inventory", 10), 8);
	}
	@Override
	public void writeCustomNBT(NBTTagCompound nbt, boolean descPacket)
	{
		super.writeCustomNBT(nbt, descPacket);
		nbt.setInteger("facing", facing);
		if(pos!=POS_MASTER)
			return;
		nbt.setTag("tank", tank.writeToNBT(new NBTTagCompound()));
		energyStorage.writeToNBT(nbt);
		nbt.setBoolean("outputAll", outputAll);
		NBTTagList processes = new NBTTagList();
		for(MixerProcess process : processQueue)
			processes.appendTag(process.writeToNBT());
		nbt.setTag("processes", processes);
		if(descPacket)
			nbt.setBoolean("active", active);
		else
			nbt.setTag("inventory", Utils.writeInventory(inventory));
	}
	@Override
	public void receiveMessageFromClient(NBTTagCompound message)
	{
		if(message.hasKey("outputAll"))
		{
			outputAll = message.getBoolean("outputAll");
			this.markDirty();
			worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
		}
	}

	@Override
	public float[] getBlockBounds()
	{
		//Scaffolding and pipes have been cut in half
		if(pos>1&&pos<9 && pos!=POS_FLUID_IN)
			return new float[]{0,0,0, 1,.5f,1};
		//Control panel, in the front half of the block
		if(pos==POS_REDSTONE)
			return new float[]{facing==5?.5f:0,0,facing==3?.5f:0, facing==4?.5f:1,1,facing==2?.5f:1};
		return new float[]{0,0,0, 1,1,1};
	}
	/**
	 * @return the bounding boxes relative to this block, null if it is just the one from getBlockBounds()
	 */
	public List<AxisAlignedBB> getDetailedBounds()
	{
		//All coordinates are for a machine with its front to the south (width to the east, length to the north)
		//Those of the vat are for the front left quarter
		double[][] boxes;
		boolean vat = false;
		switch(pos)
		{
		case 2:
			boxes = new double[][]{{0,0,0, 1,.5,1}, {.125,.5,.625, .25,1,.875}, {.75,.5,.625, .875,1,.875}};
			break;
		case 4:
			boxes = new double[][]{{0,0,0, 1,.5,1}, {.0625,.5,.6875, .3125,1,.9375}, {0,.5,.375, 1.125,.75,.625}, {.875,.5,-.125, 1.125,.75,.375}, {.875,.75,-.125, 1.125,1,.125}};
			break;
		case 5:
		case 7:
		case 8:
			vat = true;
			boxes = new double[][]{{0,0,0, 1,.5,1}, {.0625,.5,.6875, .3125,1,.9375}};
			break;
		case 13:
		case 14:
		case 16:
		case 17:
			vat = true;
			boxes = new double[][]{{.1875,-.25,0, 1,0,.8125}, {.0625,0,0, .1875,1,.9375}, {.1875,0,.8125, 1,1,.9375}};
			break;
		case 21:
			boxes = new double[][]{{.1875,0,.1875, 1,.625,.6875}};
			break;
		case 22:
			boxes = new double[][]{{.5625,.1875,-.4375, 1.4375,1,.4375}, {0,0,0, .5625,.875,.5}};
			break;
		default:
			return null;
		}
		boolean flipX = mirrored ^ (vat&&pos%3==2);
		boolean flipZ = vat&&pos%9>5;
		List<AxisAlignedBB> list = new ArrayList<AxisAlignedBB>();
		for(double[] b : boxes)
		{
			double x0 = flipX?1-b[3]:b[0], x1 = flipX?1-b[0]:b[3];
			double z0 = flipZ?1-b[5]:b[2], z1 = flipZ?1-b[2]:b[5];
			list.add(facing==2?AxisAlignedBB.getBoundingBox(1-x1,b[1],1-z1, 1-x0,b[4],1-z0):
				facing==4?AxisAlignedBB.getBoundingBox(1-z1,b[1],x0, 1-z0,b[4],x1):
					facing==5?AxisAlignedBB.getBoundingBox(z0,b[1],1-x1, z1,b[4],1-x0):
						AxisAlignedBB.getBoundingBox(x0,b[1],z0, x1,b[4],z1));
		}
		return list;
	}

	@SideOnly(Side.CLIENT)
	private AxisAlignedBB renderAABB;
	@Override
	@SideOnly(Side.CLIENT)
	public AxisAlignedBB getRenderBoundingBox()
	{
		if(pos!=POS_MASTER)
			return AxisAlignedBB.getBoundingBox(xCoord,yCoord,zCoord, xCoord,yCoord,zCoord);
		if(renderAABB==null)
			renderAABB = AxisAlignedBB.getBoundingBox(xCoord-1,yCoord-1,zCoord-1, xCoord+2,yCoord+2,zCoord+2);
		return renderAABB;
	}
	@Override
	@SideOnly(Side.CLIENT)
	public double getMaxRenderDistanceSquared()
	{
		return super.getMaxRenderDistanceSquared()*Config.getDouble("increasedTileRenderdistance");
	}

	@Override
	public void invalidate()
	{
		super.invalidate();
		if(!formed || worldObj.isRemote)
			return;
		int startX = xCoord-offset[0];
		int startY = yCoord-offset[1];
		int startZ = zCoord-offset[2];
		for(int i=0; i<27; i++)
		{
			ItemStack s = MultiblockMixer.getStack(i);
			if(s==null)
				continue;
			int[] off = MultiblockMixer.getOffset(i, facing, mirrored);
			int xx = startX+off[0];
			int yy = startY+off[1];
			int zz = startZ+off[2];
			if(xx==xCoord && yy==yCoord && zz==zCoord)
				worldObj.spawnEntityInWorld(new EntityItem(worldObj, xCoord+.5,yCoord+.5,zCoord+.5, s.copy()));
			else
			{
				TileEntity te = worldObj.getTileEntity(xx,yy,zz);
				if(te instanceof TileEntityMixer && ((TileEntityMixer)te).formed)
				{
					((TileEntityMixer)te).formed = false;
					worldObj.setBlock(xx,yy,zz, Block.getBlockFromItem(s.getItem()), s.getItemDamage(), 0x3);
				}
			}
		}
	}

	//	=================================
	//		FLUIDS
	//	=================================
	private boolean isInput(ForgeDirection from)
	{
		return formed && pos==POS_FLUID_IN && (from==ForgeDirection.UNKNOWN || from==MultiblockMixer.getRight(facing, mirrored).getOpposite());
	}
	private boolean isOutput(ForgeDirection from)
	{
		return formed && pos==POS_FLUID_OUT && (from==ForgeDirection.UNKNOWN || from.ordinal()==facing);
	}
	@Override
	public int fill(ForgeDirection from, FluidStack resource, boolean doFill)
	{
		TileEntityMixer master = isInput(from)?master(): null;
		if(master==null)
			return 0;
		int filled = master.tank.fill(resource, doFill);
		if(filled>0 && doFill)
			master.onContentsChanged();
		return filled;
	}
	@Override
	public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain)
	{
		TileEntityMixer master = isOutput(from)?master(): null;
		if(master==null)
			return null;
		FluidStack drained = master.tank.drain(resource, doDrain);
		if(drained!=null && doDrain)
			master.onContentsChanged();
		return drained;
	}
	@Override
	public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain)
	{
		TileEntityMixer master = isOutput(from)?master(): null;
		if(master==null || master.tank.getFluid()==null)
			return null;
		return drain(from, new FluidStack(master.tank.getFluid(), maxDrain), doDrain);
	}
	private void onContentsChanged()
	{
		this.needsSync = true;
		this.markDirty();
	}
	@Override
	public boolean canFill(ForgeDirection from, Fluid fluid)
	{
		return isInput(from);
	}
	@Override
	public boolean canDrain(ForgeDirection from, Fluid fluid)
	{
		return isOutput(from);
	}
	@Override
	public FluidTankInfo[] getTankInfo(ForgeDirection from)
	{
		TileEntityMixer master = isInput(from)||isOutput(from)?master(): null;
		return master!=null?master.tank.getAllInfo(): new FluidTankInfo[0];
	}

	//	=================================
	//		ENERGY
	//	=================================
	@Override
	public boolean canConnectEnergy(ForgeDirection from)
	{
		return formed && pos==POS_ENERGY;
	}
	@Override
	public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate)
	{
		TileEntityMixer master = canConnectEnergy(from)?master(): null;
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
		return masterOrSelf().energyStorage.getEnergyStored();
	}
	@Override
	public int getMaxEnergyStored(ForgeDirection from)
	{
		return masterOrSelf().energyStorage.getMaxEnergyStored();
	}

	//	=================================
	//		INVENTORY
	//	=================================
	@Override
	public int getSizeInventory()
	{
		return formed?inventory.length: 0;
	}
	@Override
	public ItemStack getStackInSlot(int slot)
	{
		return formed?masterOrSelf().inventory[slot]: null;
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
			masterOrSelf().markDirty();
		}
		return stack;
	}
	@Override
	public ItemStack getStackInSlotOnClosing(int slot)
	{
		ItemStack stack = getStackInSlot(slot);
		if(stack!=null)
			setInventorySlotContents(slot, null);
		return stack;
	}
	@Override
	public void setInventorySlotContents(int slot, ItemStack stack)
	{
		if(!formed)
			return;
		TileEntityMixer master = masterOrSelf();
		master.inventory[slot] = stack;
		if(stack!=null && stack.stackSize>getInventoryStackLimit())
			stack.stackSize = getInventoryStackLimit();
		master.markDirty();
	}
	@Override
	public String getInventoryName()
	{
		return "IEMixer";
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
		return worldObj.getTileEntity(xCoord,yCoord,zCoord)==this && formed && player.getDistanceSq(xCoord+.5D,yCoord+.5D,zCoord+.5D)<=64;
	}
	@Override
	public void openInventory()
	{
	}
	@Override
	public void closeInventory()
	{
	}
	@Override
	public boolean isItemValidForSlot(int slot, ItemStack stack)
	{
		return formed;
	}
	@Override
	public int[] getAccessibleSlotsFromSide(int side)
	{
		return formed && pos==POS_ITEMS?SLOTS: new int[0];
	}
	@Override
	public boolean canInsertItem(int slot, ItemStack stack, int side)
	{
		return formed && pos==POS_ITEMS;
	}
	@Override
	public boolean canExtractItem(int slot, ItemStack stack, int side)
	{
		return false;
	}

	/**
	 * Gradually turns one fluid into another. The items are used up at the end, until then their slots are blocked
	 */
	public static class MixerProcess
	{
		final FluidStack input;
		final FluidStack output;
		public final int maxTicks;
		final int energy;
		/** The inventory slots used, and how many items will be taken from each */
		public final int[] slots;
		final int[] amounts;
		public int tick = 0;

		MixerProcess(MixerRecipe recipe, int[] itemUsage)
		{
			this.input = recipe.fluidInput.copy();
			this.output = recipe.fluidOutput.copy();
			this.maxTicks = recipe.time;
			this.energy = recipe.energy;
			int used = 0;
			for(int amount : itemUsage)
				if(amount>0)
					used++;
			this.slots = new int[used];
			this.amounts = new int[used];
			for(int i=itemUsage.length-1; i>=0; i--)
				if(itemUsage[i]>0)
				{
					slots[--used] = i;
					amounts[used] = itemUsage[i];
				}
		}
		private MixerProcess(FluidStack input, FluidStack output, NBTTagCompound nbt)
		{
			this.input = input;
			this.output = output;
			this.maxTicks = Math.max(1, nbt.getInteger("maxTicks"));
			this.energy = nbt.getInteger("energy");
			this.slots = nbt.getIntArray("slots");
			this.amounts = nbt.getIntArray("amounts");
			this.tick = nbt.getInteger("tick");
		}

		static MixerProcess readFromNBT(NBTTagCompound nbt)
		{
			FluidStack input = FluidStack.loadFluidStackFromNBT(nbt.getCompoundTag("input"));
			FluidStack output = FluidStack.loadFluidStackFromNBT(nbt.getCompoundTag("output"));
			//The fluids could have been removed together with their mod
			return input==null||output==null?null: new MixerProcess(input, output, nbt);
		}
		NBTTagCompound writeToNBT()
		{
			NBTTagCompound nbt = new NBTTagCompound();
			nbt.setTag("input", input.writeToNBT(new NBTTagCompound()));
			nbt.setTag("output", output.writeToNBT(new NBTTagCompound()));
			nbt.setInteger("maxTicks", maxTicks);
			nbt.setInteger("energy", energy);
			nbt.setIntArray("slots", slots);
			nbt.setIntArray("amounts", amounts);
			nbt.setInteger("tick", tick);
			return nbt;
		}

		private int getProgress(int total, int tick)
		{
			return (int)((long)total*tick/maxTicks);
		}
		/**
		 * @return the amount of the fluid that has been processed after the given tick
		 */
		int getProgress(FluidStack fluid, int tick)
		{
			return getProgress(fluid.amount, tick);
		}
		private FluidStack getForTick(FluidStack fluid)
		{
			return new FluidStack(fluid, getProgress(fluid, tick+1)-getProgress(fluid, tick));
		}
		private int getEnergyForTick()
		{
			return getProgress(energy, tick+1)-getProgress(energy, tick);
		}

		boolean hasItems(ItemStack[] inventory)
		{
			for(int i=0; i<slots.length; i++)
				if(inventory[slots[i]]==null || inventory[slots[i]].stackSize<amounts[i])
					return false;
			return true;
		}
		boolean canProcess(TileEntityMixer tile)
		{
			if(tile.energyStorage.getEnergyStored()<getEnergyForTick())
				return false;
			FluidStack in = getForTick(input);
			if(in.amount>0)
			{
				FluidStack drained = tile.tank.drain(in, false);
				if(drained==null || drained.amount<in.amount)
					return false;
			}
			return tile.tank.getFluidAmount()-in.amount+getForTick(output).amount<=tile.tank.getCapacity();
		}
		void doTick(TileEntityMixer tile)
		{
			tile.energyStorage.modifyEnergyStored(-getEnergyForTick());
			FluidStack in = getForTick(input);
			FluidStack out = getForTick(output);
			if(in.amount>0)
				tile.tank.drain(in, true);
			if(out.amount>0)
				tile.tank.fill(out, true);
			tick++;
		}
	}
}

package blusunrize.immersiveengineering.common.gui;

import blusunrize.immersiveengineering.api.tool.BelljarHandler;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBelljar;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public class ContainerBelljar extends Container
{
	TileEntityBelljar tile;
	int slotCount;
	/** Client only, how much of the water taken from the tank is left */
	public int waterPercent;
	/** Client only, how much of the last fertilizer is left */
	public int fertilizerPercent;
	private int[] lastSynced = {-1,-1,-1,-1};
	public ContainerBelljar(InventoryPlayer inventoryPlayer, TileEntityBelljar tile)
	{
		this.tile = tile;
		this.addSlotToContainer(new SingleItemSlot(tile, TileEntityBelljar.SLOT_SOIL, 62,54));
		this.addSlotToContainer(new SingleItemSlot(tile, TileEntityBelljar.SLOT_SEED, 62,34));
		for(int i=0; i<4; i++)
			this.addSlotToContainer(new IESlot.Output(this, tile, 2+i, 116+i%2*18, 34+i/2*18));
		this.addSlotToContainer(new FertilizerSlot(tile, TileEntityBelljar.SLOT_FERTILIZER, 8,59));
		slotCount = 7;

		for(int i=0; i<3; i++)
			for(int j=0; j<9; j++)
				addSlotToContainer(new Slot(inventoryPlayer, j+i*9+9, 8+j*18, 85+i*18));
		for(int i=0; i<9; i++)
			addSlotToContainer(new Slot(inventoryPlayer, i, 8+i*18, 143));
	}

	@Override
	public void addCraftingToCrafters(ICrafting crafter)
	{
		super.addCraftingToCrafters(crafter);
		for(int i=0; i<lastSynced.length; i++)
			crafter.sendProgressBarUpdate(this, i, getSynced(i));
	}
	@Override
	public void detectAndSendChanges()
	{
		super.detectAndSendChanges();
		for(int i=0; i<lastSynced.length; i++)
		{
			int value = getSynced(i);
			if(value!=lastSynced[i])
			{
				for(Object crafter : crafters)
					((ICrafting)crafter).sendProgressBarUpdate(this, i, value);
				lastSynced[i] = value;
			}
		}
	}
	private int getSynced(int id)
	{
		//Sent in steps, since it changes every tick and the config could exceed the range of a short
		return id==0?tile.energyStorage.getEnergyStored(): id==1?tile.tank.getFluidAmount():
			id==2?getPercent(tile.waterTime, TileEntityBelljar.getMaxWaterTime()): getPercent(tile.fertilizerTime, TileEntityBelljar.getMaxFertilizerTime());
	}
	private static int getPercent(int time, int max)
	{
		return Math.min(100, (int)Math.ceil(100d*time/max));
	}
	@Override
	@SideOnly(Side.CLIENT)
	public void updateProgressBar(int id, int value)
	{
		if(id==0)
			tile.energyStorage.setEnergyStored(value);
		else if(id==1)
			tile.tank.setFluid(value>0?new FluidStack(FluidRegistry.WATER, value): null);
		else if(id==2)
			waterPercent = value;
		else if(id==3)
			fertilizerPercent = value;
	}

	@Override
	public boolean canInteractWith(EntityPlayer player)
	{
		return tile.isUseableByPlayer(player);
	}

	@Override
	public ItemStack transferStackInSlot(EntityPlayer player, int slot)
	{
		Slot slotObject = (Slot)inventorySlots.get(slot);
		if(slotObject==null || !slotObject.getHasStack())
			return null;
		ItemStack stackInSlot = slotObject.getStack();
		ItemStack stack = stackInSlot.copy();

		if(slot<slotCount)
		{
			if(!this.mergeItemStack(stackInSlot, slotCount, slotCount+36, true))
				return null;
		}
		else if(BelljarHandler.isFertilizer(stackInSlot))
		{
			if(!this.mergeItemStack(stackInSlot, TileEntityBelljar.SLOT_FERTILIZER, TileEntityBelljar.SLOT_FERTILIZER+1, false))
				return null;
		}
		else
		{
			//mergeItemStack ignores the limit of the slot, so the single item is moved manually
			int target = BelljarHandler.getHandler(stackInSlot)!=null?TileEntityBelljar.SLOT_SEED: stackInSlot.getItem() instanceof ItemBlock?TileEntityBelljar.SLOT_SOIL: -1;
			if(target<0 || ((Slot)inventorySlots.get(target)).getHasStack())
				return null;
			((Slot)inventorySlots.get(target)).putStack(stackInSlot.splitStack(1));
		}

		if(stackInSlot.stackSize==0)
			slotObject.putStack(null);
		else
			slotObject.onSlotChanged();
		if(stackInSlot.stackSize==stack.stackSize)
			return null;
		slotObject.onPickupFromSlot(player, stackInSlot);
		//Only move a single item per click, returning the stack would make the game repeat the transfer
		return slot<slotCount?stack: null;
	}

	private static class FertilizerSlot extends Slot
	{
		FertilizerSlot(TileEntityBelljar tile, int id, int x, int y)
		{
			super(tile, id, x, y);
		}
		@Override
		public boolean isItemValid(ItemStack stack)
		{
			return BelljarHandler.isFertilizer(stack);
		}
	}
	private static class SingleItemSlot extends Slot
	{
		SingleItemSlot(TileEntityBelljar tile, int id, int x, int y)
		{
			super(tile, id, x, y);
		}
		@Override
		public int getSlotStackLimit()
		{
			return 1;
		}
	}
}

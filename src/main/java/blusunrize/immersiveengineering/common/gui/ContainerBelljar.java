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

public class ContainerBelljar extends Container
{
	TileEntityBelljar tile;
	int slotCount;
	int lastEnergy = -1;
	public ContainerBelljar(InventoryPlayer inventoryPlayer, TileEntityBelljar tile)
	{
		this.tile = tile;
		this.addSlotToContainer(new SingleItemSlot(tile, TileEntityBelljar.SLOT_SOIL, 44,54));
		this.addSlotToContainer(new SingleItemSlot(tile, TileEntityBelljar.SLOT_SEED, 44,34));
		for(int i=0; i<4; i++)
			this.addSlotToContainer(new IESlot.Output(this, tile, 2+i, 116+i%2*18, 34+i/2*18));
		slotCount = 6;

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
		crafter.sendProgressBarUpdate(this, 0, tile.energyStorage.getEnergyStored());
	}
	@Override
	public void detectAndSendChanges()
	{
		super.detectAndSendChanges();
		int energy = tile.energyStorage.getEnergyStored();
		if(energy!=lastEnergy)
		{
			for(Object crafter : crafters)
				((ICrafting)crafter).sendProgressBarUpdate(this, 0, energy);
			lastEnergy = energy;
		}
	}
	@Override
	@SideOnly(Side.CLIENT)
	public void updateProgressBar(int id, int value)
	{
		if(id==0)
			tile.energyStorage.setEnergyStored(value);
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

package blusunrize.immersiveengineering.common.gui;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMixer;
import blusunrize.immersiveengineering.common.gui.IESlot.ICallbackContainer;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public class ContainerMixer extends Container implements ICallbackContainer
{
	TileEntityMixer tile;
	int slotCount;
	int lastEnergy = -1;
	public ContainerMixer(InventoryPlayer inventoryPlayer, TileEntityMixer tile)
	{
		this.tile = tile;
		for(int i=0; i<8; i++)
			this.addSlotToContainer(new IESlot.ContainerCallback(this, tile, i, 7+(i%2)*21, 7+(i/2)*18));
		slotCount = 8;

		for(int i=0; i<3; i++)
			for(int j=0; j<9; j++)
				addSlotToContainer(new Slot(inventoryPlayer, j+i*9+9, 8+j*18, 86+i*18));
		for(int i=0; i<9; i++)
			addSlotToContainer(new Slot(inventoryPlayer, i, 8+i*18, 144));
	}

	@Override
	public boolean canInsert(ItemStack stack, int slotNumer, Slot slotObject)
	{
		return !tile.isSlotInUse(slotNumer);
	}
	@Override
	public boolean canTake(ItemStack stack, int slotNumer, Slot slotObject)
	{
		return !tile.isSlotInUse(slotNumer);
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
		if(slotObject==null || !slotObject.getHasStack() || !slotObject.canTakeStack(player))
			return null;
		ItemStack stackInSlot = slotObject.getStack();
		ItemStack stack = stackInSlot.copy();

		if(slot<slotCount?!this.mergeItemStack(stackInSlot, slotCount, slotCount+36, true): !this.mergeItemStack(stackInSlot, 0, slotCount, false))
			return null;

		if(stackInSlot.stackSize==0)
			slotObject.putStack(null);
		else
			slotObject.onSlotChanged();
		if(stackInSlot.stackSize==stack.stackSize)
			return null;
		slotObject.onPickupFromSlot(player, stackInSlot);
		return stack;
	}
}

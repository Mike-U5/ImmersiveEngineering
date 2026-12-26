package blusunrize.immersiveengineering.common.util.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

import blusunrize.immersiveengineering.api.crafting.MixerRecipe;
import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler;
import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler.ChemthrowerEffect;
import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler.ChemthrowerEffect_Damage;
import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler.ChemthrowerEffect_Potion;
import blusunrize.immersiveengineering.api.tool.ExternalHeaterHandler;
import blusunrize.immersiveengineering.common.Config;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import thaumcraft.api.damagesource.DamageSourceThaumcraft;
import thaumcraft.common.Thaumcraft;

public class ThaumcraftHelper extends IECompatModule
{
	@Override
	public void preInit()
	{
	}

	@Override
	public void init()
	{
		ChemthrowerHandler.registerEffect("fluiddeath", new ChemthrowerEffect_Damage(DamageSourceThaumcraft.dissolve,4));
		//Same ratio as throwing the salts into a block of water
		Fluid fluidPure = FluidRegistry.getFluid("fluidpure");
		Item bathSalts = GameRegistry.findItem("Thaumcraft", "ItemBathSalts");
		if(fluidPure!=null && bathSalts!=null)
			MixerRecipe.addRecipe(new FluidStack(fluidPure,1000), new FluidStack(FluidRegistry.WATER,1000), new Object[]{new ItemStack(bathSalts)}, 3200);

		try{
			Class c_TileAlchemyFurnace = Class.forName("thaumcraft.common.tiles.TileAlchemyFurnace");
			if(c_TileAlchemyFurnace!=null)
				ExternalHeaterHandler.registerHeatableAdapter(c_TileAlchemyFurnace, new AlchemyFurnaceAdapter());
		}catch(Exception e){}
	}

	@Override
	public void postInit()
	{
	}

	@Override
	public void loadComplete()
	{
		//Thaumcraft only creates its potions during postInit
		for(Potion potion : Potion.potionTypes)
			if(potion!=null && potion.getName().equals("potion.warpward"))
				ChemthrowerHandler.registerEffect("fluidpure", new ChemthrowerEffect_WarpWard(potion));
			else if(potion!=null && potion.getName().equals("potion.visexhaust"))
				ChemthrowerHandler.registerEffect("fluxgoo", new ChemthrowerEffect_Potion(null,0, potion,100,0));
	}

	/**
	 * Bathing in a block (1000mB) of purifying fluid gives Warp Ward, so every mB that hits adds 1/1000 of that
	 */
	public static class ChemthrowerEffect_WarpWard extends ChemthrowerEffect
	{
		private static final int MAX_DURATION = 200000;
		/** The Chemthrower divides the fluid used per tick between this many shots */
		private static final int SHOTS_PER_TICK = 8;
		/** Time in ticks after the last hit until the shooter can treat someone else */
		private static final int TARGET_TIMEOUT = 10;

		private final Potion warpWard;
		private final Map<EntityPlayer, Target> targets = new WeakHashMap<EntityPlayer, Target>();
		public ChemthrowerEffect_WarpWard(Potion warpWard)
		{
			this.warpWard = warpWard;
		}

		@Override
		public void applyToEntity(EntityLivingBase target, EntityPlayer shooter, ItemStack thrower, Fluid fluid)
		{
			if(!isCurrentTarget(target, shooter))
				return;
			PotionEffect current = target.getActivePotionEffect(warpWard);
			int oldDuration = current!=null?current.getDuration(): 0;
			int added = Math.max(1, (int)((long)getBathDuration(target)*Config.getInt("chemthrower_consumption")/(1000*SHOTS_PER_TICK)));
			int duration = Math.min(MAX_DURATION, oldDuration+added);
			if(duration>oldDuration)
				target.addPotionEffect(new PotionEffect(warpWard.id, duration, 0, true));
		}
		@Override
		public void applyToBlock(World worldObj, MovingObjectPosition mop, EntityPlayer shooter, ItemStack thrower, Fluid fluid)
		{
		}

		/**
		 * The spray can hit several entities at once, but only the first one is affected until it is no longer hit
		 */
		private boolean isCurrentTarget(EntityLivingBase target, EntityPlayer shooter)
		{
			if(shooter==null)
				return true;
			long time = target.worldObj.getTotalWorldTime();
			Target current = targets.get(shooter);
			if(current!=null && current.entityId!=target.getEntityId() && time>=current.lastHit && time-current.lastHit<=TARGET_TIMEOUT)
				return false;
			targets.put(shooter, new Target(target.getEntityId(), time));
			return true;
		}

		/**
		 * @return the duration Thaumcraft's fluid block would give, which is lower for players with a lot of permanent warp
		 */
		private static int getBathDuration(EntityLivingBase target)
		{
			int divisor = 1;
			if(target instanceof EntityPlayer)
				divisor = Math.max(1, (int)Math.sqrt(Thaumcraft.proxy.getPlayerKnowledge().getWarpPerm(target.getCommandSenderName())));
			return Math.min(32000, 200000/divisor);
		}

		private static class Target
		{
			final int entityId;
			final long lastHit;
			Target(int entityId, long lastHit)
			{
				this.entityId = entityId;
				this.lastHit = lastHit;
			}
		}
	}

	public static class AlchemyFurnaceAdapter extends ExternalHeaterHandler.HeatableAdapter
	{
		Method m_canSmelt;
		Field f_furnaceBurnTime;
		public AlchemyFurnaceAdapter()
		{
			try{
				Class c_TileEvaporator = Class.forName("thaumcraft.common.tiles.TileAlchemyFurnace");
				m_canSmelt = c_TileEvaporator.getDeclaredMethod("canSmelt");
				m_canSmelt.setAccessible(true);
				f_furnaceBurnTime = c_TileEvaporator.getDeclaredField("furnaceBurnTime");
			}catch(Exception e){}
		}
		boolean canSmelt(TileEntity tileEntity) throws Exception
		{
			if(m_canSmelt!=null)
				return (boolean)m_canSmelt.invoke(tileEntity);
			return false;
		}

		@Override
		public int doHeatTick(TileEntity tileEntity, int energyAvailable, boolean redstone)
		{
			int energyConsumed = 0;
			try{
				int time = f_furnaceBurnTime.getInt(tileEntity);
				boolean canSmelt = redstone?true:canSmelt(tileEntity);
				if(canSmelt)
				{
					boolean burning = time==0;
					if(time<200)
					{
						int heatAttempt = 4;
						int heatEnergyRatio = Math.max(1, ExternalHeaterHandler.defaultFurnaceEnergyCost);
						int energyToUse = Math.min(energyAvailable, heatAttempt*heatEnergyRatio);
						int heat = energyToUse/heatEnergyRatio;
						if(heat>0)
						{
							time += heat;
							energyConsumed += heat*heatEnergyRatio;
							if(!burning)
								tileEntity.getWorldObj().markBlockForUpdate(tileEntity.xCoord, tileEntity.yCoord, tileEntity.zCoord);
						}
					}
					f_furnaceBurnTime.setInt(tileEntity, time);
				}
			}catch(Exception e){}
			return energyConsumed;
		}
	}
}
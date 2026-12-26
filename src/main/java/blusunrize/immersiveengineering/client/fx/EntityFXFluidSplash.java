package blusunrize.immersiveengineering.client.fx;

import net.minecraft.client.particle.EntityFX;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

/**
 * @author BluSunrize - 21.02.2017
 */
public class EntityFXFluidSplash extends EntityFX
{
	public EntityFXFluidSplash(World world, FluidStack fluid, double x, double y, double z)
	{
		super(world, x,y,z, 0,0,0);
		this.motionX *= .3;
		this.motionY = Math.random()*.2+.1;
		this.motionZ *= .3;
		this.setSize(.01f, .01f);
		this.particleGravity = .06f;
		this.particleMaxAge = (int)(8/(Math.random()*.8+.2));
		this.particleScale = .375f;
		this.noClip = true;
		IIcon icon = fluid.getFluid().getIcon(fluid);
		if(icon!=null)
			this.setParticleIcon(icon);
		else
			this.setDead();
		int colour = fluid.getFluid().getColor(fluid);
		this.setRBGColorF((colour>>16&255)/255f, (colour>>8&255)/255f, (colour&255)/255f);
	}

	@Override
	public void onUpdate()
	{
		this.prevPosX = this.posX;
		this.prevPosY = this.posY;
		this.prevPosZ = this.posZ;
		this.motionY -= this.particleGravity;
		this.moveEntity(this.motionX, this.motionY, this.motionZ);
		this.motionX *= .98;
		this.motionY *= .98;
		this.motionZ *= .98;
		if(this.particleAge++>=this.particleMaxAge)
			this.setDead();
	}

	/**
	 * Layer 1 uses the block textures, which include fluids
	 */
	@Override
	public int getFXLayer()
	{
		return 1;
	}
}

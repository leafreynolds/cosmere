package leaf.cosmere.surgebinding.common.fluids;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;

public class ShadesmarBeadsFluidType extends FluidType
{
	public static final float PUSH = 0.01f;
	public static final double DRAG = 0.5;
	//holding jump still sinks
	public static final double SINK = 0.03;
	public static final double MAX_SINK = -0.05;

	public ShadesmarBeadsFluidType()
	{
		super(Properties.create()
				.descriptionId("block.surgebinding.shadesmar_beads")
				.canSwim(false)
				.canDrown(true)
				.canPushEntity(false)
				.canExtinguish(false)
				.canHydrate(false)
				.canConvertToSource(false)
				.supportsBoating(true)
				.fallDistanceModifier(0f)
				.motionScale(0.002)
				.density(3000)
				.viscosity(6000)
				.pathType(PathType.LAVA)
				.adjacentPathType(null));
	}

	@Override
	public boolean move(FluidState state, LivingEntity entity, Vec3 input, double gravity)
	{
		final double startY = entity.getY();
		entity.moveRelative(PUSH, input);
		entity.move(MoverType.SELF, entity.getDeltaMovement());
		final Vec3 motion = entity.getDeltaMovement().scale(DRAG);

		//flyers and the weightless
		final boolean flying = entity instanceof Player player && player.getAbilities().flying;
		final double y = gravity <= 0 || flying ? motion.y : Math.max(motion.y - SINK, MAX_SINK);
		entity.setDeltaMovement(motion.x, y, motion.z);

		//can hopefully still climb walls out
		if (entity.horizontalCollision && entity.isFree(motion.x, y + 0.6 - entity.getY() + startY, motion.z))
		{
			entity.setDeltaMovement(motion.x, 0.3, motion.z);
		}
		return true;
	}

	//everything sinks
	@Override
	public void setItemMovement(ItemEntity entity)
	{
		final Vec3 motion = entity.getDeltaMovement();
		entity.setDeltaMovement(motion.x * DRAG, Math.max(motion.y - 0.004, -0.03), motion.z * DRAG);
	}
}

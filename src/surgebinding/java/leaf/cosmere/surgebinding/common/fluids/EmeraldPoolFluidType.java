package leaf.cosmere.surgebinding.common.fluids;

import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.fluids.FluidType;

//cultivation's emerald liquid at the bottom of the pool
//like thick water and still
public class EmeraldPoolFluidType extends FluidType
{
	public EmeraldPoolFluidType()
	{
		super(Properties.create()
				.descriptionId("block.surgebinding.emerald_pool")
				.canSwim(true)
				.canDrown(true)
				.canPushEntity(false)
				.canExtinguish(true)
				.canHydrate(false)
				.canConvertToSource(false)
				.supportsBoating(true)
				.fallDistanceModifier(0f)
				//a little heavier than water to swim through
				.motionScale(0.01)
				.density(1400)
				.viscosity(1600)
				.pathType(PathType.WATER)
				.adjacentPathType(null));
	}
}

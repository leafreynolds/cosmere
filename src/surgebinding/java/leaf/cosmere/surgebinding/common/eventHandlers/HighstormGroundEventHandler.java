package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.CremSettling;
import leaf.cosmere.surgebinding.common.highstorm.HighstormWorldDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

//crem and storm damage on roshar's ground
public final class HighstormGroundEventHandler
{
	private HighstormGroundEventHandler()
	{
	}

	//vanilla's random precipitation column
	public static void onPrecipitationTick(ServerLevel level, BlockPos pos)
	{
		RosharCapability.get(level).ifPresent(roshar ->
		{
			CremSettling.onColumn(level, roshar, pos.getX(), pos.getZ(), level.random);
			HighstormWorldDamage.onColumn(level, roshar, pos.getX(), pos.getZ());
		});
	}
}

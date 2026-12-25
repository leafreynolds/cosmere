package leaf.cosmere.surgebinding.common.oathgate;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.OathgateKeyholeBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class OathgateEvents
{
	@SubscribeEvent
	public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
	{
		if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof OathgateKeyholeBlock
				&& OathgateTravel.isBlade(event.getItemStack()))
		{
			event.setUseBlock(TriState.TRUE);
		}
	}
}

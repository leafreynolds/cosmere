package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.plants.FingermossBlock;
import leaf.cosmere.surgebinding.common.blocks.plants.RetractingPlantBlock;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class RosharPlantEventHandler
{
	//the same footsteps sculk hears
	@SubscribeEvent
	public static void onGameEvent(VanillaGameEvent event)
	{
		if (event.getVanillaEvent().is(GameEvent.STEP)
				&& event.getCause() instanceof Player player
				&& !event.getLevel().isClientSide
				&& !player.isSpectator())
		{
			RetractingPlantBlock.startleAround(event.getLevel(), event.getEventPosition());
		}
	}

	@SubscribeEvent
	public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event)
	{
		if (!event.getLevel().isClientSide && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START)
		{
			FingermossBlock.strike(event.getLevel(), event.getPos());
		}
	}
}

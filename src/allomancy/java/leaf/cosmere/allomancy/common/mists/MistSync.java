package leaf.cosmere.allomancy.common.mists;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Allomancy.MODID)
public class MistSync
{
	@SubscribeEvent
	public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			send(player);
		}
	}

	@SubscribeEvent
	public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event)
	{
		if (event.getTo() == Level.OVERWORLD && event.getEntity() instanceof ServerPlayer player)
		{
			send(player);
		}
	}

	//death and end-exit respawns
	@SubscribeEvent
	public static void onRespawn(PlayerEvent.PlayerRespawnEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player
				&& player.level().dimension() == Level.OVERWORLD)
		{
			send(player);
		}
	}

	private static void send(ServerPlayer player)
	{
		//get() is empty outside the overworld
		if (!(player.level() instanceof ServerLevel level))
		{
			return;
		}
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		if (scadrial instanceof ScadrialCapability capability)
		{
			Allomancy.packetHandler().sendTo(capability.stateMessage(), player);
		}
	}
}

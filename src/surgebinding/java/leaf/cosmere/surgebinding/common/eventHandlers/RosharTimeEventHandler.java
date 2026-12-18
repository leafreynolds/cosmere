package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import leaf.cosmere.surgebinding.common.network.packets.SyncHighstormMessage;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class RosharTimeEventHandler
{
	//roshar tick
	@SubscribeEvent
	public static void onLevelTick(LevelTickEvent.Post event)
	{
		if (event.getLevel() instanceof ServerLevel level
				&& level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT))
		{
			RosharCapability.get(level).ifPresent(roshar -> roshar.tickClock());
		}
		//resync after config changes
		if (event.getLevel() instanceof ServerLevel level
				&& RosharCapability.isRoshar(level)
				&& level.getData(SurgebindingAttachments.ROSHAR.get()).schedule() != null
				&& level.getData(SurgebindingAttachments.ROSHAR.get()).takeRebuilt())
		{
			SyncHighstormMessage.sendToAll(level);
		}
	}

	@SubscribeEvent
	public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			SyncHighstormMessage.send(player);
		}
	}

	@SubscribeEvent
	public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			SyncHighstormMessage.send(player);
		}
	}

	@SubscribeEvent
	public static void onRespawn(PlayerEvent.PlayerRespawnEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			SyncHighstormMessage.send(player);
		}
	}

	//sleeping in roshar wakes at the next roshar morning
	@SubscribeEvent
	public static void onSleepFinished(SleepFinishedTimeEvent event)
	{
		if (event.getLevel() instanceof ServerLevel level)
		{
			RosharCapability.get(level).ifPresent(roshar ->
			{
				event.setTimeAddition(RosharTime.toVanilla(RosharTime.nextMorning(roshar.rosharTicks())));
			});
		}
	}
}

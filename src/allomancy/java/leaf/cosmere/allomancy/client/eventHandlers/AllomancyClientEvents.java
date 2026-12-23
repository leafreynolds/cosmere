/*
 * File updated ~ 8 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.allomancy.client.eventHandlers;

import leaf.cosmere.allomancy.client.mists.MistSound;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.manifestation.AllomancyTin;
import leaf.cosmere.allomancy.common.utils.SteelFlightHelper;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = Allomancy.MODID, value = Dist.CLIENT)
public class AllomancyClientEvents
{
	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Pre event)
	{
		SteelFlightHelper.onClientTick(Minecraft.getInstance());
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event)
	{
		if (event.getLevel().isClientSide())
		{
			SteelFlightHelper.resetClient();
		}
	}

	@SubscribeEvent
	public static void onPlaySoundEvent(PlaySoundEvent event)
	{
		AllomancyTin.onSound(event);
		MistSound.onPlaySound(event);
	}

	//sound thread, after source start
	@SubscribeEvent
	public static void onPlaySoundSource(PlaySoundSourceEvent event)
	{
		MistSound.onSourceStarted(event.getSound(), event.getChannel());
	}

	@SubscribeEvent
	public static void onPlayStreamingSource(PlayStreamingSourceEvent event)
	{
		MistSound.onSourceStarted(event.getSound(), event.getChannel());
	}
}

/*
 * File updated ~ 20 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.aviar.client;

import leaf.cosmere.aviar.common.Aviar;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = Aviar.MODID, value = Dist.CLIENT)
public class AviarForgeClientEvents
{
	@SubscribeEvent
	public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event)
	{
		//entity ids mean nothing on the next server
		HostileTargets.clear();
	}
}

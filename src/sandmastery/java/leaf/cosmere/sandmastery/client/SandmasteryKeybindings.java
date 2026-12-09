package leaf.cosmere.sandmastery.client;

import leaf.cosmere.client.PowerKeyMappings;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.registries.SandmasteryManifestations;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(value = Dist.CLIENT, modid = Sandmastery.MODID)
public class SandmasteryKeybindings
{

	public static KeyMapping SANDMASTERY_LAUNCH;
	public static KeyMapping SANDMASTERY_ELEVATE;
	public static KeyMapping SANDMASTERY_STRIKE;
	public static KeyMapping SANDMASTERY_PLATFORM;
	public static KeyMapping SANDMASTERY_BOOST;

	@SubscribeEvent
	public static void register(RegisterKeyMappingsEvent event)
	{
		SANDMASTERY_LAUNCH = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_LAUNCH);
		SANDMASTERY_ELEVATE = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_ELEVATE);
		SANDMASTERY_STRIKE = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_STRIKE);
		SANDMASTERY_PLATFORM = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_PLATFORM);
		SANDMASTERY_BOOST = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_BOOST);
	}
}

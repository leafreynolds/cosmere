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
	public static KeyMapping SANDMASTERY_WALL;
	public static KeyMapping SANDMASTERY_SHIELD;
	public static KeyMapping SANDMASTERY_BUILDING;
	public static KeyMapping SANDMASTERY_DECOY;

	@SubscribeEvent
	public static void register(RegisterKeyMappingsEvent event)
	{
		SANDMASTERY_LAUNCH = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_LAUNCH);
		SANDMASTERY_ELEVATE = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_ELEVATE);
		SANDMASTERY_STRIKE = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_STRIKE);
		SANDMASTERY_PLATFORM = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_PLATFORM);
		SANDMASTERY_BOOST = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_BOOST);
		SANDMASTERY_WALL = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_WALL);
		SANDMASTERY_SHIELD = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_SHIELD);
		SANDMASTERY_BUILDING = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_BUILDING);
		SANDMASTERY_DECOY = PowerKeyMappings.register(event, SandmasteryManifestations.KEY_DECOY);
	}
}

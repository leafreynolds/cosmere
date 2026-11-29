package leaf.cosmere.client.gui;

import leaf.cosmere.api.Manifestations;

import java.util.EnumMap;
import java.util.function.Supplier;

public class SpiritwebRegistry
{
	private static volatile SpiritwebRegistry INSTANCE = new SpiritwebRegistry();
	private final EnumMap<Manifestations.ManifestationTypes, Supplier<CosmereScreen>> manifestationScreenMap = new EnumMap<>(Manifestations.ManifestationTypes.class);

	public static SpiritwebRegistry getInstance()
	{
		return INSTANCE;
	}

	public void register(Manifestations.ManifestationTypes maniType, Supplier<CosmereScreen> subScreen)
	{
		manifestationScreenMap.put(maniType, subScreen);
	}

	public EnumMap<Manifestations.ManifestationTypes, Supplier<CosmereScreen>> getManifestationScreenMap()
	{
		return manifestationScreenMap;
	}

	public void clear()
	{
		manifestationScreenMap.clear();
	}
}

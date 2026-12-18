package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.PlacementModifierTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.PlacementModifierTypeRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.worldgen.ClearOfOathgatesPlacement;
import leaf.cosmere.surgebinding.common.worldgen.InChunkPlacement;

public class SurgebindingPlacements
{
	public static final PlacementModifierTypeDeferredRegister PLACEMENTS =
			new PlacementModifierTypeDeferredRegister(Surgebinding.MODID);

	public static final PlacementModifierTypeRegistryObject<InChunkPlacement> IN_CHUNK =
			PLACEMENTS.registerCodec("in_chunk", () -> InChunkPlacement.CODEC);
	public static final PlacementModifierTypeRegistryObject<ClearOfOathgatesPlacement> CLEAR_OF_OATHGATES =
			PLACEMENTS.registerCodec("clear_of_oathgates", () -> ClearOfOathgatesPlacement.CODEC);
}

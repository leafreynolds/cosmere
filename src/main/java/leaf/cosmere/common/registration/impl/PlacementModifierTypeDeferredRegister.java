package leaf.cosmere.common.registration.impl;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.function.Supplier;

public class PlacementModifierTypeDeferredRegister extends WrappedDeferredRegister<PlacementModifierType<?>>
{
	public PlacementModifierTypeDeferredRegister(String modid)
	{
		super(modid, Registries.PLACEMENT_MODIFIER_TYPE);
	}

	public <PLACEMENT extends PlacementModifier> PlacementModifierTypeRegistryObject<PLACEMENT> register(String name,
			Supplier<? extends PlacementModifierType<PLACEMENT>> sup)
	{
		return register(name, sup, PlacementModifierTypeRegistryObject::new);
	}

	public <PLACEMENT extends PlacementModifier> PlacementModifierTypeRegistryObject<PLACEMENT> registerCodec(String name,
			Supplier<MapCodec<PLACEMENT>> codec)
	{
		return register(name, () -> () -> codec.get());
	}
}

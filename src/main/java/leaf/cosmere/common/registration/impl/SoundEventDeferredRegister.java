package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.function.Supplier;

public class SoundEventDeferredRegister extends WrappedDeferredRegister<SoundEvent>
{
	public SoundEventDeferredRegister(String modid)
	{
		super(modid, Registries.SOUND_EVENT);
	}

	public SoundEventRegistryObject register(String name, Supplier<? extends SoundEvent> sup)
	{
		return register(name, sup, SoundEventRegistryObject::new);
	}

	//named to match its sounds.json entry
	public SoundEventRegistryObject register(String name)
	{
		return register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(modid, name)));
	}
}

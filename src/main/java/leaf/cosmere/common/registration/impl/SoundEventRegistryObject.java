package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedRegistryObject;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

public class SoundEventRegistryObject extends WrappedRegistryObject<SoundEvent>
{
	private final DeferredHolder<SoundEvent, SoundEvent> holder;

	public SoundEventRegistryObject(DeferredHolder<SoundEvent, SoundEvent> registryObject)
	{
		super(registryObject);
		this.holder = registryObject;
	}

	//vanilla wants a holder for these
	public Holder<SoundEvent> holder()
	{
		return holder;
	}
}

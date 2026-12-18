package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.SoundEventDeferredRegister;
import leaf.cosmere.common.registration.impl.SoundEventRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;

public class SurgebindingSounds
{
	public static final SoundEventDeferredRegister SOUND_EVENTS = new SoundEventDeferredRegister(Surgebinding.MODID);

	public static final SoundEventRegistryObject HIGHSTORM_ROAR = SOUND_EVENTS.register("highstorm.roar");
	public static final SoundEventRegistryObject HIGHSTORM_WIND = SOUND_EVENTS.register("highstorm.wind");
	public static final SoundEventRegistryObject HIGHSTORM_DISTANT_THUNDER =
			SOUND_EVENTS.register("highstorm.distant_thunder");
}

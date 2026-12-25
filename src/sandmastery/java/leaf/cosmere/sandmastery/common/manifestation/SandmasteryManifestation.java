/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.manifestation;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.registries.SandmasteryAttributes;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

//sand mastery doesn't use modes: ribbons are allocated in its own screen and the submodule ticks the powers
public class SandmasteryManifestation extends Manifestation
{
	protected final Taldain.Mastery mastery;

	public SandmasteryManifestation(Taldain.Mastery mastery)
	{
		super(Manifestations.ManifestationTypes.SANDMASTERY);
		this.mastery = mastery;
	}

	@Override
	public int getPowerID()
	{
		return mastery.getID();
	}

	public Taldain.Mastery getMastery()
	{
		return mastery;
	}

	@Override
	public int getModeModifier(ISpiritweb data, Manifestation manifestation, int requestedModifier)
	{
		return 0;
	}

	// true while this power is working this tick, which pulls its ribbons out of the defensive field
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return false;
	}

	// n is the ribbons doing the work: the ones allocated plus any booster share
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
	}

	// runs every tick whether or not ribbons are allocated, so a power can tidy up after its ribbons are taken away
	public void tickAlways(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
	}

	@Override
	public Holder<Attribute> getAttribute()
	{
		return SandmasteryAttributes.RIBBONS.getHolder();
	}
}

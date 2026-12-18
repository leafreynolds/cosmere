/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.minecraft.resources.ResourceLocation;

import java.util.*;

//the identities and planets a spender can draw from, based on bonds, spikes and duralumin
public final class AccessList
{
	private final Set<UUID> identities = new HashSet<>();
	private final Map<UUID, Set<ResourceLocation>> identityPowers = new HashMap<>();
	private final EnumSet<Planet> planets = EnumSet.noneOf(Planet.class);
	private final Set<String> anyIdentityFor = new HashSet<>();

	public AccessList addIdentity(UUID identity)
	{
		identities.add(identity);
		return this;
	}

	//only charge keyed to them and bound to this power, like a spike that stole one of someone's feruchemical metals
	public AccessList addIdentityFor(UUID identity, ResourceLocation power)
	{
		identityPowers.computeIfAbsent(identity, id -> new HashSet<>()).add(power);
		return this;
	}

	public AccessList addPlanet(Planet planet)
	{
		planets.add(planet);
		return this;
	}

	//keyed investiture of this power namespace opens to us whoever it's keyed to.
	//like a blank identity feruchemist tapping others' metalminds if they have the related power
	public AccessList allowAnyIdentityFor(String powerNamespace)
	{
		anyIdentityFor.add(powerNamespace);
		return this;
	}

	public Set<UUID> identities()
	{
		return Set.copyOf(identities);
	}

	public Set<Planet> planets()
	{
		return planets.clone();
	}

	//no identity, one of ours or one we have for this power,
	//and no planet or one we're connected to
	public boolean canAccess(InvestitureKey key)
	{
		boolean identityOk =
				key.identity().map(identities::contains).orElse(true)
						|| key.identity().flatMap(id -> key.power().map(power -> identityPowers.getOrDefault(id, Set.of()).contains(power))).orElse(false)
						|| key.power().map(power -> anyIdentityFor.contains(power.getNamespace())).orElse(false);

		boolean planetOk = key.planet().map(planets::contains).orElse(true);

		return identityOk && planetOk;
	}
}

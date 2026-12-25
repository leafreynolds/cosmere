/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.Planet;
import leaf.cosmere.api.investiture.ShardSet;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

//feruchemical charge lives in main so allomancy compounding and hemalurgy spikes can use it without feruchemy installed
//I realize that's a little bit weird.
public final class FeruchemyCharge
{
	//what one mode level of storing or tapping moves each second
	public static final double BEU_PER_MODE_SECOND = 0.03;

	private FeruchemyCharge()
	{
	}

	public static ResourceLocation powerId(Metals.MetalType metal)
	{
		//works when feruchemy isn't installed
		return ResourceLocation.fromNamespaceAndPath(Manifestations.ManifestationTypes.FERUCHEMY.getName(), metal.getName());
	}

	public static InvestitureKey key(Metals.MetalType metal, Optional<UUID> identity)
	{
		return new InvestitureKey(ShardSet.HARMONY, Optional.of(Planet.SCADRIAL), identity, Optional.of(powerId(metal)));
	}

	public static boolean isChargeFor(InvestitureKey key, Metals.MetalType metal)
	{
		return key.power().map(power -> power.equals(powerId(metal))).orElse(false);
	}

	//storing makes charge keyed to the feruchemist,
	// unless they're storing identity at the same time
	public static Optional<UUID> identityWhenStoring(Player player, Metals.MetalType metal)
	{
		if (metal != Metals.MetalType.ALUMINUM && isStoringIdentity(player))
		{
			return Optional.empty();
		}
		return Optional.of(player.getUUID());
	}

	public static boolean isStoringIdentity(Player player)
	{
		Manifestation aluminum = Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(Metals.MetalType.ALUMINUM.getID());
		return SpiritwebCapability.get(player).map(spiritweb -> aluminum.getMode(spiritweb) > 0).orElse(false);
	}

	//positive amounts store into metalminds, negative taps them, all or nothing either way
	//amounts are in InvestitureUnits
	public static boolean adjust(ISpiritweb data, Metals.MetalType metal, long amount, boolean doAdjust)
	{
		return data.getLiving() instanceof Player player && adjust(player, metal, amount, doAdjust);
	}

	public static boolean adjust(Player player, Metals.MetalType metal, long amount, boolean doAdjust)
	{
		if (amount == 0)
		{
			return true;
		}

		PlayerSpender spender = new PlayerSpender(player);
		long units = Math.abs(amount);

		if (amount > 0)
		{
			InvestitureKey key = key(metal, identityWhenStoring(player, metal));
			return doAdjust
			       ? InvestiturePayments.store(spender, key, units)
			       : InvestiturePayments.canStore(spender, key, units);
		}

		return doAdjust
		       ? InvestiturePayments.pay(spender, units, key -> isChargeFor(key, metal))
		       : InvestiturePayments.canPay(spender, units, key -> isChargeFor(key, metal));
	}
}

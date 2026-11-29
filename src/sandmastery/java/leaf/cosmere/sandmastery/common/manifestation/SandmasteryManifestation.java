/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.manifestation;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.investiture.AccessList;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.ISpender;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.investiture.InvestiturePayments;
import leaf.cosmere.common.investiture.PlayerSpender;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.diem.DiemProgression;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.investiture.SandPouchInvestitureStore;
import leaf.cosmere.sandmastery.common.registries.SandmasteryAttributes;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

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

	@Override
	public int modeMin(ISpiritweb data)
	{
		return 0;
	}

	@Override
	public int modeMax(ISpiritweb data)
	{
		return (int) data.getSelectedManifestation().getStrength(data, false);
	}

	@Override
	public int getModeModifier(ISpiritweb data, Manifestation manifestation, int requestedModifier)
	{
		SpiritwebCapability playerSpiritweb = (SpiritwebCapability) data;
		SandmasterySpiritwebSubmodule submodule = (SandmasterySpiritwebSubmodule) playerSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SANDMASTERY);
		sanityCheckRibbons(data); //todo: find a better way of doing this, I don't want to loop over the manifestations every time
		requestedModifier *= ((SandmasteryManifestation) manifestation).getRibbonsPerLevel(data);
		if (requestedModifier > 0)
		{
			if (manifestation.getMode(data) >= modeMax(data))
			{
				return 0;
			}
			return submodule.requstRibbons(data, this, requestedModifier);
		}
		else if (requestedModifier < 0)
		{
			if (manifestation.getMode(data) <= modeMin(data))
			{
				return 0;
			}
			return -submodule.returnRibbons(data, this, -requestedModifier); // function expects the number of returned ribbons to be positive, and returns the number of ribbons returned as a positive integer.
		}
		return requestedModifier;
	}

	public void sanityCheckRibbons(ISpiritweb data)
	{
		int ribbons = 0;
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			if (manifestation.getManifestationType() == Manifestations.ManifestationTypes.SANDMASTERY)
			{
				ribbons += data.getMode(manifestation);
			}
		}
		SpiritwebCapability playerSpiritweb = (SpiritwebCapability) data;
		SandmasterySpiritwebSubmodule submodule = (SandmasterySpiritwebSubmodule) playerSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SANDMASTERY);
		if (ribbons != submodule.getUsedRibbons())
		{
			submodule.setUsedRibbons(ribbons);
		}
	}

	public int getRibbonsPerLevel(ISpiritweb data)
	{
		return 1;
	}

	protected boolean notEnoughChargedSand(ISpiritweb data)
	{
		if (data.getLiving() instanceof Player player)
		{
			ISpender spender = pouchSpender(player);
			if (spender.reachableStores().isEmpty())
			{
				return true;
			}

			// only whole layers are paid for, the remainder carries over as debt
			return !InvestiturePayments.canPay(spender, chargeOwedNow(data), SandCharge::isSandCharge);
		}
		return true;
	}

	public void useChargedSand(ISpiritweb data)
	{
		if (data.getLiving() instanceof Player player)
		{
			SandmasterySpiritwebSubmodule submodule = SandmasterySpiritwebSubmodule.get(data);
			long owed = chargeOwedNow(data);
			submodule.setChargeDebt(submodule.getChargeDebt() + getSandCost(data) - owed);

			int spent = 0;
			if (owed > 0 && InvestiturePayments.pay(pouchSpender(player), owed, SandCharge::isSandCharge))
			{
				spent = SandCharge.toLayerTenths(owed);
			}
			DiemProgression.addPracticeXp(data, spent);
			if (player instanceof ServerPlayer serverPlayer)
			{
				DiemTrials.onSandSpent(serverPlayer, spent);
			}
		}
	}

	// charge to take from the pouches this tick: the cost plus any debt, rounded down to whole layers
	private long chargeOwedNow(ISpiritweb data)
	{
		long debt = SandmasterySpiritwebSubmodule.get(data).getChargeDebt() + getSandCost(data);
		return debt - debt % SandCharge.UNITS_PER_LAYER;
	}

	private static ISpender pouchSpender(Player player)
	{
		final PlayerSpender carried = new PlayerSpender(player);
		final List<IInvestitureStore> pouches = carried.reachableStores().stream()
				.filter(store -> store instanceof SandPouchInvestitureStore)
				.toList();
		return new ISpender()
		{
			@Override
			public AccessList access()
			{
				return carried.access();
			}

			@Override
			public List<IInvestitureStore> reachableStores()
			{
				return pouches;
			}

			@Override
			public Level level()
			{
				return carried.level();
			}

			@Override
			public Vec3 position()
			{
				return carried.position();
			}
		};
	}

	//BEU per block of height above the ground
	protected double getBaseCostBeu()
	{
		return 0.01;
	}

	//in InvestitureUnits
	public long getSandCost(ISpiritweb data)
	{
		final int height = MiscHelper.distanceFromGround(data.getLiving());
		if (height < 0)
		{
			//over the void, too costly to use at all
			return Long.MAX_VALUE / 4;
		}
		return InvestitureUnits.fromBeu(height * getBaseCostBeu() * SandmasteryConfigs.SERVER.CHARGE_COST_MULTIPLIER.get());
	}

	//water follows how much sand was used
	public int getHydrationCost(ISpiritweb data)
	{
		return (int) Math.round(SandCharge.toLayerTenths(getSandCost(data)) * SandmasteryConfigs.SERVER.HYDRATION_COST_MULTIPLIER.get());
	}

	@Override
	public Holder<Attribute> getAttribute()
	{
		return SandmasteryAttributes.RIBBONS.getHolder();
	}

}

/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.manifestation;

import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.cosmereEffect.CosmereEffect;
import leaf.cosmere.api.cosmereEffect.CosmereEffectInstance;
import leaf.cosmere.api.helpers.EffectsHelper;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.feruchemy.client.utils.FeruchemyChargeThread;
import leaf.cosmere.feruchemy.common.registries.FeruchemyEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.EnumMap;

public class FeruchemyManifestation extends Manifestation implements IHasMetalType
{
	private static final EnumMap<Metals.MetalType, Double> metalmindChargesMap = new EnumMap<>(Metals.MetalType.class);
	private static final EnumMap<Metals.MetalType, Double> metalmindMaxChargesMap = new EnumMap<>(Metals.MetalType.class);
	protected final Metals.MetalType metalType;

	public FeruchemyManifestation(Metals.MetalType metalType)
	{
		super(Manifestations.ManifestationTypes.FERUCHEMY);
		this.metalType = metalType;
	}

	@Override
	public int getPowerID()
	{
		return metalType.getID();
	}

	@Override
	public Metals.MetalType getMetalType()
	{
		return this.metalType;
	}

	@Override
	public boolean modeWraps(ISpiritweb data)
	{
		return false;
	}

	//storing is positive, eg adding to store
	@Override
	public int modeMax(ISpiritweb data)
	{
		final double strength = getStrength(data, false);
		return Mth.floor(strength / 3);
	}

	//tapping is negative, eg taking from store
	@Override
	public int modeMin(ISpiritweb data)
	{
		final double strength = getStrength(data, false);
		return -(Mth.floor(strength));
	}

	@Override
	public void onModeChange(ISpiritweb data, int lastMode)
	{
		super.onModeChange(data, lastMode);

		if (getMode(data) == 0)
		{
			//todo check if removing effects on mode change is wise. May be better to let them run out as they have already "paid" for them.
			final LivingEntity effectSource = data.getLiving();
			data.removeEffect(EffectsHelper.getEffectUUID(getStoringEffect(), effectSource));
			data.removeEffect(EffectsHelper.getEffectUUID(getTappingEffect(), effectSource));
		}
	}

	@OnlyIn(Dist.CLIENT)
	private void collectMenuInfo()
	{
		if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.tickCount % 2 == 1)    // only do on odd tick
		{
			metalmindChargesMap.clear();
			metalmindChargesMap.putAll(FeruchemyChargeThread.getInstance().getCharges());

			metalmindMaxChargesMap.clear();
			metalmindMaxChargesMap.putAll(FeruchemyChargeThread.getInstance().getMaximumCharges());
		}
	}

	@Override
	public int getInvestitureRemaining(ISpiritweb spiritweb)
	{
		collectMenuInfo();
		return (int) Math.floor(metalmindChargesMap.getOrDefault(metalType, 0d));
	}

	@Override
	public float getInvestitureHud(ISpiritweb spiritweb)
	{
		collectMenuInfo();
		double maximum = metalmindMaxChargesMap.getOrDefault(metalType, 0d);
		double charge = metalmindChargesMap.getOrDefault(metalType, 0d);
		if (maximum <= 0)
		{
			return 0.f;
		}
		return (float) (charge / maximum);
	}

	protected CosmereEffect getTappingEffect()
	{
		return FeruchemyEffects.TAPPING_EFFECTS.get(this.metalType).get();
	}

	protected CosmereEffect getStoringEffect()
	{
		return FeruchemyEffects.STORING_EFFECTS.get(this.metalType).get();
	}

	public boolean isStoring(ISpiritweb data)
	{
		return getMode(data) > 0;
	}

	public boolean isTapping(ISpiritweb data)
	{
		return getMode(data) < 0;
	}

	public boolean canAfford(ISpiritweb data, boolean simulate)
	{
		long adjustAmount = InvestitureUnits.fromBeu(getCost(data) * FeruchemyCharge.BEU_PER_MODE_SECOND);
		if (FeruchemyCharge.adjust(data, metalType, adjustAmount, !simulate))
		{
			return true;
		}

		if (!simulate)
		{
			final int mode = getMode(data);
			if (mode < 0)
			{
				//move towards turning off feruchemy.
				data.setMode(this, mode + 1);
			}
		}

		return false;
	}

	//in mode levels, scaled by FeruchemyCharge.BEU_PER_MODE_SECOND when paid
	public int getCost(ISpiritweb data)
	{
		int mode = data.getMode(this);

		// if we are tapping
		//check if there is charges to tap
		if (mode < 0)
		{
			//wanting to tap
			//get cost
			return mode >= -modeMax(data) ? mode : -(Mth.abs(Mth.floor(Math.pow(Mth.abs(mode), 1.5d))));
		}
		//if we are storing
		//check if there is space to store
		else if (mode > 0)
		{
			return mode;
		}
		return 0;
	}


	@Override
	public boolean tick(ISpiritweb data)
	{
		//don't check every tick.
		LivingEntity livingEntity = data.getLiving();

		int mode = getMode(data);

		if ((!isActiveTick(data)) || mode == 0)
		{
			//if not active tick, or mode is off
			return false;
		}

		if (canAfford(data, false))//success
		{
			applyEffectTick(data);
			//todo, move to config so that players can choose how high tap rate needs to be to be picked up by sculk
			return isTapping(data) && mode < -4;
		}
		return false;
	}

	@Override
	public void applyEffectTick(ISpiritweb data)
	{
		int mode = getMode(data);
		CosmereEffect effect = getEffect(mode);
		CosmereEffectInstance currentEffect = EffectsHelper.getNewEffect(effect, data.getLiving(), Math.abs(mode));//todo check this strength

		data.addEffect(currentEffect);
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public AbstractWidget getInfoBlock()
	{
		return null;
	}

	protected CosmereEffect getEffect(int mode)
	{
		if (mode == 0)
		{
			return null;
		}
		else if (mode < 0)
		{
			return getTappingEffect();
		}
		else
		{
			return getStoringEffect();
		}

	}

}

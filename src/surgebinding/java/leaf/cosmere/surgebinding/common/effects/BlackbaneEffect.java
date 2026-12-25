package leaf.cosmere.surgebinding.common.effects;

import leaf.cosmere.surgebinding.common.registries.SurgebindingDamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

//blackbane poison doesn't stop at the last heart
public class BlackbaneEffect extends MobEffect
{
	//ticks between hits at the weakest strength, halved per level
	public static final int INTERVAL = 25;

	public BlackbaneEffect(MobEffectCategory category, int colour)
	{
		super(category, colour);
	}

	@Override
	public boolean applyEffectTick(LivingEntity entity, int amplifier)
	{
		entity.hurt(SurgebindingDamageTypes.source(entity.level(), SurgebindingDamageTypes.BLACKBANE), 1f);
		return true;
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier)
	{
		final int interval = INTERVAL >> amplifier;
		return interval <= 0 || duration % interval == 0;
	}
}

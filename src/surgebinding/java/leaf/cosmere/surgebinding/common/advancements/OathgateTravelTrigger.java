package leaf.cosmere.surgebinding.common.advancements;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.surgebinding.common.registries.SurgebindingCriteria;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

//a player traveled through an oathgate
public class OathgateTravelTrigger extends SimpleCriterionTrigger<OathgateTravelTrigger.TriggerInstance>
{
	@Override
	public Codec<TriggerInstance> codec()
	{
		return TriggerInstance.CODEC;
	}

	public void trigger(ServerPlayer player, boolean crossedRealms)
	{
		trigger(player, instance -> instance.matches(crossedRealms));
	}

	public record TriggerInstance(Optional<ContextAwarePredicate> player, Optional<Boolean> crossedRealms)
			implements SimpleCriterionTrigger.SimpleInstance
	{
		public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
				Codec.BOOL.optionalFieldOf("crossed_realms").forGetter(TriggerInstance::crossedRealms)
		).apply(i, TriggerInstance::new));

		public static Criterion<TriggerInstance> travelled()
		{
			return SurgebindingCriteria.OATHGATE_TRAVEL.get()
					.createCriterion(new TriggerInstance(Optional.empty(), Optional.empty()));
		}

		public static Criterion<TriggerInstance> crossed()
		{
			return SurgebindingCriteria.OATHGATE_TRAVEL.get()
					.createCriterion(new TriggerInstance(Optional.empty(), Optional.of(true)));
		}

		public boolean matches(boolean crossed)
		{
			return crossedRealms.map(c -> c == crossed).orElse(true);
		}
	}
}

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class SurgebindingDamageTypes
{
	public static final ResourceKey<DamageType> HIGHSTORM =
			ResourceKey.create(Registries.DAMAGE_TYPE, Surgebinding.rl("highstorm"));

	public static final ResourceKey<DamageType> BLACKBANE =
			ResourceKey.create(Registries.DAMAGE_TYPE, Surgebinding.rl("blackbane"));

	public static final List<ResourceKey<DamageType>> ALL = List.of(HIGHSTORM, BLACKBANE);

	private SurgebindingDamageTypes()
	{
	}

	//death messages read death.attack.<msg id>
	public static String msgId(ResourceKey<DamageType> key)
	{
		return key.location().getNamespace() + "." + key.location().getPath();
	}

	public static DamageSource source(Level level, ResourceKey<DamageType> key)
	{
		return new DamageSource(level.registryAccess()
				.registryOrThrow(Registries.DAMAGE_TYPE)
				.getHolderOrThrow(key));
	}

	//knockback pushes away from this spot
	public static DamageSource source(Level level, ResourceKey<DamageType> key, Vec3 from)
	{
		return new DamageSource(level.registryAccess()
				.registryOrThrow(Registries.DAMAGE_TYPE)
				.getHolderOrThrow(key), from);
	}
}

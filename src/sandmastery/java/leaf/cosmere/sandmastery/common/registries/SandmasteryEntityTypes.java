/*
 * File updated ~ 8 - 10 - 2022 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.registries;

import leaf.cosmere.common.registration.impl.EntityTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.EntityTypeRegistryObject;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.entities.DiemTargetEntity;
import leaf.cosmere.sandmastery.common.entities.SandDecoyEntity;
import leaf.cosmere.sandmastery.common.entities.SandProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class SandmasteryEntityTypes
{
	public static final EntityTypeDeferredRegister ENTITY_TYPES = new EntityTypeDeferredRegister(Sandmastery.MODID);

	public static final EntityTypeRegistryObject<SandProjectile> SAND_PROJECTILE =
			ENTITY_TYPES.register(
					"coin_projectile",
					EntityType.Builder.<SandProjectile>of(SandProjectile::new, MobCategory.MISC)
							.sized(0.5F, 0.5F)
							.clientTrackingRange(4)
							.updateInterval(20));

	public static final EntityTypeRegistryObject<DiemTargetEntity> DIEM_TARGET =
			ENTITY_TYPES.register(
					"diem_target",
					EntityType.Builder.<DiemTargetEntity>of(DiemTargetEntity::new, MobCategory.MISC)
							.sized(1F, 1F)
							.noSave()
							.clientTrackingRange(8)
							.updateInterval(1));

	public static final EntityTypeRegistryObject<SandDecoyEntity> SAND_DECOY =
			ENTITY_TYPES.register(
					"sand_decoy",
					EntityType.Builder.<SandDecoyEntity>of(SandDecoyEntity::new, MobCategory.MISC)
							.sized(0.6F, 1.8F)
							.noSave()
							.clientTrackingRange(8)
							.updateInterval(2));
}

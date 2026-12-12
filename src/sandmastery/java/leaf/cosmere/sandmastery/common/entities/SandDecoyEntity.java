package leaf.cosmere.sandmastery.common.entities;

import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.registries.SandmasteryEntityTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

//a sandmaster's double made of sand: walks off the way they looked, draws the eyes of mobs hunting them, and falls apart at a touch
public class SandDecoyEntity extends PathfinderMob
{
	@Nullable
	private UUID owner;
	private int lifetime;

	public SandDecoyEntity(EntityType<? extends SandDecoyEntity> type, Level level)
	{
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes()
	{
		return createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.MOVEMENT_SPEED, 0.3);
	}

	public static SandDecoyEntity cast(Player owner, int lifetime)
	{
		SandDecoyEntity decoy = new SandDecoyEntity(SandmasteryEntityTypes.SAND_DECOY.get(), owner.level());
		Vec3 ahead = owner.getLookAngle().multiply(1, 0, 1).normalize();
		Vec3 start = owner.position().add(ahead);
		decoy.moveTo(start.x, start.y, start.z, owner.getYRot(), 0);
		decoy.owner = owner.getUUID();
		decoy.lifetime = lifetime;
		owner.level().addFreshEntity(decoy);
		Vec3 walkTo = owner.position().add(ahead.scale(5));
		decoy.getNavigation().moveTo(walkTo.x, walkTo.y, walkTo.z, 1.0);
		return decoy;
	}

	@Override
	public void tick()
	{
		super.tick();
		if (level().isClientSide)
		{
			return;
		}
		if (--lifetime <= 0 || !ownerStillHoldsMe())
		{
			collapse();
			return;
		}
		if (tickCount % 20 == 1)
		{
			drawAggro();
		}
	}

	//the owner lets go by taking the Decoy ribbons away or sending out another
	private boolean ownerStillHoldsMe()
	{
		Player player = owner == null ? null : level().getPlayerByUUID(owner);
		return player != null && SpiritwebCapability.get(player)
				.map(spiritweb -> getUUID().equals(SandmasterySpiritwebSubmodule.get(spiritweb).getDecoy()))
				.orElse(false);
	}

	private void drawAggro()
	{
		Player player = owner == null ? null : level().getPlayerByUUID(owner);
		if (player == null)
		{
			return;
		}
		for (Mob mob : level().getEntitiesOfClass(Mob.class, new AABB(blockPosition()).inflate(16), mob -> mob.getTarget() == player))
		{
			mob.setTarget(this);
		}
	}

	public void collapse()
	{
		if (level() instanceof ServerLevel serverLevel)
		{
			serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock().defaultBlockState()),
					getX(), getY() + getBbHeight() / 2, getZ(), 40, 0.3, 0.6, 0.3, 0.05);
			serverLevel.playSound(null, blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
		}
		discard();
	}

	@Override
	public boolean hurt(DamageSource source, float amount)
	{
		if (!level().isClientSide && !isRemoved())
		{
			collapse();
		}
		return true;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source)
	{
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer)
	{
		return false;
	}
}

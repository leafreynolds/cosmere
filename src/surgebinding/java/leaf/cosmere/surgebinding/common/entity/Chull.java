/*
 * File updated ~ 8 - 11 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityDimensions;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.NotNull;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class Chull extends AbstractChestedHorse
{
	public Chull(EntityType<? extends Chull> pEntityType, Level pLevel)
	{
		super(pEntityType, pLevel);
	}

	public static AttributeSupplier.Builder createAttributes()
	{
		return Monster.createMonsterAttributes()
				.add(Attributes.MOVEMENT_SPEED, (double) 0.35F)
				.add(Attributes.FOLLOW_RANGE, 12.0D)
				.add(Attributes.MAX_HEALTH, 24.0D)
				.add(Attributes.JUMP_STRENGTH, 0.1D)
				.add(Attributes.ATTACK_DAMAGE, 5.0D);
	}

	public boolean canMate(Animal pOtherAnimal)
	{
		if (pOtherAnimal != this && pOtherAnimal instanceof Chull otherChull)
		{
			return this.canParent() && otherChull.canParent();
		}

		return false;
	}

	//rosharan fodder
	@Override
	public boolean isFood(@NotNull ItemStack stack)
	{
		return stack.is(SurgebindingTags.Items.CHULL_FOOD);
	}

	@Override
	protected void addBehaviourGoals()
	{
		super.addBehaviourGoals();
		this.goalSelector.addGoal(3, new TemptGoal(this, 1.25, stack -> stack.is(SurgebindingTags.Items.CHULL_FOOD), false));
	}

	//rockbuds and lavis breed tame chulls
	@Override
	protected boolean handleEating(@NotNull Player player, @NotNull ItemStack stack)
	{
		if (!stack.is(SurgebindingTags.Items.CHULL_FOOD))
		{
			return super.handleEating(player, stack);
		}
		final boolean grass = stack.is(SurgebindingBlocks.ROSHARAN_GRASS.asItem());
		boolean ate = false;
		if (getHealth() < getMaxHealth())
		{
			heal(grass ? 1f : 3f);
			ate = true;
		}
		if (isBaby())
		{
			level().addParticle(ParticleTypes.HAPPY_VILLAGER, getRandomX(1), getRandomY() + 0.5, getRandomZ(1), 0, 0, 0);
			if (!level().isClientSide)
			{
				ageUp(grass ? 20 : 60);
				ate = true;
			}
		}
		if (!grass && !level().isClientSide && isTamed() && getAge() == 0 && !isInLove())
		{
			setInLove(player);
			ate = true;
		}
		if (!isTamed() && getTemper() < getMaxTemper() && !level().isClientSide)
		{
			modifyTemper(grass ? 2 : 5);
			ate = true;
		}
		if (ate)
		{
			playSound(SoundEvents.HORSE_EAT, 1f, 0.7f);
			gameEvent(GameEvent.EAT);
		}
		return ate;
	}

	@Override
	public int getMaxSpawnClusterSize()
	{
		return 4;
	}

	@Nullable
	@Override
	public AgeableMob getBreedOffspring(ServerLevel pLevel, AgeableMob pOtherParent)
	{
		EntityType<? extends AbstractHorse> entitytype = SurgebindingEntityTypes.CHULL.getEntityType();
		AbstractHorse abstracthorse = entitytype.create(pLevel);
		this.setOffspringAttributes(pOtherParent, abstracthorse);

		//todo texture variants?

		return abstracthorse;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel pLevel, DamageSource pSource, boolean pRecentlyHit)
	{
		super.dropCustomDeathLoot(pLevel, pSource, pRecentlyHit);

		//chull chests??

		//gems?

		//this.getAge()

		//todo baby chulls drop chips, adults drop marks
	}

	@Override
	protected @NotNull Vec3 getPassengerAttachmentPoint(@NotNull Entity entity, @NotNull EntityDimensions dimensions, float partialTick)
	{
		final Vec3 seat = entity.getAttachments().get(EntityAttachment.VEHICLE, 0, entity.getYRot());
		return new Vec3(0, dimensions.height() * 0.5 - 1.1 + seat.y, 0);
	}

	@Override
	protected Vec3 getLeashOffset()
	{
		return new Vec3(0.0D, (double) this.getEyeHeight(Pose.STANDING), (double) (this.getBbWidth() * 0.25F));
	}

}

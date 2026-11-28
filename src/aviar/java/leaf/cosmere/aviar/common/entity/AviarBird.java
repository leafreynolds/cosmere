/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.common.entity;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.cosmereEffect.CosmereEffectInstance;
import leaf.cosmere.aviar.common.config.AviarConfigs;
import leaf.cosmere.aviar.common.registries.AviarAttributes;
import leaf.cosmere.aviar.common.registries.AviarEffects;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registry.AttributesRegistry;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LandOnOwnersShoulderGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;

public class AviarBird extends Parrot
{
	public static final String TAG_KNOCKED_OUT = "KnockedOut";
	public static final String TAG_RECOVERY = "RecoveryProgress";
	public static final String TAG_HOME = "HomePerch";

	//synced so clients can draw the knocked out pose
	private static final EntityDataAccessor<Boolean> DATA_KNOCKED_OUT =
			SynchedEntityData.defineId(AviarBird.class, EntityDataSerializers.BOOLEAN);

	private float recoveryProgress;
	@Nullable
	private GlobalPos homePerch;

	public AviarBird(EntityType<? extends Parrot> pEntityType, Level pLevel)
	{
		super(pEntityType, pLevel);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder)
	{
		super.defineSynchedData(builder);
		builder.define(DATA_KNOCKED_OUT, false);
	}

	public boolean isKnockedOut()
	{
		return entityData.get(DATA_KNOCKED_OUT);
	}

	public void knockOut()
	{
		entityData.set(DATA_KNOCKED_OUT, true);
		setHealth(1);
		recoveryProgress = 0;
		setTarget(null);
		getNavigation().stop();
		setInSittingPose(true);
		setOrderedToSit(true);
		clearFire();
	}

	public void recover()
	{
		entityData.set(DATA_KNOCKED_OUT, false);
		setHealth(getMaxHealth());
		recoveryProgress = 0;
		setOrderedToSit(true);
	}

	public float getRecoveryProgress()
	{
		return recoveryProgress;
	}

	public void setRecoveryProgress(float progress)
	{
		recoveryProgress = Math.clamp(progress, 0f, 1f);
	}

	//the last perch it sat on, kept through shoulders and perches as nbt
	public Optional<GlobalPos> getHomePerch()
	{
		return Optional.ofNullable(homePerch);
	}

	//only /kill gets past a knocked out aviar
	@Override
	public boolean isInvulnerableTo(DamageSource source)
	{
		if (isKnockedOut() && !source.is(DamageTypes.GENERIC_KILL))
		{
			return true;
		}
		return super.isInvulnerableTo(source);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag)
	{
		super.addAdditionalSaveData(tag);
		tag.putBoolean(TAG_KNOCKED_OUT, isKnockedOut());
		tag.putFloat(TAG_RECOVERY, recoveryProgress);
		if (homePerch != null)
		{
			AviarBirdTags.setHome(tag, homePerch);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag)
	{
		super.readAdditionalSaveData(tag);
		entityData.set(DATA_KNOCKED_OUT, tag.getBoolean(TAG_KNOCKED_OUT));
		setRecoveryProgress(tag.getFloat(TAG_RECOVERY));
		homePerch = AviarBirdTags.getHome(tag).orElse(null);
	}

	@Override
	protected void registerGoals()
	{
		super.registerGoals();
		//you have to pick up aviar to get them on your shoulder
		//they shouldn't do it on their own.
		this.goalSelector.removeAllGoals(g -> g instanceof LandOnOwnersShoulderGoal);
		this.goalSelector.addGoal(-1, new KnockedOutGoal());
		//adding breeding to aviar, though it just makes normal parrots.
		this.goalSelector.addGoal(1, new BreedGoal(this, 1.0D));
	}

	//don't waste rare patji fruit on breeding
	@Override
	public boolean isFood(ItemStack stack)
	{
		return stack.is(ItemTags.PARROT_FOOD);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand)
	{
		final ItemStack stack = player.getItemInHand(hand);

		if (isKnockedOut())
		{
			//unconscious birds can't be interacted with unless you're the owner or have food
			if (!isOwnedBy(player) || !isFood(stack))
			{
				return InteractionResult.PASS;
			}

			if (!level().isClientSide)
			{
				stack.consume(1, player);
				recover();
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}

		//vanilla toggles sitting before it checks for breeding food
		if (isTame() && isOwnedBy(player) && isFood(stack))
		{
			if (!level().isClientSide && getAge() == 0 && canFallInLove())
			{
				usePlayerItem(player, hand, stack);
				setInLove(player);
				return InteractionResult.SUCCESS;
			}

			if (level().isClientSide)
			{
				return InteractionResult.CONSUME;
			}
		}

		return super.mobInteract(player, hand);
	}

	@Override
	public boolean canMate(Animal other)
	{
		if (other == this || !(other instanceof AviarBird mate))
		{
			return false;
		}

		//a sitting bird can't fly over to its mate
		if (isOrderedToSit() || mate.isOrderedToSit())
		{
			return false;
		}

		return isInLove() && mate.isInLove();
	}

	//chicks are plain parrots, the aviar status comes from patji's fruit
	@Nullable
	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent)
	{
		final Parrot baby = EntityType.PARROT.create(level);
		if (baby == null)
		{
			return null;
		}

		final Variant variant = otherParent instanceof Parrot mate && random.nextBoolean()
		                        ? mate.getVariant()
		                        : getVariant();
		baby.setVariant(variant);

		if (getOwnerUUID() != null)
		{
			baby.setOwnerUUID(getOwnerUUID());
			baby.setTame(true, true);
		}

		return baby;
	}

	@Override
	public void tick()
	{
		super.tick();

		if (!level().isClientSide && isTame())
		{
			if (getY() < level().getMinBuildHeight())
			{
				rescueFromVoid();
				return;
			}

			//once a second is plenty for lava and walls
			if (isKnockedOut() && tickCount % 20 == 0)
			{
				AviarRescue.tickDowned(this);
			}
		}

		if (isKnockedOut())
		{
			return;
		}

		//only once per tick, offloaded to be on different ticks to other mods in suite
		final int tickOffset = Manifestations.ManifestationTypes.AVIAR.getID();
		if ((this.tickCount + tickOffset) % 20 != 0)
		{
			return;
		}

		final LivingEntity owner = this.getOwner();
		final double range = AviarConfigs.SERVER.AVIAR_BONUS_RANGE.get();

		if (owner == null || this.distanceTo(owner) > range)
		{
			return;
		}

		tickBond(owner, this.getVariant(), this.getStringUUID());
	}

	private void rescueFromVoid()
	{
		if (!isKnockedOut())
		{
			knockOut();
		}
		AviarRescue.rescue(this);
	}

	//a tamed bird goes home instead of dying. you're welcome.
	@Override
	protected void onBelowWorld()
	{
		if (isTame() && !level().isClientSide)
		{
			rescueFromVoid();
			return;
		}
		super.onBelowWorld();
	}

	public static void tickBond(LivingEntity livingEntity, Variant variant, String aviarUUID)
	{
		//if owner exists and has spiritweb
		SpiritwebCapability.get(livingEntity).ifPresent(data ->
		{
			final Holder<Attribute> attribute = switch (variant)
			{
				//todo decide on finalized attributes changed
				// note: I'm unsure if these are the same as the IDs in the previous version // Gerbagel
				default -> AttributesRegistry.COGNITIVE_CONCEALMENT.getHolder();
				case BLUE -> AttributesRegistry.COSMERE_FORTUNE.getHolder();
				case GREEN -> AttributesRegistry.XP_RATE_ATTRIBUTE.getHolder();
				case YELLOW_BLUE -> AttributesRegistry.DETERMINATION.getHolder();
				case GRAY -> AviarAttributes.HOSTILE_LIFE_SENSE.getHolder();
			};

			final double strength = AviarConfigs.SERVER.getBondStrength(variant);

			final CosmereEffectInstance effectInstance = CosmereEffectInstance.getOrCreateEffect(AviarEffects.AVIAR_BOND_EFFECT.get(), data, aviarUUID, 1);
			effectInstance.setDynamicAttribute(attribute, strength, AttributeModifier.Operation.ADD_VALUE);

			data.addEffect(effectInstance);
		});
	}

	private class KnockedOutGoal extends Goal
	{
		KnockedOutGoal()
		{
			setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
		}

		@Override
		public boolean canUse()
		{
			return isKnockedOut();
		}

		@Override
		public boolean canContinueToUse()
		{
			return isKnockedOut();
		}
	}
}

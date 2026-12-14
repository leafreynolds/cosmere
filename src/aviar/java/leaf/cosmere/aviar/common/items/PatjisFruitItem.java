/*
 * File updated ~ 5 - 6 - 2024 ~ Leaf
 */

package leaf.cosmere.aviar.common.items;

import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

public class PatjisFruitItem extends Item
{
	public PatjisFruitItem(Supplier<Item.Properties> property)
	{
		super(property.get());
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack itemStack, Player player, LivingEntity target, InteractionHand hand)
	{
		//if parrot or aviar
		if (hand == InteractionHand.MAIN_HAND && (target instanceof Parrot parrot))
		{
			if (!(parrot instanceof AviarBird))
			{
				if (!player.level().isClientSide)
				{
					//convert parrot to aviar
					AviarBird birb = AviarEntityTypes.AVIAR_ENTITY.get().create(target.level());

					if (birb == null)
					{
						return InteractionResult.FAIL;
					}

					//make it the same kind of parrot
					birb.restoreFrom(parrot);

					birb.moveTo(birb.getX(), birb.getY(), birb.getZ(), birb.getYRot(), birb.getXRot());
					birb.setDeltaMovement(parrot.getDeltaMovement());

					parrot.remove(Entity.RemovalReason.DISCARDED);
					birb.level().addFreshEntity(birb);

					//eating the fruit, then the investiture taking hold
					birb.playSound(SoundEvents.PARROT_EAT, 1.0F, 1.0F);
					birb.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.2F);

					//addParticle does nothing server side, it has to be sent
					if (birb.level() instanceof ServerLevel serverLevel)
					{
						serverLevel.sendParticles(
								ParticleTypes.HEART,
								birb.getX(), birb.getY(0.5D), birb.getZ(),
								5, 0.4D, 0.4D, 0.4D, 0.02D);
					}

					//consume leaves creative stacks alone
					itemStack.consume(1, player);
				}
				return InteractionResult.sidedSuccess(player.level().isClientSide);
			}

		}

		return InteractionResult.PASS;
	}
}

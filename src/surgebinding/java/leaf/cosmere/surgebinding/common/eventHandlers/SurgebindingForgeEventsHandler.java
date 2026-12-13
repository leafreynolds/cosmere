/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.helpers.CuriosHelper;
import leaf.cosmere.api.investiture.InvestitureEfficiencyEvent;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.commands.SurgebindingCommands;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.items.NightbloodItem;
import leaf.cosmere.surgebinding.common.items.ShardplateCurioItem;
import leaf.cosmere.surgebinding.common.manifestation.*;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttributes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.utils.ParticleHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class SurgebindingForgeEventsHandler
{
	//with wind and truth spoilers on, nightblood gives every surge while held
	//added here because the server config isn't loaded yet when items are registered
	@SubscribeEvent
	public static void onItemAttributeModifiers(ItemAttributeModifierEvent event)
	{
		if (!(event.getItemStack().getItem() instanceof NightbloodItem)
				|| !SurgebindingConfigs.SERVER.getConfigSpec().isLoaded()
				|| !SurgebindingConfigs.SERVER.NIGHTBLOOD_SPOILERS.get())
		{
			return;
		}
		for (Roshar.Surges surge : EnumUtils.SURGES)
		{
			event.addModifier(SurgebindingAttributes.SURGEBINDING_ATTRIBUTES.get(surge).getHolder(),
					new AttributeModifier(Surgebinding.rl("nightblood_" + surge.getName()), 5, AttributeModifier.Operation.ADD_VALUE),
					EquipmentSlotGroup.HAND);
		}
	}

	//a radiant's ideal sets how well they use rosharan light, wherever it's paid from
	@SubscribeEvent
	public static void onInvestitureEfficiency(InvestitureEfficiencyEvent event)
	{
		if (!Stormlight.isRosharan(event.getKey()))
		{
			return;
		}
		SpiritwebCapability.get(event.getEntity()).ifPresent(spiritweb ->
		{
			SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
			if (submodule != null && (submodule.isOathed() || submodule.surgesFromHonorblade()))
			{
				event.scale(submodule.stormlightEfficiency());
			}
		});
	}

/*
	//todo fix roshar not respecting sleep ??
	@SubscribeEvent
	public static void onSleepFinished(final SleepFinishedTimeEvent evt)
	{
		LevelAccessor levelAccessor = evt.getLevel();

		if (levelAccessor instanceof ServerLevel serverLevel)
		{
			long newTime = evt.getNewTime();

			ServerLevel level = serverLevel.getServer().getLevel(SurgebindingDimensions.ROSHAR_DIM_KEY);
			if (level != null)
			{
				evt.setTimeAddition(600);
			}
		}
	}*/

	@SubscribeEvent
	public static void onBlockInteract(PlayerInteractEvent.RightClickBlock event)
	{
		//right clicks fire once per hand, so only act on the main hand
		if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND)
		{
			return;
		}

		SurgeProgression.onBlockInteract(event);
		SurgeDivision.onBlockInteract(event);
		SurgeCohesion.onBlockInteract(event);
		SurgeTransformation.onBlockInteract(event);
	}

	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event)
	{
		SurgebindingCommands.register(event.getDispatcher());
	}

	@SubscribeEvent
	public static void onEntityInteract(PlayerInteractEvent.EntityInteract event)
	{
		if (!(event.getTarget() instanceof LivingEntity target) || event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND)
		{
			return;
		}

		SurgeProgression.onEntityInteract(event);
	}

	//Attack event happens first
	@SubscribeEvent
	public static void onLivingAttackEvent(LivingIncomingDamageEvent event)
	{
		if (event.isCanceled())
		{
			return;
		}

		SurgeGravitation.onLivingAttackEvent(event);
		SurgeDivision.onLivingAttackEvent(event);
		SurgeAdhesion.onLivingAttackEvent(event);
	}

	//after armour, enchantments and held light toughness, so it sees the damage that would really land
	@SubscribeEvent
	public static void onLivingDamage(LivingDamageEvent.Pre event)
	{
		SurgeGravitation.onLivingDamage(event);
	}

	@SubscribeEvent
	public static void onServerChatEvent(ServerChatEvent event)
	{
		SpiritwebCapability.get(event.getPlayer()).ifPresent(spiritweb ->
		{
			final ISpiritwebSubmodule submodule = spiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);
			if (submodule instanceof SurgebindingSpiritwebSubmodule surgebinding)
			{
				surgebinding.onChatMessageReceived(event);
			}
		});
	}

	//held light toughens the body, more tiers resist more
	//see sunlit man for related spoilers.
	@SubscribeEvent
	public static void onHeldLightToughness(LivingIncomingDamageEvent event)
	{
		LivingEntity entity = event.getEntity();
		if (entity.level().isClientSide || event.getAmount() <= 0)
		{
			return;
		}
		for (ResourceKey<DamageType> type : unprotectedDamageTypes)
		{
			if (event.getSource().is(type))
			{
				return;
			}
		}
		SpiritwebCapability.get(entity).ifPresent(spiritweb ->
		{
			if (spiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING) instanceof SurgebindingSpiritwebSubmodule surgebinding)
			{
				double resistance = surgebinding.damageResistance();
				if (resistance > 0)
				{
					event.setAmount((float) (event.getAmount() * (1 - resistance)));
				}
			}
		});
	}

	@SubscribeEvent
	public static void onLivingHurt(LivingIncomingDamageEvent event)
	{
		DamageSource source = event.getSource();

		LivingEntity entity = event.getEntity();

		// Skip if dead or no damage
		if (entity.level().isClientSide || event.getAmount() <= 0)
		{
			return;
		}
		// Skip if a damage type that bypasses Shardplate
		for (ResourceKey<DamageType> type : unprotectedDamageTypes)
		{
			if (source.is(type))
			{
				return;
			}
		}
		// Find the curio item that acts as armor
		ICuriosItemHandler sub = CuriosHelper.getCuriosHandler(entity).orElse(null);


		if (sub != null)
		{

			for (SlotResult slotResult : CuriosHelper.getSlotsWithItem(entity, SurgebindingItems.SHARDPLATE.asItem()))
			{
				ItemStack stack = slotResult.stack();
				ShardplateCurioItem item = (ShardplateCurioItem) stack.getItem();
				if (item.getStored(stack) == 0)
				{
					continue;
				}

				float original = event.getAmount();
				float absorbed = original * 0.4f;
				float remaining = original - absorbed;

				// Reduce damage taken by entity
				event.setAmount(remaining);

				if (source.is(DamageTypes.FALL))
				{
					ParticleHelper.spawnBurstEffect((ServerLevel) entity.level(), entity);
				}

				Stormlight.extractAny(item.getStore(stack), InvestitureUnits.fromBeu(absorbed * SurgebindingConfigs.SERVER.SHARDPLATE_PROTECTION_INVESTITURE_COST.get()));
				// Don't allow stacking shardplate.
				break;
			}
		}
	}


	private static ArrayList<ResourceKey<DamageType>> unprotectedDamageTypes = new ArrayList<>(
			List.of(DamageTypes.DROWN,
					DamageTypes.STARVE,
					DamageTypes.BAD_RESPAWN_POINT,
					DamageTypes.FELL_OUT_OF_WORLD,
					DamageTypes.CRAMMING,
					DamageTypes.IN_WALL,
					DamageTypes.OUTSIDE_BORDER
			)
	);
}

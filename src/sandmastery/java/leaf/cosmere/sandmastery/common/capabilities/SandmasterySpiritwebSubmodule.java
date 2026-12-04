/*
 * File updated ~ 26 - 7 - 2025 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.capabilities;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.helpers.CompoundNBTHelper;
import leaf.cosmere.api.helpers.EffectsHelper;
import leaf.cosmere.api.helpers.PlayerHelper;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.Keybindings;
import leaf.cosmere.client.PowerKeyMappings;
import leaf.cosmere.client.gui.SpiritwebRegistry;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.client.SandmasteryKeybindings;
import leaf.cosmere.sandmastery.client.gui.SandmasterySpiritwebMenu;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.diem.DiemRank;
import leaf.cosmere.sandmastery.common.manifestation.SandmasteryManifestation;
import leaf.cosmere.sandmastery.common.network.packets.SyncMasteryBindsMessage;
import leaf.cosmere.sandmastery.common.registries.SandmasteryAttributes;
import leaf.cosmere.sandmastery.common.registries.SandmasteryManifestations;
import leaf.cosmere.sandmastery.common.registries.SandmasteryEffects;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

public class SandmasterySpiritwebSubmodule implements ISpiritwebSubmodule
{
	private CompoundTag sandmasteryTag = null;
	private int hydrationLevel = SandmasteryConfigs.SERVER.STARTING_HYDRATION.get();
	private int projectileCooldown = 0;
	private int launchCooldown = 0;
	private int launchesSinceLeftGround = 0;
	private int numRibbonsInUse = 0;
	// charge spent but not yet a whole layer, not saved so a relog forgives under one layer
	//in InvestitureUnits
	private long chargeDebt = 0;

	private int hotkeyFlags = 0;

	private int diemRank = DiemRank.UNTESTED;
	private int masteryXp = 0;
	private long trialCooldownUntil = 0;
	private boolean preDiemSave = false;

	public static SandmasterySpiritwebSubmodule get(ISpiritweb data)
	{
		return (SandmasterySpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.SANDMASTERY);
	}

	@Override
	public void tickClient(ISpiritweb spiritweb)
	{
		if (spiritweb.getSelectedManifestation() instanceof SandmasteryManifestation sandmasteryManifestation)
		{
			final int isActivatedAndActive =
					Keybindings.MANIFESTATION_USE_ACTIVE.isDown()
					? 1
					: 0;

			final int elevateFlag =
					PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_ELEVATE)
					? SandmasteryConstants.ELEVATE_HOTKEY_FLAG
					: 0;

			final int launchFlag =
					PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_LAUNCH)
					? SandmasteryConstants.LAUNCH_HOTKEY_FLAG
					: 0;

			final int projectileFlag =
					PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_PROJECTILE)
					? SandmasteryConstants.PROJECTILE_HOTKEY_FLAG
					: 0;

			final int platformFlag =
					PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_PLATFORM)
					? SandmasteryConstants.PLATFORM_HOTKEY_FLAG
					: 0;

			int currentFlags = 0;
			currentFlags = currentFlags + isActivatedAndActive;
			currentFlags = currentFlags + elevateFlag;
			currentFlags = currentFlags + launchFlag;
			currentFlags = currentFlags + projectileFlag;
			currentFlags = currentFlags + platformFlag;

			if (hotkeyFlags != currentFlags)
			{
				sandmasteryTag.putInt(SandmasteryConstants.HOTKEY_TAG, currentFlags);
				hotkeyFlags = currentFlags;
				Sandmastery.packetHandler().sendToServer(new SyncMasteryBindsMessage(currentFlags));
			}
		}
		//if we are only tracking hotkeys when a sandmastery manifestation is selected
		//then things turn off when not selecting one. Would that be correct behaviour?
		//Todo more elegant way of checking if the user is wanting to use sandmastery?
		else if (hotkeyFlags != 0)
		{
			//don't create references unless needed
			//final CompoundTag dataTag = spiritweb.getCompoundTag();
			//reset flag
			hotkeyFlags = 0;
			//save
			sandmasteryTag.putInt(SandmasteryConstants.HOTKEY_TAG, hotkeyFlags);
			//update server
			Sandmastery.packetHandler().sendToServer(new SyncMasteryBindsMessage(hotkeyFlags));
		}
	}

	@Override
	public void tickServer(ISpiritweb spiritweb)
	{
		//offload to tick 19 out of 20
		if ((spiritweb.getLiving().tickCount - 1) % 20 != 0)
		{
			return;
		}

		//let the spiritweb submodule check for dehydration and handle the effect
		double percentage = (((double) this.getHydrationLevel()) / ((double) SandmasteryConfigs.SERVER.MAX_HYDRATION.get())) * 100;
		if (percentage <= SandmasteryConfigs.SERVER.DEHYDRATION_THRESHOLD.get())
		{
			spiritweb.addEffect(EffectsHelper.getNewEffect(SandmasteryEffects.DEHYDRATED_EFFECT.get(), spiritweb.getLiving(), 1, 33));
		}
	}

	@Override
	public void deserialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();
		//save a reference to the tag
		sandmasteryTag = CompoundNBTHelper.getOrCreate(compoundTag, Sandmastery.MODID);
		//unload the player specific fields
		hydrationLevel = sandmasteryTag.getInt(SandmasteryConstants.HYDRATION_TAG);
		projectileCooldown = sandmasteryTag.getInt(SandmasteryConstants.PROJECTILE_COOLDOWN_TAG);
		launchCooldown = sandmasteryTag.getInt(SandmasteryConstants.LAUNCH_COOLDOWN_TAG);
		launchesSinceLeftGround = sandmasteryTag.getInt(SandmasteryConstants.LAUNCHES_SINCE_FLOOR_TAG);
		hotkeyFlags = sandmasteryTag.getInt(SandmasteryConstants.HOTKEY_TAG);
		numRibbonsInUse = sandmasteryTag.getInt(SandmasteryConstants.RIBBONS_IN_USE_TAG);
		preDiemSave = !sandmasteryTag.contains(SandmasteryConstants.DIEM_RANK_TAG);
		diemRank = preDiemSave ? DiemRank.UNTESTED : sandmasteryTag.getInt(SandmasteryConstants.DIEM_RANK_TAG);
		masteryXp = sandmasteryTag.getInt(SandmasteryConstants.MASTERY_XP_TAG);
		trialCooldownUntil = sandmasteryTag.getLong(SandmasteryConstants.TRIAL_COOLDOWN_TAG);
	}

	@Override
	public void serialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();

		if (sandmasteryTag == null)
		{
			sandmasteryTag = CompoundNBTHelper.getOrCreate(compoundTag, Sandmastery.MODID);
		}

		sandmasteryTag.putInt(SandmasteryConstants.HYDRATION_TAG, hydrationLevel);
		sandmasteryTag.putInt(SandmasteryConstants.PROJECTILE_COOLDOWN_TAG, projectileCooldown);
		sandmasteryTag.putInt(SandmasteryConstants.LAUNCH_COOLDOWN_TAG, launchCooldown);
		sandmasteryTag.putInt(SandmasteryConstants.LAUNCHES_SINCE_FLOOR_TAG, launchesSinceLeftGround);
		sandmasteryTag.putInt(SandmasteryConstants.HOTKEY_TAG, hotkeyFlags);
		sandmasteryTag.putInt(SandmasteryConstants.RIBBONS_IN_USE_TAG, numRibbonsInUse);
		sandmasteryTag.putInt(SandmasteryConstants.DIEM_RANK_TAG, diemRank);
		sandmasteryTag.putInt(SandmasteryConstants.MASTERY_XP_TAG, masteryXp);
		sandmasteryTag.putLong(SandmasteryConstants.TRIAL_COOLDOWN_TAG, trialCooldownUntil);

		//this shouldn't be necessary, as the spiritweb tag should already have the reference
		//but we are hunting a null ref, so maybe something gets unassigned somewhere
		compoundTag.put(Sandmastery.MODID, sandmasteryTag);
	}

	@Override
	public void resetOnDeath(ISpiritweb spiritweb)
	{
		hydrationLevel = SandmasteryConfigs.SERVER.STARTING_HYDRATION.get();
	}

	@Override
	public void drainInvestiture(ISpiritweb data, double strength)
	{
		//todo - how should we handle draining sandmastery?
		// we could force it to turn off ribbons?
	}

//	@Override
//	@OnlyIn(Dist.CLIENT)
//	public void collectMenuInfo(List<String> m_infoText)
//	{
//		//todo Localization
//		final String text = "Hydration: " + getHydrationLevel();
//		m_infoText.add(text);
//	}

	@Override
	public void GiveStartingItem(Player player)
	{
		if (SandmasteryConfigs.SERVER.GIVE_QIDO_ON_FIRST_LOGIN.get())
		{
			Random r = new Random();
			ItemStack qido = SandmasteryItems.QIDO_ITEM.asItem().getFilledQido(r.nextFloat());
			PlayerHelper.addItem(player, qido);
		}
	}

	@Override
	public void GiveStartingItem(Player player, Manifestation manifestation)
	{
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void registerMenu()
	{
		SpiritwebCapability.get(Minecraft.getInstance().player).ifPresent(spiritweb ->
		{
			if (spiritweb.hasManifestationOfType(Manifestations.ManifestationTypes.SANDMASTERY))
			{
				SpiritwebRegistry.getInstance().register(Manifestations.ManifestationTypes.SANDMASTERY, SandmasterySpiritwebMenu::new);
			}
		});
	}

	@Override
	public List<Holder<Attribute>> getPowers()
	{
		return List.of(SandmasteryAttributes.RIBBONS.getHolder());
	}

	@Nullable
	public DiemRank getDiemRank()
	{
		return DiemRank.byId(diemRank);
	}

	public void setDiemRank(@Nullable DiemRank rank)
	{
		diemRank = rank == null ? DiemRank.UNTESTED : rank.ordinal();
	}

	public boolean isPreDiemSave()
	{
		return preDiemSave;
	}

	// pre-Diem saves had random ribbons: back to untested with no ribbons, overmastery or ribbons in use
	public void resetForDiem(ISpiritweb spiritweb)
	{
		AttributeInstance ribbons = spiritweb.getLiving().getAttribute(SandmasteryAttributes.RIBBONS.getHolder());
		if (ribbons != null)
		{
			ribbons.setBaseValue(0);
			ribbons.removeModifier(SandmasteryAttributes.OVERMASTERY_ID);
			ribbons.removeModifier(SandmasteryAttributes.OVERMASTERY_SECONDARY_ID);
		}
		for (var power : SandmasteryManifestations.SANDMASTERY_POWERS.values())
		{
			spiritweb.setMode(power.get(), 0);
		}
		numRibbonsInUse = 0;
		diemRank = DiemRank.UNTESTED;
		masteryXp = 0;
		preDiemSave = false;
	}

	public int getMasteryXp()
	{
		return masteryXp;
	}

	public void setMasteryXp(int masteryXp)
	{
		this.masteryXp = Math.max(0, masteryXp);
	}

	public long getTrialCooldownUntil()
	{
		return trialCooldownUntil;
	}

	public void setTrialCooldownUntil(long gameTime)
	{
		trialCooldownUntil = gameTime;
	}

	// ribbons that count for Diem ranks: the base plus permanent overmastery gains, but not the temporary overmastered lockout
	public static int getRankRibbons(LivingEntity living)
	{
		AttributeInstance ribbons = living.getAttribute(SandmasteryAttributes.RIBBONS.getHolder());
		if (ribbons == null)
		{
			return 0;
		}
		double total = ribbons.getBaseValue();
		for (ResourceLocation id : List.of(SandmasteryAttributes.OVERMASTERY_ID, SandmasteryAttributes.OVERMASTERY_SECONDARY_ID))
		{
			AttributeModifier modifier = ribbons.getModifier(id);
			if (modifier != null)
			{
				total += modifier.amount();
			}
		}
		return (int) total;
	}

	public long getChargeDebt()
	{
		return chargeDebt;
	}

	public void setChargeDebt(long chargeDebt)
	{
		this.chargeDebt = chargeDebt;
	}

	public int getHydrationLevel()
	{
		return hydrationLevel;
	}

	public void adjustHydration(int amountToAdjust, boolean allowOvermastery, ISpiritweb data)
	{
		int hydration = getHydrationLevel();
		final int newHydrationValue = hydration + amountToAdjust;
		hydrationLevel = Mth.clamp(newHydrationValue, 0, SandmasteryConfigs.SERVER.MAX_HYDRATION.get());

		if (allowOvermastery && newHydrationValue < 0)
		{
			overmaster(data);
		}
	}

	public void adjustHydration(int amountToAdjust)
	{
		int hydration = hydrationLevel;
		hydrationLevel = Mth.clamp(hydration + amountToAdjust, 0, SandmasteryConfigs.SERVER.MAX_HYDRATION.get());
	}

	private static void overmaster(ISpiritweb data)
	{
		final LivingEntity living = data.getLiving();
		AttributeInstance availableRibbons = living.getAttribute(SandmasteryAttributes.RIBBONS.getHolder());

		if (availableRibbons == null)
		{
			return;
		}

		int ribbons = (int) availableRibbons.getBaseValue();
		int gainedRibbons;

		if (availableRibbons.getModifier(SandmasteryAttributes.OVERMASTERY_ID) == null)
		{
			if (ribbons < 5)
			{
				gainedRibbons = 3;
			}
			else if (ribbons < 10)
			{
				gainedRibbons = 4;
			}
			else if (ribbons < 15)
			{
				gainedRibbons = 5;
			}
			else
			{
				gainedRibbons = 6;
			}

			final AttributeModifier overmasteryAttributeModifier = getOvermasteryAttributeModifier(gainedRibbons, SandmasteryAttributes.OVERMASTERY_ID);

			availableRibbons.addPermanentModifier(overmasteryAttributeModifier);
		}
		else if (availableRibbons.getModifier(SandmasteryAttributes.OVERMASTERY_SECONDARY_ID) == null)
		{
			if (ribbons < 5)
			{
				gainedRibbons = 1;
			}
			else if (ribbons < 10)
			{
				gainedRibbons = 2;
			}
			else if (ribbons < 15)
			{
				gainedRibbons = 3;
			}
			else
			{
				gainedRibbons = 4;
			}

			final AttributeModifier overmasteryAttributeModifier = getOvermasteryAttributeModifier(gainedRibbons, SandmasteryAttributes.OVERMASTERY_SECONDARY_ID);
			availableRibbons.addPermanentModifier(overmasteryAttributeModifier);
		}

		//damage and disable powers regardless
		//todo replace dryout
		living.hurt(living.damageSources().dryOut(), 10F);
		data.addEffect(EffectsHelper.getNewEffect(SandmasteryEffects.OVERMASTERED_EFFECT.get(), living, 1, SandmasteryConfigs.SERVER.OVERMASTERY_DURATION.get() * 20 * 60)); //  * 20 * 60 to convert minutes to ticks
	}

	@NotNull
	private static AttributeModifier getOvermasteryAttributeModifier(int gainedRibbons, ResourceLocation id)
	{
		return new AttributeModifier(
				id,
				gainedRibbons,
				AttributeModifier.Operation.ADD_VALUE
		);
	}

	public void tickProjectileCooldown()
	{
		this.projectileCooldown -= this.projectileCooldown < 1 ? 0 : 1;
	}

	public void tickLaunchCooldown()
	{
		this.launchCooldown -= this.launchCooldown < 1 ? 0 : 1;
	}

	public void setProjectileCooldown(int cooldown)
	{
		this.projectileCooldown = cooldown;
	}

	public void setLaunchCooldown(int cooldown)
	{
		this.launchCooldown = cooldown;
	}

	public boolean projectileReady()
	{
		return this.projectileCooldown <= 0;
	}

	public boolean launchReady()
	{
		return this.launchCooldown <= 0;
	}

	public void addLaunch()
	{
		this.launchesSinceLeftGround += 1;
	}

	public int getLaunches()
	{
		return this.launchesSinceLeftGround;
	}

	public void resetLaunches()
	{
		this.launchesSinceLeftGround = 0;
	}

	public int requstRibbons(ISpiritweb data, SandmasteryManifestation manifestation, int requestedRibbons)
	{
		int change = 0;
		int maxRibbons = (int) manifestation.getStrength(data, false);

		if (numRibbonsInUse >= maxRibbons)
		{
			change = 0;
			this.numRibbonsInUse = maxRibbons;
		}
		else
		{
			int changeAttempt = requestedRibbons;
			if ((this.numRibbonsInUse + changeAttempt) <= maxRibbons)
			{
				change = changeAttempt;
			}
		}
		this.numRibbonsInUse += change;
		return change;
	}

	public int returnRibbons(ISpiritweb data, SandmasteryManifestation manifestation, int returnedRibbons)
	{
		int oldRibbons = this.numRibbonsInUse;
		int newRibbons = Math.max(0, this.numRibbonsInUse - returnedRibbons);
		this.numRibbonsInUse = newRibbons;
		return oldRibbons - newRibbons;
	}

	public int getUsedRibbons()
	{
		return this.numRibbonsInUse;
	}

	public void setUsedRibbons(int ribbons)
	{
		this.numRibbonsInUse = ribbons;
	}

	public void debugRibbonUsage()
	{
		CosmereAPI.logger.info("Ribbons in use: " + numRibbonsInUse);
	}

	public void updateFlags(int flags)
	{
		this.hotkeyFlags = flags;
		//update the tag value for later serialization.
		this.sandmasteryTag.putInt("hotkeys", hotkeyFlags);
	}
}

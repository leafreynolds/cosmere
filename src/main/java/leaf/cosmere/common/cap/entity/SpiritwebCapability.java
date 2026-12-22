/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.cap.entity;

import com.google.common.collect.Maps;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.cosmereEffect.CosmereEffect;
import leaf.cosmere.api.cosmereEffect.CosmereEffectInstance;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.gui.SpiritwebHud;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.compat.dynamickeybinds.PowerKeybinds;
import leaf.cosmere.common.config.CosmereConfigs;
import leaf.cosmere.common.network.packets.SyncPlayerSpiritwebMessage;
import leaf.cosmere.common.registry.AttributesRegistry;
import leaf.cosmere.common.registry.CosmereAttachmentsRegistry;
import leaf.cosmere.common.registry.GameEventRegistry;
import leaf.cosmere.common.registry.ManifestationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

/*
    "The actual outlet of the power is not chosen by the practitioner, but instead is hardwritten into their Spiritweb"
    -Khriss
    https://coppermind.net/wiki/Ars_Arcanum#The_Alloy_of_Law
 */

public class SpiritwebCapability implements ISpiritweb
{

	private boolean didSetup = false;
	private boolean hasBeenInitialized = false;

	private final LivingEntity livingEntity;

	public final Map<Manifestation, Integer> MANIFESTATIONS_MODE = new HashMap<>();
	private Manifestation selectedManifestation = ManifestationRegistry.NONE.get();
	@OnlyIn(Dist.CLIENT)
	private SpiritwebHud spiritwebHud;

	public List<Vec3> pushBlocks = new ArrayList<>(4);
	public List<Integer> pushEntities = new ArrayList<>(4);
	public List<Vec3> pullBlocks = new ArrayList<>(4);
	public List<Integer> pullEntities = new ArrayList<>(4);
	public int pushPullWeight = 1;

	private CompoundTag nbt;

	private final Map<UUID, CosmereEffectInstance> activeEffects = Maps.newHashMap();

	private final Map<Manifestations.ManifestationTypes, ISpiritwebSubmodule> spiritwebSubmodules;

	// Doesn't like arrays with generic types. Need to use this instead.
	private final PowerSaveState[] powerSaveStorage = new PowerSaveState[]{
			new PowerSaveState(0),
			new PowerSaveState(1),
			new PowerSaveState(2),
			new PowerSaveState(3),
			new PowerSaveState(4),
			new PowerSaveState(5),
			new PowerSaveState(6),
			new PowerSaveState(7),
			new PowerSaveState(8)
	};

	public SpiritwebCapability(LivingEntity ent)
	{
		this.livingEntity = ent;
		spiritwebSubmodules = Cosmere.makeSpiritwebSubmodules();
	}

	@Nonnull
	public static Optional<ISpiritweb> get(LivingEntity entity)
	{
		return Optional.of(entity.getData(CosmereAttachmentsRegistry.SPIRITWEB));
	}


	@Override
	public CompoundTag serializeNBT(HolderLookup.Provider provider)
	{
		if (this.nbt == null)
		{
			this.nbt = new CompoundTag();
		}

		nbt.putBoolean("assigned_powers", hasBeenInitialized);
		nbt.putString("selected_power", selectedManifestation.getRegistryName().toString());

		final CompoundTag modeNBT = new CompoundTag();
		for (Manifestation manifestation : getManifestations())
		{
			modeNBT.putInt(manifestation.getRegistryName().toString(), MANIFESTATIONS_MODE.getOrDefault(manifestation, 0));
			if (!MANIFESTATIONS_MODE.containsKey(manifestation))
			{
				MANIFESTATIONS_MODE.put(manifestation, 0);
			}
		}
		nbt.put("manifestation_modes", modeNBT);

		if (this.activeEffects.isEmpty())
		{
			nbt.remove("ActiveEffects");
		}
		else
		{
			ListTag listtag = new ListTag();
			for (CosmereEffectInstance cosmereEffectInstance : this.activeEffects.values())
			{
				listtag.add(cosmereEffectInstance.save(new CompoundTag()));
			}

			nbt.put("ActiveEffects", listtag);
		}

		for (ISpiritwebSubmodule spiritwebSubmodule : spiritwebSubmodules.values())
		{
			spiritwebSubmodule.serialize(this);
		}

		CompoundTag powerSaveList = new CompoundTag();
		for (PowerSaveState saveState : powerSaveStorage)
		{
			CompoundTag data = new CompoundTag();
			for (Manifestation manifest : saveState.manifestations.keySet())
			{
				data.putInt(manifest.getRegistryName().toString(), saveState.manifestations.get(manifest));
			}
			powerSaveList.put(Integer.toString(saveState.num), data);
		}


		nbt.put("PowerSaveStates", powerSaveList);

		return nbt;
	}

	@Override
	public void deserializeNBT(HolderLookup.Provider provider, CompoundTag compoundTag)
	{
		this.nbt = compoundTag;

		hasBeenInitialized = compoundTag.getBoolean("assigned_powers");
		CompoundTag modeNBT = compoundTag.getCompound("manifestation_modes");

		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			final String manifestationLoc = manifestation.getRegistryName().toString();

			int oldManifestationMode = MANIFESTATIONS_MODE.getOrDefault(manifestation, 0);
			int newManifestationMode = 0;

			if (modeNBT.contains(manifestationLoc))
			{
				newManifestationMode = modeNBT.getInt(manifestationLoc);
				MANIFESTATIONS_MODE.put(manifestation, newManifestationMode);
			}
			else
			{
				MANIFESTATIONS_MODE.remove(manifestation);
			}

			if (getLiving().level().isClientSide && oldManifestationMode != newManifestationMode)
			{
				manifestation.onModeChange(this, oldManifestationMode);
			}
		}
		selectedManifestation = ManifestationRegistry.fromID(compoundTag.getString("selected_power"));

		if (compoundTag.contains("ActiveEffects"))
		{
			ListTag listtag = (ListTag) compoundTag.get("ActiveEffects");
			for (int i = 0; i < listtag.size(); ++i)
			{
				CompoundTag compoundtag = listtag.getCompound(i);
				CosmereEffectInstance cosmereEffectInstance = CosmereEffectInstance.load(compoundtag);
				if (cosmereEffectInstance != null)
				{
					this.activeEffects.put(cosmereEffectInstance.getUUID(), cosmereEffectInstance);
					this.onEffectUpdated(cosmereEffectInstance, true, (Entity) null);
				}
			}
		}

		for (ISpiritwebSubmodule spiritwebSubmodule : spiritwebSubmodules.values())
		{
			spiritwebSubmodule.deserialize(this);
		}
		if (nbt.contains("PowerSaveStates"))
		{
			CompoundTag saveNBT = (CompoundTag) nbt.get("PowerSaveStates");
			for (PowerSaveState state : powerSaveStorage)
			{
				CompoundTag data = (CompoundTag) saveNBT.get(Integer.toString(state.num));

				if (data == null)
				{
					continue;
				}

				HashMap<Manifestation, Integer> manifestations = new HashMap<>();

				for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
				{
					final String manifestationLoc = manifestation.getRegistryName().toString();

					if (data.contains(manifestationLoc))
					{
						manifestations.put(manifestation, data.getInt(manifestationLoc));
					}
				}

				state.setManifestations(manifestations);
			}
		}
	}

	@Override
	public CompoundTag getCompoundTag()
	{
		return nbt;
	}

	@Override
	public ISpiritwebSubmodule getSubmodule(Manifestations.ManifestationTypes manifestationType)
	{
		return spiritwebSubmodules.get(manifestationType);
	}

	@Override
	public Map<Manifestations.ManifestationTypes, ISpiritwebSubmodule> getSubmodules()
	{
		return spiritwebSubmodules;
	}

	@Override
	public LivingEntity getLiving()
	{
		return livingEntity;
	}

	@Override
	public void tickEffects()
	{
		Iterator<UUID> iterator = this.activeEffects.keySet().iterator();

		try
		{
			while (iterator.hasNext())
			{
				UUID uuidOfEffedInstance = iterator.next();
				CosmereEffectInstance cosmereEffectInstance = this.activeEffects.get(uuidOfEffedInstance);
				if (!cosmereEffectInstance.tick(this))
				{
					if (!this.getLiving().level().isClientSide)
					{
						iterator.remove();
						this.onEffectRemoved(cosmereEffectInstance);
					}
				}
				else if (cosmereEffectInstance.getDuration() % 600 == 0)
				{
					//this was copied from mob effect code, serverplayer
					// overrides the section to send effect packet updates
					//we don't do that, as everything on spiritweb gets synced at once
					//todo decide if we wanna remove
					this.onEffectUpdated(cosmereEffectInstance, false, (Entity) null);
				}
			}
		}
		catch (ConcurrentModificationException concurrentmodificationexception)
		{
			//ignore
		}
	}

	@Override
	public void addEffect(CosmereEffectInstance newEffect)
	{
		this.addEffect(newEffect, (Entity) null);
	}

	@Override
	public void addEffect(CosmereEffectInstance newEffect, @Nullable Entity sourceEntity)
	{
		CosmereEffectInstance cosmereEffectInstance = this.activeEffects.get(newEffect.getUUID());

		if (cosmereEffectInstance != null)
		{
			//remove old copy
			removeEffect(cosmereEffectInstance.getUUID());
		}

		this.activeEffects.put(newEffect.getUUID(), newEffect);
		this.onEffectAdded(newEffect, sourceEntity);
	}

	@Override
	public void onEffectAdded(CosmereEffectInstance effectInstance, Entity sourceEntity)
	{
		if (!this.getLiving().level().isClientSide)
		{
			effectInstance.applyAttributeModifiers(this.getLiving(), this.getLiving().getAttributes());
		}

		//todo do something with source entity here
	}

	@Override
	public void onEffectUpdated(CosmereEffectInstance cosmereEffectInstance, boolean forced, Entity entity)
	{
		final LivingEntity livingEntity = this.getLiving();
		if (forced && !livingEntity.level().isClientSide)
		{
			cosmereEffectInstance.removeAttributeModifiers(livingEntity.getAttributes());
			cosmereEffectInstance.applyAttributeModifiers(livingEntity, livingEntity.getAttributes());
		}
	}

	@Override
	public void removeEffect(UUID uuid)
	{
		if (!this.getLiving().level().isClientSide)
		{
			final CosmereEffectInstance effectInstance = this.activeEffects.remove(uuid);
			onEffectRemoved(effectInstance);
		}
	}

	@Override
	public void onEffectRemoved(CosmereEffectInstance cosmereEffectInstance)
	{
		if (!this.getLiving().level().isClientSide && cosmereEffectInstance != null)
		{
			cosmereEffectInstance.removeAttributeModifiers(this.getLiving().getAttributes());
		}
	}

	@Override
	public CosmereEffectInstance getEffect(UUID uuid)
	{
		return this.activeEffects.get(uuid);
	}

	@Override
	public boolean hasEffect(CosmereEffect effect)
	{
		List<CosmereEffectInstance> effectList = this.activeEffects.values().stream().filter(effectInstance ->
				effectInstance.getEffect().equals(effect)).toList();
		return !effectList.isEmpty();
	}

	@Override
	public Set<Map.Entry<UUID, CosmereEffectInstance>> getEffects()
	{
		return this.activeEffects.entrySet();
	}

	//get the sum total strength of all matching effects in list of effects affecting target
	@Override
	public int totalStrengthOfEffect(CosmereEffect cosmereEffect)
	{
		return this.activeEffects.values().stream().filter(effectInstance -> effectInstance.getEffect() == cosmereEffect).mapToInt(o -> (int) o.getStrength()).sum();
	}

	@Override
	public void tick()
	{
		//if server
		if (!livingEntity.level().isClientSide)
		{
			//Login sync
			if (!didSetup)
			{
				syncToClients(null);
				didSetup = true;
			}

			if (PowerKeybinds.ENABLED && livingEntity instanceof ServerPlayer player && livingEntity.tickCount % 20 == 0)
			{
				PowerKeybinds.tick(player, this);
			}

			final LivingEntity spiritWebEntity = getLiving();
			if (selectedManifestation != ManifestationRegistry.NONE.get() && !hasManifestation(selectedManifestation))
			{
				selectedManifestation = ManifestationRegistry.NONE.get();
				if (spiritWebEntity instanceof ServerPlayer serverPlayer)
				{
					syncToClients(serverPlayer);
				}
			}

			boolean shouldTriggerSculkEvent = false;

			//Tick
			for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
			{
				//don't tick powers that the user doesn't have
				//don't tick powers that are not active
				if (manifestation.isActive(this))
				{
					//ordering here matters (: tick must always run
					shouldTriggerSculkEvent = manifestation.tick(this) || shouldTriggerSculkEvent;
				}
			}

			//An example from mekanism had the event triggering every two seconds
			if (shouldTriggerSculkEvent && (spiritWebEntity.tickCount % 40 == 0) && CosmereConfigs.SERVER_CONFIG.SCULK_CAN_HEAR_KINETIC_INVESTITURE.get())
			{
				// if the target is properly concealed, we don't trigger investiture game events
				final AttributeMap targetAttributes = spiritWebEntity.getAttributes();
				double concealmentStrength = 0;
				final Holder<Attribute> cognitiveConcealmentAttr = AttributesRegistry.COGNITIVE_CONCEALMENT.getHolder();
				if (targetAttributes.hasAttribute(cognitiveConcealmentAttr))
				{
					concealmentStrength = targetAttributes.getValue(cognitiveConcealmentAttr);
				}
				//but the concealment needs to be strong enough?
				//todo move this to a config so people can define how strong the concealment needs to be
				if (concealmentStrength < 2)
				{
					spiritWebEntity.gameEvent((Holder<GameEvent>) GameEventRegistry.KINETIC_INVESTITURE.getHolder());
				}
			}

			for (ISpiritwebSubmodule spiritwebSubmodule : spiritwebSubmodules.values())
			{
				spiritwebSubmodule.tickServer(this);
			}

			this.tickEffects();
		}
		else//if client
		{

			for (ISpiritwebSubmodule spiritwebSubmodule : spiritwebSubmodules.values())
			{
				spiritwebSubmodule.tickClient(this);
			}
		}
	}

	//Copy things from an old spiritweb into the new one.
	//Eg a player has died and we need to make sure they get their stormlight and breaths back.
	@Override
	public void onPlayerClone(PlayerEvent.Clone event, ISpiritweb oldSpiritWeb)
	{
		var oldWeb = (SpiritwebCapability) oldSpiritWeb;

		//TODO config options that let you choose what can be transferred

		//transfer attributes
		var oldAttMap = oldWeb.getLiving().getAttributes();
		var newAttMap = getLiving().getAttributes();

		// A player's manifestations is now determined by attributes, which lets me do cool things like mess with strength in a power.
		// So if we've set a base value for an attribute on the player, copy it to the new one.
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			//attribute registry name is now the same as the manifestation registry name, so this function
			//doesn't need to be able to access the attribute registries of sub mods :)
			Holder<Attribute> attribute = manifestation.getAttribute();
			if (attribute != null)
			{
				AttributeInstance oldAttr = oldAttMap.getInstance(attribute);
				AttributeInstance newAttr = newAttMap.getInstance(attribute);

				if (newAttr != null && oldAttr != null)
				{
					//copy all changes to the entity attribute instance
					//this should clear out any attributes applied at cloning and replace with copies of the old ones
					newAttr.load(oldAttr.save());
				}
			}
		}

//		//forcibly serialize the old web, then deserialize it into the new one
//		//before, it was just a copy of whatever was saved the last time it was synced.
//		HolderLookup.Provider provider = event.getOriginal().registryAccess();
//		deserializeNBT(provider, oldWeb.serializeNBT(provider).copy());

		if (event.isWasDeath())
		{
			for (ISpiritwebSubmodule spiritwebSubmodule : spiritwebSubmodules.values())
			{
				spiritwebSubmodule.resetOnDeath(this);
			}
		}
	}

	@OnlyIn(Dist.CLIENT)
	@Override
	public void renderWorldEffects(RenderLevelStageEvent event)
	{
		ProfilerFiller profiler = Minecraft.getInstance().getProfiler();

		for (Map.Entry<Manifestations.ManifestationTypes, ISpiritwebSubmodule> set : spiritwebSubmodules.entrySet())
		{
			ISpiritwebSubmodule spiritwebSubmodule = set.getValue();

			final boolean isDebugModule = set.getKey() == null;
			if (!isDebugModule)
			{
				profiler.push(set.getKey().getName());
			}

			spiritwebSubmodule.renderWorldEffects(this, event);

			if (!isDebugModule)
			{
				profiler.pop();
			}
		}
	}

	@Override
	public void setSelectedManifestation(Manifestation manifestation)
	{
		selectedManifestation = manifestation;
	}

	@Override
	public Manifestation getSelectedManifestation()
	{
		return selectedManifestation;
	}

	public boolean hasBeenInitialized()
	{
		return hasBeenInitialized;
	}

	public void setHasBeenInitialized()
	{
		hasBeenInitialized = true;
	}

	public void setHasNotBeenInitialized()
	{
		hasBeenInitialized = false;
	}

	public boolean hasAnyPowers()
	{
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			final Holder<Attribute> attribute = manifestation.getAttribute();
			if (attribute == null)
			{
				continue;
			}

			AttributeInstance manifestationAttribute = livingEntity.getAttribute(attribute);
			if (manifestationAttribute == null)
			{
				continue;
			}

			if (manifestationAttribute.getValue() > 5)
			{
				setHasBeenInitialized();
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean hasManifestation(Manifestation manifestation)
	{
		return hasManifestation(manifestation, false);
	}

	@Override
	public boolean hasManifestation(Manifestation manifestation, boolean ignoreTemporaryPower)
	{
		final Holder<Attribute> attribute = manifestation.getAttribute();
		if (attribute == null)
		{
			return false;
		}

		AttributeMap attributeManager = livingEntity.getAttributes();
		if (attributeManager.hasAttribute(attribute))
		{
			double manifestationStrength =
					ignoreTemporaryPower
					? attributeManager.getBaseValue(attribute)
					: attributeManager.getValue(attribute);
			return manifestationStrength >= 1;
		}

		return false;
	}

	@Override
	public boolean hasManifestationOfType(Manifestations.ManifestationTypes type)
	{
		for (int i = 0; i < type.getNumberOfManifestations(); i++)
		{
			if (hasManifestation(type.getManifestation(i)))
			{
				return true;
			}
		}
		return false;
	}

	@Override
	public void giveManifestation(Manifestation manifestation, int baseValue)
	{
		final Holder<Attribute> attribute = manifestation.getAttribute();
		if (attribute == null)
		{
			return;
		}
		AttributeInstance manifestationAttribute = livingEntity.getAttribute(attribute);

		if (manifestationAttribute != null)
		{
			manifestationAttribute.setBaseValue(baseValue);
		}

		hasBeenInitialized = true;
	}

	@Override
	public void removeManifestation(Manifestation manifestation)
	{
		final Holder<Attribute> attribute = manifestation.getAttribute();
		if (attribute == null)
		{
			return;
		}

		AttributeInstance manifestationAttribute = livingEntity.getAttribute(attribute);
		if (manifestationAttribute != null)
		{
			manifestationAttribute.setBaseValue(0);
		}
	}

	@Override
	public boolean canTickManifestation(Manifestation manifestation)
	{
		if (!hasManifestation(manifestation))
		{
			return false;
		}

		return MANIFESTATIONS_MODE.getOrDefault(manifestation, 0) != 0;
	}

	@Override
	public void deactivateCurrentManifestation()
	{
		MANIFESTATIONS_MODE.remove(selectedManifestation);
	}

	@Override
	public void deactivateManifestations()
	{
		for (Manifestation mani : MANIFESTATIONS_MODE.keySet())
		{
			int last = MANIFESTATIONS_MODE.put(mani, 0);    // will not be null, despite what IntelliJ says. it has to exist to get here in the first place...
			mani.onModeChange(this, last);
		}
	}

	@Override
	public void clearManifestations()
	{
		deactivateManifestations();

		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			removeManifestation(manifestation);
		}
	}

	@Override
	public List<Manifestation> getAvailableManifestations()
	{
		return getAvailableManifestations(false);
	}

	@Override
	public List<Manifestation> getAvailableManifestations(boolean ignoreTemporaryPower)
	{
		List<Manifestation> list = new ArrayList<Manifestation>();

		//todo intelligently handle multiple powers
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			if (manifestation == ManifestationRegistry.NONE.getManifestation())
			{
				continue;
			}

			if (hasManifestation(manifestation, ignoreTemporaryPower))
			{
				list.add(manifestation);
			}
		}

		return list;
	}

	@Override
	public HashMap<Manifestation, Integer> getManifestationsAndModes()
	{
		return getManifestationsAndModes(false, false);
	}

	private List<Manifestation> getManifestations()
	{
		List<Manifestation> list = new ArrayList<>();
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			if (manifestation == ManifestationRegistry.NONE.getManifestation())
			{
				continue;
			}
			if (hasManifestation(manifestation))
			{
				list.add(manifestation);
			}
		}
		return list;
	}

	@Override
	public HashMap<Manifestation, Integer> getManifestationsAndModes(boolean ignoreTemporaryPower, boolean ignoreInactivePower)
	{
		HashMap<Manifestation, Integer> list = new HashMap<>();
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			if (manifestation == ManifestationRegistry.NONE.getManifestation())
			{
				continue;
			}
			if (hasManifestation(manifestation, ignoreTemporaryPower))
			{
				if (!ignoreInactivePower)
				{
					list.put(manifestation, MANIFESTATIONS_MODE.get(manifestation));
				}
				else if ((MANIFESTATIONS_MODE.get(manifestation)) != null && MANIFESTATIONS_MODE.get(manifestation) != 0)
				{
					list.put(manifestation, MANIFESTATIONS_MODE.get(manifestation));
				}

			}
		}
		return list;
	}

	@Override
	public String changeManifestation(int dir)
	{
		List<Manifestation> unlockedManifestations = getAvailableManifestations();

		if (selectedManifestation == ManifestationRegistry.NONE.get())
		{
			selectedManifestation = unlockedManifestations.get(0);
		}
		else
		{
			for (int index = 0; index < unlockedManifestations.size(); index++)
			{
				Manifestation manifestation = unlockedManifestations.get(index);
				if (selectedManifestation == manifestation)
				{
					//found a match,
					int selection = index;

					selection += (dir < 0) ? 1 : -1;
					selection = (selection + unlockedManifestations.size()) % unlockedManifestations.size();

					selectedManifestation = unlockedManifestations.get(selection);
					break;
				}

			}
		}
		return selectedManifestation.getTranslationKey();
	}

	@Override
	public void setMode(Manifestation manifestation, int mode)
	{
		final int pMax = manifestation.modeMax(this);
		final int pMin = manifestation.modeMin(this);
		mode = Mth.clamp(mode, pMin, pMax);
		//a manifestation with no mode yet,
		//or one removed on deactivate
		int lastMode = Objects.requireNonNullElse(MANIFESTATIONS_MODE.put(manifestation, mode), 0);
		manifestation.onModeChange(this, lastMode);
	}

	@Override
	public int getMode(Manifestation manifestation)
	{
		if (manifestation != null)
		{
			return MANIFESTATIONS_MODE.getOrDefault(manifestation, 0);
		}
		return 0;
	}

	@Override
	public int nextMode(Manifestation aim)
	{
		int currentMode = getMode(aim);

		if (aim.modeWraps(this) && currentMode == aim.modeMax(this))
		{
			int modeMin = aim.modeMin(this);
			this.setMode(aim, modeMin);
			return modeMin;
		}

		int mode = Math.min(currentMode + 1, aim.modeMax(this));
		this.setMode(aim, mode);

		return mode;
	}

	@Override
	public int previousMode(Manifestation aim)
	{
		int currentMode = getMode(aim);

		if (aim.modeWraps(this) && currentMode == aim.modeMin(this))
		{
			int modeMax = aim.modeMax(this);
			this.setMode(aim, modeMax);
			return modeMax;
		}

		int mode = Math.max(currentMode - 1, aim.modeMin(this));
		this.setMode(aim, mode);
		return mode;
	}

	@Override
	public void syncToClients(@Nullable ServerPlayer serverPlayerEntity)
	{
		if (livingEntity == null || livingEntity.level().isClientSide)
		{
			throw new IllegalStateException("Don't sync client -> server");
		}

		if (getSelectedManifestation() == ManifestationRegistry.NONE.get())
		{
			//find first power
			Optional<Manifestation> first = getAvailableManifestations().stream().findFirst();
			first.ifPresent(this::setSelectedManifestation);
		}

		CompoundTag nbt = serializeNBT(livingEntity.registryAccess());

		if (serverPlayerEntity == null)
		{
			Cosmere.packetHandler().sendToAllInWorld(new SyncPlayerSpiritwebMessage(this.livingEntity.getId(), nbt), (ServerLevel) livingEntity.level());
		}
		else
		{
			Cosmere.packetHandler().sendTo(new SyncPlayerSpiritwebMessage(this.livingEntity.getId(), nbt), serverPlayerEntity);
		}
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public AbstractWidget getSpiritwebHud()
	{
		if (spiritwebHud == null && livingEntity instanceof Player player)
		{
			spiritwebHud = new SpiritwebHud(player);
		}
		return spiritwebHud;
	}

	public void saveNewState(int num)
	{
		if (num < 0 || num > 8)
		{
			return;
		}
		powerSaveStorage[num].addManifestations(this);
	}

	public void activatePowerState(int num)
	{
		//
		if (num < 0 || num > 8)
		{
			return;
		}
		powerSaveStorage[num].activate(this);
		syncToClients(null);
	}

	public class PowerSaveState
	{
		Map<Manifestation, Integer> manifestations = new HashMap<>();
		int num;

		public PowerSaveState(int num)
		{
			this.num = num;
		}

		public String getName()
		{
			return "Power Save State " + (num + 1);
		}

		public boolean isActive(SpiritwebCapability spiritweb)
		{
			/* isActive returns true if this.manifestations is empty.
				If we ever want to do something with empty save states,
				we may want to modify this.
			 */
			for (var manifest : manifestations.keySet())
			{
				if (!spiritweb.MANIFESTATIONS_MODE.containsKey(manifest))
				{
					return false;
				}
				if (!Objects.equals(spiritweb.MANIFESTATIONS_MODE.get(manifest), manifestations.get(manifest)))
				{
					return false;
				}

			}
			return true;
		}

		public boolean hasManifestation(Manifestation manifestation)
		{
			return manifestations.containsKey(manifestation);
		}

		public void activate(SpiritwebCapability spiritweb)
		{
			boolean toActivate = !isActive(spiritweb);

			for (Manifestation manifestation : manifestations.keySet())
			{
				int mode = 0;
				if (toActivate)
				{
					mode = manifestations.get(manifestation);
				}
				spiritweb.setMode(manifestation, mode);

			}

		}

		public void addManifestations(ISpiritweb spiritweb)
		{
			manifestations = spiritweb.getManifestationsAndModes(false, true);

		}

		private void setManifestations(HashMap<Manifestation, Integer> manifestations)
		{
			this.manifestations = manifestations;
		}

	}
}

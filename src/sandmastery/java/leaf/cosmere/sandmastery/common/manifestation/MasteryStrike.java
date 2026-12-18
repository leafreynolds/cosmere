package leaf.cosmere.sandmastery.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.entities.DiemTargetEntity;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Optional;

public class MasteryStrike extends SandmasteryManifestation
{
	public static final int EXTEND_TICKS = 6;
	public static final int ACTION_TICKS = EXTEND_TICKS * 2;

	public MasteryStrike(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	public static double reach(int ribbons)
	{
		return 4 + ribbons * 2;
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return now - submodule.getActionTick(mastery) < ACTION_TICKS
				|| (submodule.isHotkeyDown(SandmasteryConstants.STRIKE_HOTKEY_FLAG) && submodule.strikeReady());
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		LivingEntity living = data.getLiving();
		if (submodule.isStrikeLive())
		{
			extend(living, submodule, n, now);
			return;
		}
		if (now - submodule.getActionTick(mastery) < ACTION_TICKS
				|| !submodule.isHotkeyDown(SandmasteryConstants.STRIKE_HOTKEY_FLAG)
				|| !submodule.strikeReady()
				|| !submodule.spend(data, 3))
		{
			return;
		}
		submodule.setStrikeCooldown(SandmasteryConfigs.SERVER.STRIKE_COOLDOWN.get() / n);

		Vec3 eye = living.getEyePosition();
		Vec3 aim = eye.add(living.getLookAngle().scale(reach(n)));
		Vec3 target = living.level().clip(new ClipContext(eye, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, living)).getLocation();
		submodule.startStrike(living.position().add(RotationUtil.vecPlayerToWorld(RibbonRules.socket(living.yBodyRot, living.getBbHeight(), mastery), GravityChangerAPI.getGravityDirection(living))));
		submodule.markAction(mastery, now, target);
		if (living instanceof ServerPlayer player)
		{
			DiemTrials.onShot(player);
		}
		extend(living, submodule, n, now);
	}

	private void extend(LivingEntity living, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		long age = now - submodule.getActionTick(mastery);
		if (age >= EXTEND_TICKS)
		{
			submodule.endStrike(now, EXTEND_TICKS);
			return;
		}
		Vec3 from = submodule.getStrikeFrom();
		Vec3 target = submodule.getActionTarget(mastery);
		Vec3 previous = submodule.getStrikeTip();
		Vec3 tip = from.lerp(target, (age + 1) / (double) EXTEND_TICKS);
		submodule.setStrikeTip(tip);

		AABB swept = new AABB(previous, tip).inflate(0.4);
		for (Player other : living.level().getEntitiesOfClass(Player.class, swept.inflate(SandmasteryConstants.FIELD_RADIUS), p -> p != living))
		{
			Optional<SandmasterySpiritwebSubmodule> found = SpiritwebCapability.get(other).map(SandmasterySpiritwebSubmodule::get);
			if (found.isEmpty())
			{
				continue;
			}
			SandmasterySpiritwebSubmodule theirs = found.get();
			//head on: two ribbon tips meet
			if (theirs.isStrikeLive() && theirs.getStrikeTip().distanceTo(tip) < 0.5)
			{
				clash(living, submodule, other, theirs, tip, now);
				return;
			}
			Vec3 middle = other.getBoundingBox().getCenter();
			//a raised shield meets the strike like another tip, and holds the advantage
			if (theirs.isShieldRaised() && tip.distanceTo(middle) < SandmasteryConstants.FIELD_RADIUS + 0.5 && MiscHelper.inShieldCone(other.getLookAngle(), tip.subtract(other.getEyePosition())))
			{
				shieldClash(living, submodule, other, theirs, tip, now);
				return;
			}
			//from the side: the tip touches a ribbon in their field, which fizzles and stops the strike
			if (theirs.fieldCount() > 0 && tip.distanceTo(middle) < SandmasteryConstants.FIELD_RADIUS)
			{
				theirs.fizzle(other, tip);
				submodule.endStrike(now, EXTEND_TICKS);
				return;
			}
		}

		Optional<Entity> hit = living.level().getEntities(living, swept, e -> e.isPickable() && !e.isSpectator())
				.stream()
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(previous)));
		if (hit.isPresent())
		{
			Entity struck = hit.get();
			if (struck instanceof DiemTargetEntity diemTarget && living instanceof ServerPlayer player)
			{
				diemTarget.onStrikeHit(player);
			}
			else
			{
				DamageSource source = living instanceof Player player ? living.damageSources().playerAttack(player) : living.damageSources().mobAttack(living);
				struck.hurt(source, 2 + n);
			}
			submodule.endStrike(now, EXTEND_TICKS);
		}
	}

	//both ribbons fizzle, unless one master is practiced enough that only the other's does
	private static void clash(LivingEntity us, SandmasterySpiritwebSubmodule ours, Player them, SandmasterySpiritwebSubmodule theirs, Vec3 at, long now)
	{
		double onlyOne = RibbonRules.onlyWeakerFizzlesChance(ours.getMasteryXp(), theirs.getMasteryXp(), SandmasteryConfigs.SERVER.FIZZLE_XP_SCALE.get());
		boolean onlyWeaker = us.getRandom().nextDouble() < onlyOne;
		boolean weAreWeaker = ours.getMasteryXp() < theirs.getMasteryXp();
		if (!onlyWeaker || weAreWeaker)
		{
			ours.fizzle(us, at);
			ours.endStrike(now, EXTEND_TICKS);
		}
		if (!onlyWeaker || !weAreWeaker)
		{
			theirs.fizzle(them, at);
			theirs.endStrike(now, EXTEND_TICKS);
		}
	}

	//like a head-on clash with the shield's master counted as more practised; the strike is stopped either way
	private static void shieldClash(LivingEntity us, SandmasterySpiritwebSubmodule ours, Player them, SandmasterySpiritwebSubmodule theirs, Vec3 at, long now)
	{
		int scale = SandmasteryConfigs.SERVER.FIZZLE_XP_SCALE.get();
		int shieldXp = theirs.getMasteryXp() + scale / 2;
		boolean onlyWeaker = us.getRandom().nextDouble() < RibbonRules.onlyWeakerFizzlesChance(ours.getMasteryXp(), shieldXp, scale);
		boolean weAreWeaker = ours.getMasteryXp() < shieldXp;
		if (!onlyWeaker || weAreWeaker)
		{
			ours.fizzle(us, at);
		}
		if (!onlyWeaker || !weAreWeaker)
		{
			theirs.fizzle(them, at);
		}
		ours.endStrike(now, EXTEND_TICKS);
	}
}

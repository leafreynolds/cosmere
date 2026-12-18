package leaf.cosmere.sandmastery.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

//passive step-assist: ribbons press small footholds into the block ahead so the master steps up it like a slab
public class MasteryStair extends SandmasteryManifestation
{
	public static final int ACTION_TICKS = 6;
	private static final ResourceLocation STEP_MODIFIER = Sandmastery.rl("stair");
	//vanilla players step up 0.6 without help
	private static final double VANILLA_STEP = 0.6;

	public MasteryStair(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return now - submodule.getActionTick(mastery) < ACTION_TICKS;
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		LivingEntity living = data.getLiving();
		Vec3 before = submodule.getLastPos();
		//this tick's movement in the master's own frame, so "up" and "the way they came" follow their gravity
		Direction gravity = GravityChangerAPI.getGravityDirection(living);
		Vec3 moved = RotationUtil.vecWorldToPlayer(living.position().subtract(before), gravity);
		double rise = moved.y;
		//on the ground before and after, and up more than vanilla stepping manages in a single tick
		if (!living.onGround() || !submodule.wasOnGround() || rise <= VANILLA_STEP - 0.05 || rise > RibbonRules.stairStepHeight(n) + 0.05)
		{
			return;
		}
		if (!submodule.spend(data, 0.5 * rise))
		{
			return;
		}
		//the face of the block stepped onto that the master came from
		Direction face = Direction.getNearest(-moved.x, 0, -moved.z);
		if (!face.getAxis().isHorizontal())
		{
			face = Direction.fromYRot(living.getYRot()).getOpposite();
		}
		face = RotationUtil.dirPlayerToWorld(face, gravity);
		BlockPos block = MiscHelper.feetBlock(living).relative(gravity);
		Vec3 topEdge = Vec3.atCenterOf(block).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)).add(RotationUtil.vecPlayerToWorld(0, 0.5, 0, gravity));
		submodule.setStairFace(face);
		submodule.markAction(mastery, now, topEdge);
	}

	@Override
	public void tickAlways(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		LivingEntity living = data.getLiving();
		AttributeInstance step = living.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null)
		{
			int ribbons = submodule.getAllocated(mastery);
			//no sand in the ribbons, no footholds
			double extra = ribbons > 0 && submodule.getRibbonCharge() > 0 ? RibbonRules.stairStepHeight(ribbons) - VANILLA_STEP : 0;
			AttributeModifier current = step.getModifier(STEP_MODIFIER);
			if (current == null ? extra > 0 : current.amount() != extra)
			{
				step.removeModifier(STEP_MODIFIER);
				if (extra > 0)
				{
					step.addTransientModifier(new AttributeModifier(STEP_MODIFIER, extra, AttributeModifier.Operation.ADD_VALUE));
				}
			}
		}
		submodule.rememberPosition(living.position(), living.onGround());
	}
}

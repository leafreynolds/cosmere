package leaf.cosmere.sandmastery.common.manifestation;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

//the field gathered into a shield in front: strong where the master looks, and with their focus on it the rest of the field barely guards
public class MasteryShield extends SandmasteryManifestation
{
	private static final ResourceLocation SLOW_MODIFIER = Sandmastery.rl("shield");

	public MasteryShield(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return submodule.isHotkeyDown(SandmasteryConstants.SHIELD_HOTKEY_FLAG);
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		//held up only while the ribbons can pay for it
		submodule.setShield(submodule.isInUse(mastery) && submodule.spend(data, 0.02), n);
	}

	@Override
	public void tickAlways(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		if (submodule.getAllocated(mastery) <= 0)
		{
			submodule.setShield(false, 0);
		}
		AttributeInstance speed = data.getLiving().getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null)
		{
			return;
		}
		boolean slowed = speed.getModifier(SLOW_MODIFIER) != null;
		if (submodule.isShieldRaised() && !slowed)
		{
			speed.addTransientModifier(new AttributeModifier(SLOW_MODIFIER, -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		else if (!submodule.isShieldRaised() && slowed)
		{
			speed.removeModifier(SLOW_MODIFIER);
		}
	}
}

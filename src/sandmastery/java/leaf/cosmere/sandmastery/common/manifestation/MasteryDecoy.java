package leaf.cosmere.sandmastery.common.manifestation;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.entities.SandDecoyEntity;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

//Kenton's trick: press to send out a sand double of yourself. One at a time; its ribbons are spent holding it together
public class MasteryDecoy extends SandmasteryManifestation
{
	public MasteryDecoy(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Nullable
	private static SandDecoyEntity liveDecoy(ISpiritweb data, SandmasterySpiritwebSubmodule submodule)
	{
		if (submodule.getDecoy() == null || !(data.getLiving().level() instanceof ServerLevel level))
		{
			return null;
		}
		Entity entity = level.getEntity(submodule.getDecoy());
		return entity instanceof SandDecoyEntity decoy && decoy.isAlive() ? decoy : null;
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return liveDecoy(data, submodule) != null;
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		if (!(data.getLiving() instanceof Player player))
		{
			return;
		}
		SandDecoyEntity decoy = liveDecoy(data, submodule);
		if (submodule.wasPressed(SandmasteryConstants.DECOY_HOTKEY_FLAG) && submodule.spend(data, 3))
		{
			if (decoy != null)
			{
				decoy.collapse();
			}
			decoy = SandDecoyEntity.cast(player, 100 + 40 * n);
			submodule.setDecoy(decoy.getUUID());
			submodule.markAction(mastery, now, decoy.getBoundingBox().getCenter());
			return;
		}
		if (decoy == null)
		{
			return;
		}
		if (!submodule.spend(data, 0.05))
		{
			submodule.setDecoy(null);
			return;
		}
		//keeps the tether ribbons following it
		if (player.tickCount % 10 == 0)
		{
			submodule.markAction(mastery, now, decoy.getBoundingBox().getCenter());
		}
	}

	@Override
	public void tickAlways(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		//the decoy notices on its own tick and crumbles
		if (submodule.getDecoy() != null && submodule.getAllocated(mastery) <= 0)
		{
			submodule.setDecoy(null);
		}
	}
}

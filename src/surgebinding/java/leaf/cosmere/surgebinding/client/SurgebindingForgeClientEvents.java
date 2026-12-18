/*
 * File updated ~ 4 - 2 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding.client;

import leaf.cosmere.api.helpers.LashPose;
import leaf.cosmere.client.PowerKeyMappings;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.client.render.BridgeCarryPose;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.entity.bridge.BridgeEntity;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import leaf.cosmere.surgebinding.common.network.packets.DispatchStormlight;
import leaf.cosmere.surgebinding.common.network.packets.LashSelf;
import leaf.cosmere.surgebinding.common.network.packets.RequestStormlight;
import leaf.cosmere.surgebinding.common.network.packets.SummonShardblade;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public class SurgebindingForgeClientEvents
{
	//whether the server last heard the summon key go down
	private static boolean summonHeld = false;

	@SubscribeEvent
	public static void onKey(InputEvent.Key event)
	{
		final LocalPlayer player = Minecraft.getInstance().player;

		if (player == null)
		{
			return;
		}

		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{

			if (isKeyPressed(event, SurgebindingKeybindings.DISPATCH_STORMLIGHT))
			{
				Surgebinding.packetHandler().sendToServer(DispatchStormlight.INSTANCE);
			}
			if (isKeyPressed(event, SurgebindingKeybindings.REQUEST_STORMLIGHT))
			{
				Surgebinding.packetHandler().sendToServer(RequestStormlight.INSTANCE);
			}
		});
	}

	//the summon key is a hold, so follow whether it's down rather than its press and repeat events
	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event)
	{
		final LocalPlayer player = Minecraft.getInstance().player;
		if (player != null)
		{
			//every player in view eases in and out of the head first pose, not just us
			for (Player other : player.clientLevel.players())
			{
				LashPose.tick(other);
			}

			if (SpiritwebCapability.get(player).isPresent())
			{
				final boolean modified = PowerKeyMappings.isDown(SurgebindingKeybindings.LASH_MODIFIER);
				final boolean redirect = PowerKeyMappings.isDown(SurgebindingKeybindings.REDIRECT_MODIFIER);
				//leftImpulse is positive while holding left, negative while holding right
				final int strafe = (int) Math.signum(player.input.leftImpulse);
				final int turn = strafe == 0 && player.input.forwardImpulse < 0 ? 2 : strafe;
				while (PowerKeyMappings.consumeClick(SurgebindingKeybindings.LASH))
				{
					SurgeGravitation.LashAction action = redirect ? SurgeGravitation.LashAction.REDIRECT
							: modified ? SurgeGravitation.LashAction.HALF : SurgeGravitation.LashAction.FULL;
					Surgebinding.packetHandler().sendToServer(new LashSelf(action, turn, SurgebindingConfigs.CLIENT.lashSnapAngle.get().floatValue()));
				}
				while (PowerKeyMappings.consumeClick(SurgebindingKeybindings.UNLASH))
				{
					Surgebinding.packetHandler().sendToServer(new LashSelf(modified ? SurgeGravitation.LashAction.REMOVE_ALL : SurgeGravitation.LashAction.REMOVE_CLOSEST, 0, 0));
				}
			}
		}

		final KeyMapping key = PowerKeyMappings.get(SurgebindingKeybindings.SHARDBLADE);
		if (key == null || Minecraft.getInstance().player == null)
		{
			summonHeld = false;
			return;
		}
		//repeats queue clicks too, all that matters is whether any came
		boolean clicked = false;
		while (key.consumeClick())
		{
			clicked = true;
		}
		//screens and lost focus let go of keys too
		final boolean down = key.isDown();
		if (down != summonHeld)
		{
			summonHeld = down;
			Surgebinding.packetHandler().sendToServer(down ? SummonShardblade.PRESS : SummonShardblade.RELEASE);
		}
		else if (clicked && !down)
		{
			//a tap shorter than a tick, still dismisses a held blade
			Surgebinding.packetHandler().sendToServer(SummonShardblade.PRESS);
			Surgebinding.packetHandler().sendToServer(SummonShardblade.RELEASE);
		}
	}

	//carriers hold the bridge overhead
	@SubscribeEvent
	public static void onRenderPlayer(RenderPlayerEvent.Pre event)
	{
		if (BridgeEntity.carriedBy(event.getEntity()) != null)
		{
			PlayerModel<?> model = event.getRenderer().getModel();
			model.rightArmPose = BridgeCarryPose.CARRY.getValue();
			model.leftArmPose = BridgeCarryPose.CARRY.getValue();
		}
	}

	//hide hands while carrying
	@SubscribeEvent
	public static void onRenderHand(RenderHandEvent event)
	{
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && BridgeEntity.carriedBy(player) != null)
		{
			event.setCanceled(true);
		}
	}

	private static boolean isKeyPressed(InputEvent.Key event, KeyMapping keyBinding)
	{
		KeyMapping key = PowerKeyMappings.get(keyBinding);
		if (key == null)
		{
			return false;
		}
		return event.getKey() == key.getKey().getValue() && key.consumeClick();
	}

}

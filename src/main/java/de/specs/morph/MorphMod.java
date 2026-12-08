package de.specs.morph;

import com.mojang.serialization.Codec;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class MorphMod implements ModInitializer {
	public static final String MOD_ID = "morphchallenge";

	/** The mob a player currently is, e.g. "minecraft:enderman". Saved, kept after death, visible to everyone. */
	public static final AttachmentType<String> FORM = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(MOD_ID, "form"),
			builder -> builder
					.persistent(Codec.STRING)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

	/** Are name tags hidden for everyone right now? */
	public static boolean hideNames = false;

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(Net.AbilityPayload.TYPE, Net.AbilityPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.FxPayload.TYPE, Net.FxPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Net.HideNamesPayload.TYPE, Net.HideNamesPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.HideNamesPayload.TYPE, Net.HideNamesPayload.CODEC);

		// Hide Names (for hide & seek): one setting for the whole server, anyone can switch it
		ServerPlayNetworking.registerGlobalReceiver(Net.HideNamesPayload.TYPE, (payload, context) ->
				context.server().execute(() -> setHideNames(context.server(), payload.hide(), context.player())));
		PayloadTypeRegistry.serverboundPlay().register(Net.MapPayload.TYPE, Net.MapPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Net.MapPayload.TYPE, (payload, context) ->
				context.server().execute(() -> Maps.onPayload(context.player(), payload.map())));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				server.execute(() -> ServerPlayNetworking.send(handler.getPlayer(), new Net.HideNamesPayload(hideNames))));

		ServerPlayNetworking.registerGlobalReceiver(Net.AbilityPayload.TYPE, (payload, context) ->
				context.server().execute(() -> Morphs.useAbility(context.player())));

		ServerLivingEntityEvents.AFTER_DEATH.register(Morphs::onKill);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
				world.isClientSide() ? net.minecraft.world.InteractionResult.PASS : Extras.interact(player, hand, entity));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> Morphs.allowDamage(entity, source));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Morphs.applyForm(newPlayer, true));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Morphs.forget(handler.getPlayer().getUUID()));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Morphs.tick(player);
				Morphs.tickRam(player);
			}
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
			dispatcher.register(Commands.literal("morph")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.literal("random")
							.executes(ctx -> {
								Morphs.morphRandom(ctx.getSource().getPlayerOrException());
								return 1;
							})
							.then(Commands.argument("targets", EntityArgument.players())
									.executes(ctx -> {
										for (ServerPlayer p : EntityArgument.getPlayers(ctx, "targets")) Morphs.morphRandom(p);
										return 1;
									})))
					.then(Commands.argument("mob", ResourceArgument.resource(buildContext, Registries.ENTITY_TYPE))
							.suggests(SuggestionProviders.cast(SuggestionProviders.SUMMONABLE_ENTITIES))
							.executes(ctx -> {
								EntityType<?> type = ResourceArgument.getSummonableEntityType(ctx, "mob").value();
								return morphCommand(ctx.getSource().getPlayerOrException(), type, ctx.getSource());
							})
							.then(Commands.argument("targets", EntityArgument.players())
									.executes(ctx -> {
										EntityType<?> type = ResourceArgument.getSummonableEntityType(ctx, "mob").value();
										int n = 0;
										for (ServerPlayer p : EntityArgument.getPlayers(ctx, "targets")) n += morphCommand(p, type, ctx.getSource());
										return n;
									}))));

			dispatcher.register(Commands.literal("unmorph")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.executes(ctx -> {
						Morphs.morph(ctx.getSource().getPlayerOrException(), null, true);
						return 1;
					})
					.then(Commands.argument("targets", EntityArgument.players())
							.executes(ctx -> {
								for (ServerPlayer p : EntityArgument.getPlayers(ctx, "targets")) Morphs.morph(p, null, true);
								return 1;
							})));
		});
	}

	/** Switch Hide Names for everyone. {@code by}: who switched it (for the chat message), or null. */
	public static void setHideNames(net.minecraft.server.MinecraftServer server, boolean hide, @org.jspecify.annotations.Nullable ServerPlayer by) {
		boolean changed = hideNames != hide;
		hideNames = hide;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, new Net.HideNamesPayload(hide));
			if (changed) {
				String who = by == null ? "" : by.getName().getString() + " ";
				p.sendSystemMessage(Component.literal("§6[Morph] §f" + who + (hide ? "§7Name tags are now hidden." : "§7Name tags are visible again.")));
			}
		}
	}

	private static int morphCommand(ServerPlayer player, EntityType<?> type, net.minecraft.commands.CommandSourceStack source) {
		Entity test = type.create(player.level(), EntitySpawnReason.COMMAND);
		boolean ok = test != null && Morphs.canBecome(test);
		if (test != null) test.discard();
		if (!ok) {
			source.sendFailure(Component.literal("You can't turn into that."));
			return 0;
		}
		Morphs.morph(player, type, true);
		return 1;
	}
}

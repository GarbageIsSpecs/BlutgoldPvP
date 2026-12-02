package de.specs.morph;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Messages between game client and server. */
public final class Net {
	private Net() {}

	/** Client → server: the ability key was pressed. */
	public record AbilityPayload(int unused) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<AbilityPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, "ability"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AbilityPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, AbilityPayload::unused,
				AbilityPayload::new);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: a visual effect on a player ("fuse" = creeper starts to swell). */
	public record FxPayload(int entityId, String kind) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<FxPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, "fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FxPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, FxPayload::entityId,
				ByteBufCodecs.stringUtf8(64), FxPayload::kind,
				FxPayload::new);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Both directions: client asks to hide/show names; server tells everyone the current setting. */
	public record HideNamesPayload(boolean hide) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<HideNamesPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, "hide_names"));
		public static final StreamCodec<RegistryFriendlyByteBuf, HideNamesPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, HideNamesPayload::hide,
				HideNamesPayload::new);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: start a map ("FARM", ...) or "leave". */
	public record MapPayload(String map) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<MapPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(MorphMod.MOD_ID, "map"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MapPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(32), MapPayload::map,
				MapPayload::new);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}

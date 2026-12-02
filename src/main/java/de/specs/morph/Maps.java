package de.specs.morph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Hide & seek maps. Each map is built high up in the sky, far away from the normal world,
 * inside an invisible barrier box so nobody (and no animal) can leave.
 */
public final class Maps {
	private Maps() {}

	public enum GameMap {
		FARM("Farm"), AQUARIUM("Aquarium"), VILLAGE("Village"), FOREST("Forest");

		public final String label;

		GameMap(String label) {
			this.label = label;
		}
	}

	/** Size of every map (inside the barrier box). */
	private static final int SIZE = 48;
	private static final int Y = 230;
	private static final int HEIGHT = 22;

	private record Return(ResourceKey<Level> dimension, double x, double y, double z, float yRot, float xRot) {}

	/** Where each player was before joining a map, so "Back to world" can bring them back. */
	private static final Map<UUID, Return> RETURNS = new HashMap<>();

	private static int originX(GameMap map) {
		return 30000 + map.ordinal() * 256;
	}

	private static final int ORIGIN_Z = 30000;

	// ------------------------------------------------------------------ starting / leaving

	public static void start(MinecraftServer server, GameMap map) {
		ServerLevel level = server.overworld();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.sendSystemMessage(Component.literal("§6[Morph] §7Building map §f" + map.label + "§7..."));
		}

		int x0 = originX(map), z0 = ORIGIN_Z;
		for (int cx = (x0 - 2) >> 4; cx <= (x0 + SIZE + 2) >> 4; cx++) {
			for (int cz = (z0 - 2) >> 4; cz <= (z0 + SIZE + 2) >> 4; cz++) {
				level.setChunkForced(cx, cz, true);
			}
		}

		// remove animals left over from a previous round
		AABB area = new AABB(x0 - 2, Y - 3, z0 - 2, x0 + SIZE + 2, Y + HEIGHT + 2, z0 + SIZE + 2);
		for (Entity e : level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer))) e.discard();

		Builder b = new Builder(level, x0, Y, z0);
		b.clear();
		b.shell();
		List<BlockPos> spawns = switch (map) {
			case FARM -> b.farm();
			case AQUARIUM -> b.aquarium();
			case VILLAGE -> b.village();
			case FOREST -> b.forest();
		};

		// everyone joins, names get hidden
		RandomSource random = level.getRandom();
		int i = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			// remember where they came from (only the first time, switching maps keeps the original spot)
			if (!RETURNS.containsKey(p.getUUID())) {
				RETURNS.put(p.getUUID(), new Return(p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
			}
			BlockPos s = spawns.get(i++ % spawns.size());
			p.teleportTo(level, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, Set.of(), random.nextFloat() * 360.0F, 0.0F, false);
			p.resetFallDistance();
			if (map == GameMap.AQUARIUM) {
				p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 60 * 15, 0, false, false, true));
			}
			p.sendSystemMessage(Component.literal("§6[Morph] §fMap: §e" + map.label
					+ "§f. Hider: kill an animal to become it, then blend in! Seeker: find them."));
		}
		MorphMod.setHideNames(server, true, null);
	}

	public static void leave(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!RETURNS.containsKey(p.getUUID()) && !inAnyMap(p)) continue;
			Return r = RETURNS.remove(p.getUUID());
			ServerLevel target = r == null ? null : server.getLevel(r.dimension());
			if (target == null) {
				ServerLevel overworld = server.overworld();
				int y = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
				p.teleportTo(overworld, 0.5, y, 0.5, Set.of(), p.getYRot(), 0.0F, false);
			} else {
				p.teleportTo(target, r.x(), r.y(), r.z(), Set.of(), r.yRot(), r.xRot(), false);
			}
			p.removeEffect(MobEffects.WATER_BREATHING);
			p.resetFallDistance();
		}
		MorphMod.setHideNames(server, false, null);
	}

	public static boolean inAnyMap(ServerPlayer p) {
		if (p.level().dimension() != Level.OVERWORLD) return false;
		if (p.getY() < Y - 10 || p.getZ() < ORIGIN_Z - 10 || p.getZ() > ORIGIN_Z + SIZE + 10) return false;
		for (GameMap m : GameMap.values()) {
			int x0 = originX(m);
			if (p.getX() > x0 - 10 && p.getX() < x0 + SIZE + 10) return true;
		}
		return false;
	}

	public static void onPayload(ServerPlayer player, String id) {
		MinecraftServer server = player.level().getServer();
		if (id.equals("leave")) {
			leave(server);
			return;
		}
		for (GameMap m : GameMap.values()) {
			if (m.name().equalsIgnoreCase(id)) start(server, m);
		}
	}

	// ------------------------------------------------------------------ building

	private static final class Builder {
		final ServerLevel level;
		final int x0, y, z0;
		final RandomSource random;
		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		Builder(ServerLevel level, int x0, int y, int z0) {
			this.level = level;
			this.x0 = x0;
			this.y = y;
			this.z0 = z0;
			this.random = RandomSource.create(x0);
		}

		/** Place a block, x/z relative to the map corner, y relative to the floor (0 = standing height). */
		void set(int x, int dy, int z, BlockState state) {
			this.level.setBlock(this.pos.set(this.x0 + x, this.y + dy, this.z0 + z), state, Block.UPDATE_ALL);
		}

		void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
			for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
				for (int dy = Math.min(y1, y2); dy <= Math.max(y1, y2); dy++)
					for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, dy, z, state);
		}

		/** Walls only (no floor or roof). */
		void walls(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
			fill(x1, y1, z1, x2, y2, z1, state);
			fill(x1, y1, z2, x2, y2, z2, state);
			fill(x1, y1, z1, x1, y2, z2, state);
			fill(x2, y1, z1, x2, y2, z2, state);
		}

		void clear() {
			BlockState air = Blocks.AIR.defaultBlockState();
			for (int x = -2; x <= SIZE + 1; x++)
				for (int dy = -3; dy <= HEIGHT + 1; dy++)
					for (int z = -2; z <= SIZE + 1; z++) {
						this.pos.set(this.x0 + x, this.y + dy, this.z0 + z);
						if (!this.level.getBlockState(this.pos).isAir()) this.level.setBlock(this.pos, air, Block.UPDATE_CLIENTS);
					}
		}

		/** Invisible barrier box around the map. */
		void shell() {
			BlockState barrier = Blocks.BARRIER.defaultBlockState();
			walls(-1, -2, -1, SIZE, HEIGHT, SIZE, barrier);
			fill(-1, HEIGHT, -1, SIZE, HEIGHT, SIZE, barrier);
			fill(-1, -3, -1, SIZE, -3, SIZE, barrier);
		}

		void floor(BlockState top) {
			fill(0, -2, 0, SIZE - 1, -2, SIZE - 1, Blocks.DIRT.defaultBlockState());
			fill(0, -1, 0, SIZE - 1, -1, SIZE - 1, top);
		}

		BlockState fence() {
			return Blocks.OAK_FENCE.defaultBlockState();
		}

		void spawn(EntityType<?> type, int count, int x1, int z1, int x2, int z2, int dy) {
			for (int i = 0; i < count; i++) {
				int x = x1 + this.random.nextInt(Math.max(1, x2 - x1 + 1));
				int z = z1 + this.random.nextInt(Math.max(1, z2 - z1 + 1));
				Entity e = type.spawn(this.level, new BlockPos(this.x0 + x, this.y + dy, this.z0 + z), EntitySpawnReason.COMMAND);
				if (e instanceof Mob mob) mob.setPersistenceRequired();
			}
		}

		BlockPos at(int x, int dy, int z) {
			return new BlockPos(this.x0 + x, this.y + dy, this.z0 + z);
		}

		void lantern(int x, int z) {
			set(x, 0, z, Blocks.OAK_FENCE.defaultBlockState());
			set(x, 1, z, Blocks.OAK_FENCE.defaultBlockState());
			set(x, 2, z, Blocks.LANTERN.defaultBlockState());
		}

		void tree(int x, int z, BlockState log, BlockState leaves, int height) {
			BlockState leaf = leaves.setValue(BlockStateProperties.PERSISTENT, true);
			for (int dy = 0; dy < height; dy++) set(x, dy, z, log);
			int top = height - 1;
			for (int dx = -2; dx <= 2; dx++)
				for (int dz = -2; dz <= 2; dz++)
					for (int dy = top - 2; dy <= top + 1; dy++) {
						int r = dy >= top ? 1 : 2;
						if (Math.abs(dx) > r || Math.abs(dz) > r) continue;
						if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
						if (dx == 0 && dz == 0 && dy <= top) continue;
						set(x + dx, dy, z + dz, leaf);
					}
		}

		void hut(int x1, int z1, int x2, int z2, Direction doorSide) {
			BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
			BlockState log = Blocks.OAK_LOG.defaultBlockState();
			walls(x1, 0, z1, x2, 3, z2, planks);
			for (int[] c : new int[][] {{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) fill(c[0], 0, c[1], c[0], 3, c[1], log);
			fill(x1 - 1, 4, z1 - 1, x2 + 1, 4, z2 + 1, Blocks.SPRUCE_PLANKS.defaultBlockState());
			int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
			// windows
			set(x1, 1, mz, Blocks.GLASS_PANE.defaultBlockState());
			set(x2, 1, mz, Blocks.GLASS_PANE.defaultBlockState());
			// door opening
			int dx = doorSide == Direction.NORTH || doorSide == Direction.SOUTH ? mx : (doorSide == Direction.WEST ? x1 : x2);
			int dz = doorSide == Direction.WEST || doorSide == Direction.EAST ? mz : (doorSide == Direction.NORTH ? z1 : z2);
			BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, doorSide.getOpposite());
			set(dx, 0, dz, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
			set(dx, 1, dz, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
			set(mx, 3, mz, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		}

		// ------------------------------------------------------------------ the maps

		List<BlockPos> farm() {
			floor(Blocks.GRASS_BLOCK.defaultBlockState());
			// main path through the middle
			fill(22, -1, 0, 25, -1, SIZE - 1, Blocks.DIRT_PATH.defaultBlockState());
			fill(0, -1, 22, SIZE - 1, -1, 25, Blocks.DIRT_PATH.defaultBlockState());
			walls(0, 0, 0, SIZE - 1, 0, SIZE - 1, fence());

			// four animal pens
			int[][] pens = {{2, 2, 20, 20}, {27, 2, 45, 20}, {2, 27, 20, 45}, {27, 27, 45, 45}};
			for (int[] p : pens) {
				walls(p[0], 0, p[1], p[2], 0, p[3], fence());
				int gx = (p[0] + p[2]) / 2;
				int gz = p[1] < 22 ? p[3] : p[1];
				set(gx, 0, gz, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
				// water trough + hay in every pen
				fill(p[0] + 2, -1, p[1] + 2, p[0] + 4, -1, p[1] + 2, Blocks.WATER.defaultBlockState());
				set(p[2] - 2, 0, p[1] + 2, Blocks.HAY_BLOCK.defaultBlockState());
				set(p[2] - 3, 0, p[1] + 2, Blocks.HAY_BLOCK.defaultBlockState());
				set(p[2] - 2, 1, p[1] + 2, Blocks.HAY_BLOCK.defaultBlockState());
				set(p[0] + 2, 0, p[3] - 2, Blocks.HAY_BLOCK.defaultBlockState());
			}
			// little barn shelters inside two pens
			hut(5, 9, 11, 15, Direction.EAST);
			hut(36, 34, 42, 40, Direction.WEST);
			// a wheat field corner in the sheep pen
			for (int x = 30; x <= 36; x++)
				for (int z = 5; z <= 9; z++) {
					set(x, -1, z, Blocks.FARMLAND.defaultBlockState());
					set(x, 0, z, Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7));
				}
			set(33, -1, 7, Blocks.WATER.defaultBlockState());
			set(33, 0, 7, Blocks.AIR.defaultBlockState());
			lantern(21, 21);
			lantern(26, 26);
			lantern(21, 26);
			lantern(26, 21);

			spawn(EntityTypes.COW, 12, 4, 4, 18, 18, 0);
			spawn(EntityTypes.SHEEP, 12, 29, 11, 43, 18, 0);
			spawn(EntityTypes.PIG, 12, 4, 29, 18, 43, 0);
			spawn(EntityTypes.CHICKEN, 16, 29, 29, 43, 33, 0);
			return List.of(at(23, 0, 23), at(24, 0, 24), at(23, 0, 24), at(24, 0, 23));
		}

		List<BlockPos> aquarium() {
			floor(Blocks.POLISHED_ANDESITE.defaultBlockState());
			// the tank: glass walls, sand floor, full of water
			int a = 4, bnd = SIZE - 5, top = 12;
			walls(a, -1, a, bnd, top, bnd, Blocks.GLASS.defaultBlockState());
			fill(a + 1, -1, a + 1, bnd - 1, -1, bnd - 1, Blocks.SAND.defaultBlockState());
			fill(a + 1, 0, a + 1, bnd - 1, top - 1, bnd - 1, Blocks.WATER.defaultBlockState());
			// sea lantern lights on the floor and top rim
			for (int x = a + 4; x < bnd; x += 7)
				for (int z = a + 4; z < bnd; z += 7) set(x, -1, z, Blocks.SEA_LANTERN.defaultBlockState());
			walls(a, top + 1, a, bnd, top + 1, bnd, Blocks.PRISMARINE_BRICKS.defaultBlockState());
			// plants and coral
			BlockState[] coralBlocks = {Blocks.TUBE_CORAL_BLOCK.defaultBlockState(), Blocks.BRAIN_CORAL_BLOCK.defaultBlockState(),
					Blocks.FIRE_CORAL_BLOCK.defaultBlockState(), Blocks.HORN_CORAL_BLOCK.defaultBlockState(), Blocks.BUBBLE_CORAL_BLOCK.defaultBlockState()};
			BlockState[] corals = {Blocks.TUBE_CORAL.defaultBlockState(), Blocks.BRAIN_CORAL.defaultBlockState(), Blocks.FIRE_CORAL.defaultBlockState()};
			for (int i = 0; i < 40; i++) {
				int x = a + 2 + this.random.nextInt(bnd - a - 3), z = a + 2 + this.random.nextInt(bnd - a - 3);
				int kind = this.random.nextInt(3);
				if (kind == 0) {
					int h = 3 + this.random.nextInt(7);
					for (int dy = 0; dy < h; dy++) set(x, dy, z, Blocks.KELP_PLANT.defaultBlockState());
				} else if (kind == 1) {
					set(x, 0, z, coralBlocks[this.random.nextInt(coralBlocks.length)]);
					set(x, 1, z, corals[this.random.nextInt(corals.length)].setValue(BlockStateProperties.WATERLOGGED, true));
				} else {
					set(x, 0, z, Blocks.SEAGRASS.defaultBlockState());
				}
			}
			// a sunken rock pile in the middle to hide behind
			fill(20, 0, 20, 26, 2, 26, Blocks.COBBLESTONE.defaultBlockState());
			fill(21, 3, 21, 25, 4, 25, Blocks.MOSS_BLOCK.defaultBlockState());

			int sx1 = a + 1, sz1 = a + 1, sx2 = bnd - 1, sz2 = bnd - 1;
			spawn(EntityTypes.COD, 12, sx1, sz1, sx2, sz2, 5);
			spawn(EntityTypes.SALMON, 10, sx1, sz1, sx2, sz2, 5);
			spawn(EntityTypes.TROPICAL_FISH, 16, sx1, sz1, sx2, sz2, 4);
			spawn(EntityTypes.PUFFERFISH, 5, sx1, sz1, sx2, sz2, 6);
			spawn(EntityTypes.SQUID, 5, sx1, sz1, sx2, sz2, 7);
			spawn(EntityTypes.GLOW_SQUID, 3, sx1, sz1, sx2, sz2, 7);
			spawn(EntityTypes.TURTLE, 4, sx1, sz1, sx2, sz2, 1);
			spawn(EntityTypes.DOLPHIN, 2, sx1, sz1, sx2, sz2, 8);
			// players start on the walkway around the tank
			return List.of(at(2, 0, 2), at(SIZE - 3, 0, SIZE - 3), at(2, 0, SIZE - 3), at(SIZE - 3, 0, 2));
		}

		List<BlockPos> village() {
			floor(Blocks.GRASS_BLOCK.defaultBlockState());
			walls(0, 0, 0, SIZE - 1, 1, SIZE - 1, Blocks.COBBLESTONE_WALL.defaultBlockState());
			// plaza and roads
			fill(16, -1, 16, 31, -1, 31, Blocks.COBBLESTONE.defaultBlockState());
			fill(22, -1, 1, 25, -1, SIZE - 2, Blocks.DIRT_PATH.defaultBlockState());
			fill(1, -1, 22, SIZE - 2, -1, 25, Blocks.DIRT_PATH.defaultBlockState());
			// well in the middle
			walls(22, 0, 22, 25, 0, 25, Blocks.COBBLESTONE.defaultBlockState());
			fill(23, -1, 23, 24, -1, 24, Blocks.WATER.defaultBlockState());
			for (int[] c : new int[][] {{22, 22}, {25, 22}, {22, 25}, {25, 25}}) fill(c[0], 1, c[1], c[0], 2, c[1], fence());
			fill(22, 3, 22, 25, 3, 25, Blocks.OAK_SLAB.defaultBlockState());
			set(19, 0, 19, Blocks.BELL.defaultBlockState());
			// houses
			hut(4, 4, 12, 11, Direction.SOUTH);
			hut(35, 4, 43, 11, Direction.SOUTH);
			hut(4, 36, 12, 43, Direction.NORTH);
			hut(35, 36, 43, 43, Direction.NORTH);
			hut(4, 15, 10, 20, Direction.EAST);
			hut(37, 27, 43, 32, Direction.WEST);
			// market stalls, hay, gardens
			for (int x : new int[] {17, 29}) {
				fill(x, 0, 28, x + 2, 0, 28, Blocks.OAK_PLANKS.defaultBlockState());
				fill(x, 2, 28, x + 2, 2, 30, Blocks.OAK_SLAB.defaultBlockState());
				set(x, 1, 30, fence());
				set(x + 2, 1, 30, fence());
				set(x + 1, 1, 28, Blocks.PUMPKIN.defaultBlockState());
			}
			fill(14, 0, 4, 18, 0, 5, Blocks.HAY_BLOCK.defaultBlockState());
			for (int x = 28; x <= 33; x++)
				for (int z = 13; z <= 18; z++) {
					set(x, -1, z, Blocks.FARMLAND.defaultBlockState());
					set(x, 0, z, (x % 2 == 0 ? Blocks.CARROTS : Blocks.WHEAT).defaultBlockState().setValue(BlockStateProperties.AGE_7, 7));
				}
			set(30, -1, 15, Blocks.WATER.defaultBlockState());
			set(30, 0, 15, Blocks.AIR.defaultBlockState());
			lantern(15, 15);
			lantern(32, 32);
			lantern(15, 32);
			lantern(32, 15);

			spawn(EntityTypes.VILLAGER, 16, 14, 14, 33, 33, 0);
			spawn(EntityTypes.CAT, 4, 14, 14, 33, 33, 0);
			spawn(EntityTypes.IRON_GOLEM, 1, 20, 28, 26, 32, 0);
			spawn(EntityTypes.CHICKEN, 5, 14, 3, 20, 8, 0);
			return List.of(at(23, 0, 18), at(18, 0, 23), at(29, 0, 23), at(23, 0, 29));
		}

		List<BlockPos> forest() {
			floor(Blocks.GRASS_BLOCK.defaultBlockState());
			walls(0, 0, 0, SIZE - 1, 0, SIZE - 1, fence());
			// patches of podzol and moss
			for (int i = 0; i < 25; i++) {
				int cx = 2 + this.random.nextInt(SIZE - 4), cz = 2 + this.random.nextInt(SIZE - 4);
				BlockState ground = this.random.nextBoolean() ? Blocks.PODZOL.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
				fill(cx - 1, -1, cz - 1, cx + 1, -1, cz + 1, ground);
			}
			// a small pond
			fill(30, -1, 30, 36, -1, 35, Blocks.WATER.defaultBlockState());
			fill(31, -2, 31, 35, -2, 34, Blocks.WATER.defaultBlockState());
			set(32, 0, 31, Blocks.LILY_PAD.defaultBlockState());
			set(34, 0, 33, Blocks.LILY_PAD.defaultBlockState());
			// trees
			BlockState[][] kinds = {
					{Blocks.OAK_LOG.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState()},
					{Blocks.BIRCH_LOG.defaultBlockState(), Blocks.BIRCH_LEAVES.defaultBlockState()},
					{Blocks.SPRUCE_LOG.defaultBlockState(), Blocks.SPRUCE_LEAVES.defaultBlockState()}};
			for (int i = 0; i < 26; i++) {
				int x = 3 + this.random.nextInt(SIZE - 6), z = 3 + this.random.nextInt(SIZE - 6);
				if (x >= 28 && x <= 38 && z >= 28 && z <= 37) continue; // not in the pond
				if (Math.abs(x - 23) < 4 && Math.abs(z - 23) < 4) continue; // keep the start free
				BlockState[] k = kinds[this.random.nextInt(kinds.length)];
				tree(x, z, k[0], k[1], 5 + this.random.nextInt(3));
			}
			// bushes, ferns, flowers, berry bushes
			for (int i = 0; i < 160; i++) {
				int x = 1 + this.random.nextInt(SIZE - 2), z = 1 + this.random.nextInt(SIZE - 2);
				this.pos.set(this.x0 + x, this.y, this.z0 + z);
				if (!this.level.getBlockState(this.pos).isAir()) continue;
				this.pos.set(this.x0 + x, this.y - 1, this.z0 + z);
				if (this.level.getBlockState(this.pos).is(Blocks.WATER)) continue;
				int r = this.random.nextInt(10);
				BlockState plant = r < 4 ? Blocks.SHORT_GRASS.defaultBlockState() : r < 6 ? Blocks.FERN.defaultBlockState()
						: r < 7 ? Blocks.POPPY.defaultBlockState() : r < 8 ? Blocks.DANDELION.defaultBlockState()
						: r < 9 ? Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3)
						: Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
				set(x, 0, z, plant);
			}
			// fallen log and a campfire spot
			fill(8, 0, 38, 13, 0, 38, Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
			set(23, 0, 23, Blocks.AIR.defaultBlockState());
			lantern(20, 20);

			spawn(EntityTypes.FOX, 8, 2, 2, SIZE - 3, SIZE - 3, 0);
			spawn(EntityTypes.SHEEP, 6, 2, 2, SIZE - 3, SIZE - 3, 0);
			spawn(EntityTypes.PIG, 5, 2, 2, SIZE - 3, SIZE - 3, 0);
			spawn(EntityTypes.COW, 4, 2, 2, SIZE - 3, SIZE - 3, 0);
			spawn(EntityTypes.FROG, 4, 30, 30, 36, 35, 0);
			return List.of(at(23, 0, 23), at(24, 0, 23), at(23, 0, 24), at(24, 0, 24));
		}
	}

	/** For the client: list of map ids and labels. */
	public static List<String> ids() {
		List<String> ids = new ArrayList<>();
		for (GameMap m : GameMap.values()) ids.add(m.name());
		return ids;
	}
}

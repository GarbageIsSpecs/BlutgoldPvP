package de.specs.morph;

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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Hide & seek maps. Each map is built high up in the sky, far away from the normal world,
 * inside an invisible barrier box so nobody (and no animal) can leave.
 *
 * Building ideas used: hilly terrain instead of flat ground, mixed materials for texture
 * (cobble / stone / andesite / mossy), log frames, stair roofs with overhangs, chimneys with smoke,
 * flower boxes, lanterns, gravel paths that follow the ground, scarecrows, a fountain on the plaza,
 * and an aquarium with a glass tunnel, colour-grouped coral reefs, a kelp forest and a shipwreck.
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
	static final int SIZE = 64;
	static final int Y = 230;
	static final int HEIGHT = 30;
	static final int DEPTH = 7;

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

		// remove animals and items left over from a previous round
		AABB area = new AABB(x0 - 2, Y - DEPTH - 2, z0 - 2, x0 + SIZE + 2, Y + HEIGHT + 2, z0 + SIZE + 2);
		for (Entity e : level.getEntitiesOfClass(Entity.class, area, e -> !(e instanceof ServerPlayer))) e.discard();

		Builder b = new Builder(level, x0, Y, z0, map.ordinal() * 7919L + 12345L);
		b.clear();
		b.shell();
		List<BlockPos> spawns = switch (map) {
			case FARM -> new FarmMap(b).build();
			case AQUARIUM -> new AquariumMap(b).build();
			case VILLAGE -> new VillageMap(b).build();
			case FOREST -> new ForestMap(b).build();
		};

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
		if (p.getY() < Y - 20 || p.getZ() < ORIGIN_Z - 10 || p.getZ() > ORIGIN_Z + SIZE + 10) return false;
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

	// ================================================================== building tools

	/** A wood/stone style for houses. */
	record Palette(Block log, Block strippedLog, Block planks, Block stairs, Block slab, Block roofStairs, Block roofSlab,
			Block trapdoor, Block door, Block fence, Block leaves) {
		static final Palette OAK = new Palette(Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_STAIRS, Blocks.OAK_SLAB,
				Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_TRAPDOOR, Blocks.OAK_DOOR, Blocks.OAK_FENCE, Blocks.FLOWERING_AZALEA_LEAVES);
		static final Palette SPRUCE = new Palette(Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB,
				Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_FENCE, Blocks.AZALEA_LEAVES);
		static final Palette BIRCH = new Palette(Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_PLANKS, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB,
				Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.BIRCH_TRAPDOOR, Blocks.BIRCH_DOOR, Blocks.BIRCH_FENCE, Blocks.FLOWERING_AZALEA_LEAVES);
		static final Palette DARK = new Palette(Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB,
				Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_FENCE, Blocks.AZALEA_LEAVES);
		static final Palette BARN = new Palette(Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_STAIRS, Blocks.SPRUCE_SLAB,
				Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_FENCE, Blocks.AZALEA_LEAVES);
	}

	static final class Builder {
		final ServerLevel level;
		final int x0, y, z0;
		final RandomSource random;
		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		/** Height of the ground top block (relative to Y) for each column. */
		final int[][] h = new int[SIZE][SIZE];
		final long seed;

		Builder(ServerLevel level, int x0, int y, int z0, long seed) {
			this.level = level;
			this.x0 = x0;
			this.y = y;
			this.z0 = z0;
			this.seed = seed;
			this.random = RandomSource.create(seed);
		}

		// ------------------------------------------------------------ basic block placing

		BlockState s(Block b) {
			return b.defaultBlockState();
		}

		void set(int x, int dy, int z, BlockState state) {
			if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) return;
			this.level.setBlock(this.pos.set(this.x0 + x, this.y + dy, this.z0 + z), state, Block.UPDATE_ALL);
		}

		void set(int x, int dy, int z, Block b) {
			set(x, dy, z, s(b));
		}

		BlockState get(int x, int dy, int z) {
			return this.level.getBlockState(this.pos.set(this.x0 + x, this.y + dy, this.z0 + z));
		}

		boolean air(int x, int dy, int z) {
			return get(x, dy, z).isAir();
		}

		void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
			for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
				for (int dy = Math.min(y1, y2); dy <= Math.max(y1, y2); dy++)
					for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, dy, z, state);
		}

		void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
			fill(x1, y1, z1, x2, y2, z2, s(b));
		}

		BlockState stairs(Block b, Direction facing, boolean upsideDown) {
			return s(b).setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(BlockStateProperties.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
		}

		BlockState slab(Block b, boolean top) {
			return s(b).setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
		}

		BlockState log(Block b, Direction.Axis axis) {
			return s(b).setValue(BlockStateProperties.AXIS, axis);
		}

		BlockState leaves(Block b) {
			return s(b).setValue(BlockStateProperties.PERSISTENT, true);
		}

		/** Open trapdoor stuck to a wall, e.g. a flower box front. */
		BlockState shutter(Block b, Direction facing) {
			return s(b).setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(BlockStateProperties.OPEN, true);
		}

		void tallPlant(int x, int dy, int z, Block b) {
			if (!air(x, dy, z) || !air(x, dy + 1, z)) return;
			set(x, dy, z, s(b).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
			set(x, dy + 1, z, s(b).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
		}

		/** Mixed stone for texture. */
		BlockState stoneMix() {
			int r = this.random.nextInt(10);
			return s(r < 4 ? Blocks.COBBLESTONE : r < 6 ? Blocks.MOSSY_COBBLESTONE : r < 8 ? Blocks.ANDESITE : Blocks.STONE);
		}

		BlockState brickMix() {
			int r = this.random.nextInt(10);
			return s(r < 6 ? Blocks.STONE_BRICKS : r < 8 ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS);
		}

		Block flower() {
			Block[] f = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.ALLIUM, Blocks.RED_TULIP, Blocks.PINK_TULIP,
					Blocks.AZURE_BLUET, Blocks.BLUE_ORCHID};
			return f[this.random.nextInt(f.length)];
		}

		// ------------------------------------------------------------ the box around the map

		void clear() {
			BlockState air = s(Blocks.AIR);
			for (int x = -2; x <= SIZE + 1; x++)
				for (int dy = -DEPTH - 2; dy <= HEIGHT + 1; dy++)
					for (int z = -2; z <= SIZE + 1; z++) {
						this.pos.set(this.x0 + x, this.y + dy, this.z0 + z);
						if (!this.level.getBlockState(this.pos).isAir()) this.level.setBlock(this.pos, air, Block.UPDATE_CLIENTS);
					}
		}

		/** Invisible barrier box around the map. */
		void shell() {
			BlockState barrier = s(Blocks.BARRIER);
			for (int x = -1; x <= SIZE; x++)
				for (int dy = -DEPTH - 1; dy <= HEIGHT; dy++) {
					raw(x, dy, -1, barrier);
					raw(x, dy, SIZE, barrier);
				}
			for (int z = -1; z <= SIZE; z++)
				for (int dy = -DEPTH - 1; dy <= HEIGHT; dy++) {
					raw(-1, dy, z, barrier);
					raw(SIZE, dy, z, barrier);
				}
			for (int x = -1; x <= SIZE; x++)
				for (int z = -1; z <= SIZE; z++) {
					raw(x, HEIGHT, z, barrier);
					raw(x, -DEPTH - 1, z, barrier);
				}
		}

		/** Place without the inside-map check (for the barrier box). */
		void raw(int x, int dy, int z, BlockState state) {
			this.level.setBlock(this.pos.set(this.x0 + x, this.y + dy, this.z0 + z), state, Block.UPDATE_CLIENTS);
		}

		// ------------------------------------------------------------ terrain

		private double hash(int x, int z, int octave) {
			long n = x * 374761393L + z * 668265263L + octave * 2147483647L + this.seed * 1442695040888963407L;
			n = (n ^ (n >> 13)) * 1274126177L;
			return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0;
		}

		private double valueNoise(double x, double z, int octave) {
			int xi = Mth.floor(x), zi = Mth.floor(z);
			double fx = x - xi, fz = z - zi;
			double u = fx * fx * (3 - 2 * fx), v = fz * fz * (3 - 2 * fz);
			double a = hash(xi, zi, octave), b = hash(xi + 1, zi, octave), c = hash(xi, zi + 1, octave), d = hash(xi + 1, zi + 1, octave);
			return Mth.lerp(v, Mth.lerp(u, a, b), Mth.lerp(u, c, d));
		}

		/** Rolling hills between min and max. */
		void hills(int min, int max, double scale) {
			for (int x = 0; x < SIZE; x++)
				for (int z = 0; z < SIZE; z++) {
					double n = valueNoise(x / scale, z / scale, 0) * 0.65 + valueNoise(x / (scale / 2.5), z / (scale / 2.5), 1) * 0.35;
					this.h[x][z] = (int) Math.round(min + n * (max - min));
				}
		}

		/** Make a flat pad for a building at height lvl, with a soft slope around it. */
		void pad(int x1, int z1, int x2, int z2, int lvl, int blend) {
			for (int x = x1 - blend; x <= x2 + blend; x++)
				for (int z = z1 - blend; z <= z2 + blend; z++) {
					if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) continue;
					int dx = Math.max(0, Math.max(x1 - x, x - x2));
					int dz = Math.max(0, Math.max(z1 - z, z - z2));
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d == 0) {
						this.h[x][z] = lvl;
					} else if (d <= blend) {
						double t = d / (blend + 1);
						this.h[x][z] = (int) Math.round(Mth.lerp(t, lvl, this.h[x][z]));
					}
				}
		}

		/** Turn the height map into blocks: stone deep down, dirt, then the top block. */
		void paintTerrain(java.util.function.BiFunction<Integer, Integer, BlockState> top) {
			for (int x = 0; x < SIZE; x++)
				for (int z = 0; z < SIZE; z++) {
					int hh = this.h[x][z];
					for (int dy = -DEPTH; dy < hh; dy++) {
						set(x, dy, z, dy < hh - 3 ? (this.random.nextInt(6) == 0 ? s(Blocks.ANDESITE) : s(Blocks.STONE)) : s(Blocks.DIRT));
					}
					set(x, hh, z, top.apply(x, z));
				}
		}

		/** Standing height on a column (one above the ground block). */
		int ground(int x, int z) {
			return this.h[Mth.clamp(x, 0, SIZE - 1)][Mth.clamp(z, 0, SIZE - 1)] + 1;
		}

		/** A natural looking path: dirt path, gravel and coarse dirt that follow the ground. */
		void path(int x1, int z1, int x2, int z2, int width) {
			int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
			for (int i = 0; i <= steps; i++) {
				int cx = x1 + (int) Math.round((x2 - x1) * (i / (double) Math.max(1, steps)));
				int cz = z1 + (int) Math.round((z2 - z1) * (i / (double) Math.max(1, steps)));
				for (int ox = -width / 2; ox <= (width - 1) / 2; ox++)
					for (int oz = -width / 2; oz <= (width - 1) / 2; oz++) {
						int x = cx + ox, z = cz + oz;
						if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) continue;
						int r = this.random.nextInt(10);
						BlockState b = r < 6 ? s(Blocks.DIRT_PATH) : r < 8 ? s(Blocks.GRAVEL) : s(Blocks.COARSE_DIRT);
						int g = this.h[x][z];
						BlockState top = get(x, g, z);
						if (top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.DIRT) || top.is(Blocks.COARSE_DIRT) || top.is(Blocks.PODZOL)) {
							BlockState above = get(x, g + 1, z);
							if (above.isAir() || !above.isSolid()) {
								set(x, g + 1, z, s(Blocks.AIR));
								set(x, g, z, b);
							}
						}
					}
			}
		}

		// ------------------------------------------------------------ decorations

		/** Big oak with branches and round leaf blobs. */
		void oak(int x, int z, int height) {
			int g = ground(x, z);
			BlockState log = s(Blocks.OAK_LOG);
			for (int dy = 0; dy < height; dy++) set(x, g + dy, z, log);
			int top = g + height;
			blob(x, top, z, 3, Blocks.OAK_LEAVES);
			for (int i = 0; i < 2; i++) {
				Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(this.random);
				int bx = x + d.getStepX() * 2, bz = z + d.getStepZ() * 2, by = g + height - 2;
				set(x + d.getStepX(), by - 1, z + d.getStepZ(), log(Blocks.OAK_LOG, d.getAxis()));
				set(bx, by, bz, log(Blocks.OAK_LOG, d.getAxis()));
				blob(bx, by + 1, bz, 2, Blocks.OAK_LEAVES);
			}
		}

		void birch(int x, int z, int height) {
			int g = ground(x, z);
			for (int dy = 0; dy < height; dy++) set(x, g + dy, z, Blocks.BIRCH_LOG);
			blob(x, g + height - 1, z, 2, Blocks.BIRCH_LEAVES);
			set(x, g + height + 1, z, leaves(Blocks.BIRCH_LEAVES));
		}

		/** Spruce: a cone of leaves from bottom to top, the trunk hidden inside. */
		void spruce(int x, int z, int height) {
			int g = ground(x, z);
			for (int dy = 0; dy < height - 1; dy++) set(x, g + dy, z, Blocks.SPRUCE_LOG);
			BlockState leaf = leaves(Blocks.SPRUCE_LEAVES);
			for (int dy = 2; dy <= height; dy++) {
				double frac = (dy - 2) / (double) Math.max(1, height - 2);
				int rad = (int) Math.round(3.0 * (1.0 - frac));
				if ((dy & 1) == 1 && rad > 1) rad--;
				for (int ox = -rad; ox <= rad; ox++)
					for (int oz = -rad; oz <= rad; oz++) {
						if (ox * ox + oz * oz > rad * rad + 1) continue;
						if (air(x + ox, g + dy, z + oz)) set(x + ox, g + dy, z + oz, leaf);
					}
			}
			set(x, g + height - 1, z, leaf);
			set(x, g + height, z, leaf);
			set(x, g + height + 1, z, leaf);
		}

		/** Round, slightly ragged leaf blob. */
		void blob(int cx, int cy, int cz, int r, Block leaves) {
			BlockState leaf = leaves(leaves);
			for (int ox = -r; ox <= r; ox++)
				for (int oy = -r + 1; oy <= r; oy++)
					for (int oz = -r; oz <= r; oz++) {
						double d = ox * ox + oy * oy * 1.4 + oz * oz;
						if (d > r * r + 0.5) continue;
						if (d > (r - 1) * (r - 1) && this.random.nextInt(4) == 0) continue;
						if (air(cx + ox, cy + oy, cz + oz)) set(cx + ox, cy + oy, cz + oz, leaf);
					}
		}

		void bush(int x, int z) {
			int g = ground(x, z);
			Block b = this.random.nextInt(3) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : this.random.nextBoolean() ? Blocks.OAK_LEAVES : Blocks.AZALEA_LEAVES;
			if (!air(x, g, z)) return;
			set(x, g, z, leaves(b));
			if (this.random.nextBoolean() && air(x + 1, g, z)) set(x + 1, g, z, leaves(b));
			if (this.random.nextBoolean()) set(x, g + 1, z, leaves(b));
		}

		/** Grass, ferns and flowers scattered on free grass. */
		void plants(int count, int x1, int z1, int x2, int z2, double flowerChance) {
			for (int i = 0; i < count; i++) {
				int x = x1 + this.random.nextInt(Math.max(1, x2 - x1 + 1)), z = z1 + this.random.nextInt(Math.max(1, z2 - z1 + 1));
				if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) continue;
				int g = ground(x, z);
				if (!get(x, g - 1, z).is(Blocks.GRASS_BLOCK) || !air(x, g, z)) continue;
				double r = this.random.nextDouble();
				if (r < flowerChance) {
					set(x, g, z, flower());
				} else if (r < flowerChance + 0.08) {
					tallPlant(x, g, z, this.random.nextBoolean() ? Blocks.TALL_GRASS : Blocks.LARGE_FERN);
				} else if (r < flowerChance + 0.12) {
					tallPlant(x, g, z, new Block[] {Blocks.ROSE_BUSH, Blocks.LILAC, Blocks.PEONY}[this.random.nextInt(3)]);
				} else {
					set(x, g, z, this.random.nextInt(4) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS);
				}
			}
		}

		/** A flower bed: mixed flowers inside a low hedge. */
		void flowerBed(int x1, int z1, int x2, int z2) {
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++) {
					int g = ground(x, z);
					boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
					if (edge) {
						set(x, g, z, leaves(Blocks.AZALEA_LEAVES));
					} else {
						if (this.random.nextInt(4) == 0) tallPlant(x, g, z, new Block[] {Blocks.ROSE_BUSH, Blocks.LILAC, Blocks.PEONY}[this.random.nextInt(3)]);
						else set(x, g, z, flower());
					}
				}
		}

		void lampPost(int x, int z, Block fence) {
			int g = ground(x, z);
			if (!air(x, g, z)) return;
			set(x, g, z, Blocks.COBBLESTONE_WALL);
			set(x, g + 1, z, fence);
			set(x, g + 2, z, fence);
			set(x, g + 3, z, Blocks.LANTERN);
		}

		/** Fence along the ground between two points (straight lines). */
		void fenceLine(int x1, int z1, int x2, int z2, Block fence) {
			int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
			for (int i = 0; i <= steps; i++) {
				int x = x1 + Integer.signum(x2 - x1) * Math.min(i, Math.abs(x2 - x1));
				int z = z1 + Integer.signum(z2 - z1) * Math.min(i, Math.abs(z2 - z1));
				int g = ground(x, z);
				set(x, g, z, fence);
				set(x, g + 1, z, s(Blocks.AIR));
			}
		}

		void scarecrow(int x, int z) {
			int g = ground(x, z);
			set(x, g, z, Blocks.OAK_FENCE);
			set(x, g + 1, z, Blocks.HAY_BLOCK);
			set(x - 1, g + 1, z, Blocks.OAK_FENCE);
			set(x + 1, g + 1, z, Blocks.OAK_FENCE);
			set(x, g + 2, z, s(Blocks.CARVED_PUMPKIN).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
		}

		void boulder(int x, int z, int r) {
			int g = ground(x, z) - 1;
			for (int ox = -r; ox <= r; ox++)
				for (int oy = -1; oy <= r; oy++)
					for (int oz = -r; oz <= r; oz++) {
						if (ox * ox + oy * oy * 1.6 + oz * oz > r * r + 0.3) continue;
						int rr = this.random.nextInt(10);
						set(x + ox, g + oy, z + oz, s(rr < 4 ? Blocks.STONE : rr < 6 ? Blocks.ANDESITE : rr < 8 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE));
					}
			if (air(x, g + r + 1, z)) set(x, g + r + 1, z, Blocks.MOSS_CARPET);
		}

		void fallenLog(int x, int z, int len, Direction.Axis axis) {
			for (int i = 0; i < len; i++) {
				int lx = axis == Direction.Axis.X ? x + i : x, lz = axis == Direction.Axis.Z ? z + i : z;
				int g = ground(lx, lz);
				if (!air(lx, g, lz) && !get(lx, g, lz).canBeReplaced()) continue;
				set(lx, g, lz, log(Blocks.OAK_LOG, axis));
				if (this.random.nextInt(3) == 0) set(lx, g + 1, lz, this.random.nextBoolean() ? Blocks.MOSS_CARPET : Blocks.BROWN_MUSHROOM);
			}
		}

		void haystack(int x, int z) {
			int g = ground(x, z);
			set(x, g, z, Blocks.HAY_BLOCK);
			set(x + 1, g, z, Blocks.HAY_BLOCK);
			set(x, g, z + 1, Blocks.HAY_BLOCK);
			set(x, g + 1, z, Blocks.HAY_BLOCK);
		}

		void well(int cx, int cz) {
			int g = ground(cx, cz);
			for (int ox = -1; ox <= 2; ox++)
				for (int oz = -1; oz <= 2; oz++) {
					boolean edge = ox == -1 || ox == 2 || oz == -1 || oz == 2;
					set(cx + ox, g - 1, cz + oz, edge ? brickMix() : s(Blocks.WATER));
					set(cx + ox, g - 2, cz + oz, brickMix());
					if (edge) set(cx + ox, g, cz + oz, s(Blocks.STONE_BRICK_WALL));
				}
			for (int[] c : new int[][] {{-1, -1}, {2, -1}, {-1, 2}, {2, 2}}) {
				set(cx + c[0], g + 1, cz + c[1], Blocks.SPRUCE_FENCE);
				set(cx + c[0], g + 2, cz + c[1], Blocks.SPRUCE_FENCE);
			}
			fill(cx - 1, g + 3, cz - 1, cx + 2, g + 3, cz + 2, slab(Blocks.SPRUCE_SLAB, false));
			set(cx, g + 2, cz, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
		}

		// ------------------------------------------------------------ houses

		/**
		 * A cottage: stone base, log frame, plank walls, pane windows with flower boxes,
		 * a gable roof made of stairs with an overhang, a porch roof over the door and a chimney with smoke.
		 * The house covers x1..x2 by z1..z2, floor at height lvl, door on the given side.
		 */
		void house(int x1, int z1, int x2, int z2, int lvl, Palette p, Direction doorSide, boolean chimney) {
			int wallTop = lvl + 3;
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++) {
					boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
					int ground = this.h[Mth.clamp(x, 0, SIZE - 1)][Mth.clamp(z, 0, SIZE - 1)];
					for (int dy = lvl - 1; dy >= Math.min(lvl - 1, ground) - 1; dy--) set(x, dy, z, edge ? stoneMix() : s(p.planks()));
					for (int dy = lvl; dy <= wallTop + 8; dy++) set(x, dy, z, s(Blocks.AIR));
				}
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++) {
					boolean edgeX = x == x1 || x == x2, edgeZ = z == z1 || z == z2;
					if (!edgeX && !edgeZ) continue;
					boolean corner = edgeX && edgeZ;
					for (int dy = lvl; dy <= wallTop; dy++) {
						BlockState b;
						if (corner) b = s(p.log());
						else if (dy == lvl) b = stoneMix();
						else if (dy == wallTop) b = log(p.strippedLog(), edgeZ ? Direction.Axis.X : Direction.Axis.Z);
						else b = s(p.planks());
						set(x, dy, z, b);
					}
				}
			int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
			int dx = switch (doorSide) { case WEST -> x1; case EAST -> x2; default -> mx; };
			int dz = switch (doorSide) { case NORTH -> z1; case SOUTH -> z2; default -> mz; };
			for (int x = x1 + 2; x <= x2 - 2; x += 3) {
				if (!(doorSide == Direction.NORTH && Math.abs(x - dx) < 2)) window(x, lvl + 1, z1, Direction.NORTH, p);
				if (!(doorSide == Direction.SOUTH && Math.abs(x - dx) < 2)) window(x, lvl + 1, z2, Direction.SOUTH, p);
			}
			for (int z = z1 + 2; z <= z2 - 2; z += 3) {
				if (!(doorSide == Direction.WEST && Math.abs(z - dz) < 2)) window(x1, lvl + 1, z, Direction.WEST, p);
				if (!(doorSide == Direction.EAST && Math.abs(z - dz) < 2)) window(x2, lvl + 1, z, Direction.EAST, p);
			}
			// door with a little porch roof and a step
			BlockState door = s(p.door()).setValue(BlockStateProperties.HORIZONTAL_FACING, doorSide);
			set(dx, lvl, dz, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
			set(dx, lvl + 1, dz, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
			int ox = doorSide.getStepX(), oz = doorSide.getStepZ();
			Direction side = doorSide.getClockWise();
			set(dx + ox, lvl + 2, dz + oz, slab(p.slab(), true));
			set(dx + ox + side.getStepX(), lvl + 2, dz + oz + side.getStepZ(), stairs(p.stairs(), side.getOpposite(), true));
			set(dx + ox - side.getStepX(), lvl + 2, dz + oz - side.getStepZ(), stairs(p.stairs(), side, true));
			set(dx + ox, lvl, dz + oz, s(Blocks.AIR));
			set(dx + ox, lvl - 1, dz + oz, s(Blocks.COBBLESTONE));
			set(dx + ox + side.getStepX() * 2, lvl, dz + oz + side.getStepZ() * 2, Blocks.LANTERN);
			boolean alongX = (x2 - x1) >= (z2 - z1);
			roof(x1, z1, x2, z2, wallTop + 1, p, alongX);
			// inside: things to hide behind
			set(x1 + 1, lvl, z1 + 1, Blocks.CRAFTING_TABLE);
			set(x2 - 1, lvl, z1 + 1, Blocks.BARREL);
			set(x2 - 1, lvl, z2 - 1, Blocks.BOOKSHELF);
			set(x1 + 1, lvl, z2 - 1, Blocks.CHEST);
			set(mx, wallTop, mz, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
			if (chimney) {
				int cx = alongX ? x2 - 2 : mx + 1, cz = alongX ? mz + 1 : z2 - 2;
				int top = wallTop + 2 + (alongX ? (z2 - z1) / 2 : (x2 - x1) / 2) + 1;
				for (int dy = lvl; dy <= top; dy++) set(cx, dy, cz, brickMix());
				set(cx, top + 1, cz, Blocks.CAMPFIRE);
			}
		}

		void window(int x, int dy, int z, Direction out, Palette p) {
			set(x, dy, z, Blocks.GLASS_PANE);
			set(x, dy + 1, z, Blocks.GLASS_PANE);
			int ox = out.getStepX(), oz = out.getStepZ();
			// flower box under the window: a flowering leaf block with a trapdoor in front
			if (air(x + ox, dy - 1, z + oz)) set(x + ox, dy - 1, z + oz, leaves(p.leaves()));
			if (air(x + ox * 2, dy - 1, z + oz * 2)) set(x + ox * 2, dy - 1, z + oz * 2, shutter(p.trapdoor(), out));
		}

		/** Gable roof made of stairs, one block overhang all around. */
		void roof(int x1, int z1, int x2, int z2, int base, Palette p, boolean alongX) {
			int a1 = alongX ? z1 - 1 : x1 - 1, a2 = alongX ? z2 + 1 : x2 + 1;
			int b1 = alongX ? x1 - 1 : z1 - 1, b2 = alongX ? x2 + 1 : z2 + 1;
			Direction up1 = alongX ? Direction.SOUTH : Direction.EAST;
			for (int i = 0; ; i++) {
				int lo = a1 + i, hi = a2 - i, dy = base + i - 1;
				if (lo > hi) break;
				for (int b = b1; b <= b2; b++) {
					if (lo == hi) {
						if (alongX) set(b, dy, lo, slab(p.roofSlab(), false));
						else set(lo, dy, b, slab(p.roofSlab(), false));
						continue;
					}
					if (alongX) {
						set(b, dy, lo, stairs(p.roofStairs(), up1, false));
						set(b, dy, hi, stairs(p.roofStairs(), up1.getOpposite(), false));
					} else {
						set(lo, dy, b, stairs(p.roofStairs(), up1, false));
						set(hi, dy, b, stairs(p.roofStairs(), up1.getOpposite(), false));
					}
				}
				for (int a = lo + 1; a <= hi - 1; a++) {
					if (alongX) {
						set(x1, dy, a, s(p.planks()));
						set(x2, dy, a, s(p.planks()));
					} else {
						set(a, dy, z1, s(p.planks()));
						set(a, dy, z2, s(p.planks()));
					}
				}
			}
		}

		// ------------------------------------------------------------ animals

		void spawn(EntityType<?> type, int count, int x1, int z1, int x2, int z2) {
			for (int i = 0; i < count; i++) {
				for (int tries = 0; tries < 10; tries++) {
					int x = x1 + this.random.nextInt(Math.max(1, x2 - x1 + 1));
					int z = z1 + this.random.nextInt(Math.max(1, z2 - z1 + 1));
					int g = ground(x, z);
					if (!air(x, g, z) && !get(x, g, z).canBeReplaced()) continue;
					if (!air(x, g + 1, z)) continue;
					spawnAt(type, x, g, z);
					break;
				}
			}
		}

		/** Spawn swimmers somewhere in the water (above the ground, below the surface). */
		void spawnFish(EntityType<?> type, int count, int x1, int z1, int x2, int z2, java.util.function.BiPredicate<Integer, Integer> skip) {
			for (int i = 0; i < count; i++) {
				for (int tries = 0; tries < 20; tries++) {
					int x = x1 + this.random.nextInt(Math.max(1, x2 - x1 + 1));
					int z = z1 + this.random.nextInt(Math.max(1, z2 - z1 + 1));
					if (skip.test(x, z)) continue;
					int dy = this.h[x][z] + 2 + this.random.nextInt(6);
					if (!get(x, dy, z).is(Blocks.WATER)) continue;
					spawnAt(type, x, dy, z);
					break;
				}
			}
		}

		void spawnAt(EntityType<?> type, int x, int dy, int z) {
			Entity e = type.spawn(this.level, new BlockPos(this.x0 + x, this.y + dy, this.z0 + z), EntitySpawnReason.COMMAND);
			if (e instanceof Mob mob) mob.setPersistenceRequired();
		}

		BlockPos at(int x, int z) {
			return new BlockPos(this.x0 + x, this.y + ground(x, z), this.z0 + z);
		}

		BlockPos at(int x, int dy, int z) {
			return new BlockPos(this.x0 + x, this.y + dy, this.z0 + z);
		}
	}
}

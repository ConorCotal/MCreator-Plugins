package ${package}.util;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class AnimatedBlockRaycastGeometry {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final Set<String> ENABLED_BLOCK_IDS = loadEnabledBlockIds();
	private static final ConcurrentHashMap<String, Map<Integer, List<double[]>>> BOXES_BY_BLOCK = new ConcurrentHashMap<>();
	private static final ConcurrentHashMap<String, List<double[]>> ROTATED_BOXES = new ConcurrentHashMap<>();
	private static final double EPSILON = 1.0E-8D;

	private AnimatedBlockRaycastGeometry() {
	}

	public static boolean isEnabled(ResourceLocation blockId) {
		return ENABLED_BLOCK_IDS.contains(blockId.toString());
	}

	public static List<double[]> getBoxes(ResourceLocation blockId, BlockState state) {
		if (!isEnabled(blockId))
			return List.of();
		int stateIndex = getStateIndex(state);
		Map<Integer, List<double[]>> boxesByState = BOXES_BY_BLOCK.computeIfAbsent(blockId.toString(),
				AnimatedBlockRaycastGeometry::loadBoxes);
		List<double[]> boxes = boxesByState.getOrDefault(stateIndex, boxesByState.getOrDefault(0, List.of()));
		Direction facing = getHorizontalFacing(state);
		if (facing == Direction.NORTH || boxes.isEmpty())
			return boxes;
		String cacheKey = blockId + "#" + stateIndex + "#" + facing.getName();
		return ROTATED_BOXES.computeIfAbsent(cacheKey, ignored -> rotateBoxes(boxes, facing));
	}

	private static Direction getHorizontalFacing(BlockState state) {
		for (Map.Entry<net.minecraft.world.level.block.state.properties.Property<?>, Comparable<?>> entry
				: state.getValues().entrySet()) {
			if (entry.getKey().getName().equals("facing") && entry.getValue() instanceof Direction facing
					&& facing.getAxis().isHorizontal())
				return facing;
		}
		return Direction.NORTH;
	}

	private static List<double[]> rotateBoxes(List<double[]> boxes, Direction facing) {
		List<double[]> rotatedBoxes = new ArrayList<>(boxes.size());
		for (double[] box : boxes) {
			double[] rotated = box.clone();
			switch (facing) {
				case EAST -> {
					rotated[0] = 1.0D - box[2];
					rotated[2] = box[0];
					rotateAxes(box, rotated, -1.0D, 1.0D, facing);
				}
				case SOUTH -> {
					rotated[0] = 1.0D - box[0];
					rotated[2] = 1.0D - box[2];
					rotateAxes(box, rotated, -1.0D, -1.0D, facing);
				}
				case WEST -> {
					rotated[0] = box[2];
					rotated[2] = 1.0D - box[0];
					rotateAxes(box, rotated, 1.0D, -1.0D, facing);
				}
				default -> {
				}
			}
			rotatedBoxes.add(rotated);
		}
		return List.copyOf(rotatedBoxes);
	}

	private static void rotateAxes(double[] original, double[] rotated, double xSign, double zSign, Direction facing) {
		for (int axis = 0; axis < 3; axis++) {
			int xIndex = 3 + axis * 3;
			int zIndex = xIndex + 2;
			double x = original[xIndex];
			double z = original[zIndex];
			switch (facing) {
				case EAST -> {
					rotated[xIndex] = -z;
					rotated[zIndex] = x;
				}
				case SOUTH -> {
					rotated[xIndex] = xSign * x;
					rotated[zIndex] = zSign * z;
				}
				case WEST -> {
					rotated[xIndex] = z;
					rotated[zIndex] = -x;
				}
				default -> {
				}
			}
		}
	}

	public static BlockHitResult clip(ResourceLocation blockId, BlockState state, Vec3 from, Vec3 to, BlockPos pos) {
		Vec3 delta = to.subtract(from);
		double closestT = Double.POSITIVE_INFINITY;
		Direction closestFace = null;
		for (double[] box : getBoxes(blockId, state)) {
			Vec3 center = new Vec3(box[0], box[1], box[2]);
			Vec3[] axes = {
					new Vec3(box[3], box[4], box[5]),
					new Vec3(box[6], box[7], box[8]),
					new Vec3(box[9], box[10], box[11])
			};
			double[] halfSizes = { box[12], box[13], box[14] };
			Vec3 localFrom = from.subtract(pos.getX(), pos.getY(), pos.getZ()).subtract(center);
			double entry = 0.0D;
			double exit = 1.0D;
			Vec3 entryNormal = null;
			Vec3 exitNormal = null;
			boolean intersects = true;

			for (int axis = 0; axis < 3; axis++) {
				double start = localFrom.dot(axes[axis]);
				double direction = delta.dot(axes[axis]);
				if (Math.abs(direction) < EPSILON) {
					if (start < -halfSizes[axis] - EPSILON || start > halfSizes[axis] + EPSILON)
						intersects = false;
					if (!intersects)
						break;
					continue;
				}

				double near = (-halfSizes[axis] - start) / direction;
				double far = (halfSizes[axis] - start) / direction;
				Vec3 nearNormal = direction > 0.0D ? axes[axis].scale(-1.0D) : axes[axis];
				Vec3 farNormal = direction > 0.0D ? axes[axis] : axes[axis].scale(-1.0D);
				if (near > far) {
					double swap = near;
					near = far;
					far = swap;
					Vec3 normalSwap = nearNormal;
					nearNormal = farNormal;
					farNormal = normalSwap;
				}
				if (near > entry) {
					entry = near;
					entryNormal = nearNormal;
				}
				if (far < exit) {
					exit = far;
					exitNormal = farNormal;
				}
				if (entry > exit) {
					intersects = false;
					break;
				}
			}

			if (!intersects || exit < 0.0D || entry > 1.0D)
				continue;
			double hitT = entryNormal != null ? entry : exit;
			Vec3 hitNormal = entryNormal != null ? entryNormal : exitNormal;
			if (hitNormal == null || hitT < 0.0D || hitT > 1.0D || hitT >= closestT)
				continue;
			closestT = hitT;
			closestFace = Direction.getNearest((float) hitNormal.x, (float) hitNormal.y, (float) hitNormal.z);
		}

		if (closestFace == null)
			return null;
		return new BlockHitResult(from.add(delta.scale(closestT)), closestFace, pos, false);
	}

	private static int getStateIndex(BlockState state) {
		for (Map.Entry<net.minecraft.world.level.block.state.properties.Property<?>, Comparable<?>> entry
				: state.getValues().entrySet()) {
			if (entry.getKey().getName().equals("blockstate") && entry.getValue() instanceof Integer index)
				return index;
		}
		return 0;
	}

	private static Map<Integer, List<double[]>> loadBoxes(String blockId) {
		int separator = blockId.indexOf(':');
		if (separator < 0)
			return Map.of();
		String resource = "assets/${modid}/geckolibbbox/shapes/" + blockId.substring(separator + 1) + ".txt";
		try (InputStream input = AnimatedBlockRaycastGeometry.class.getClassLoader().getResourceAsStream(resource)) {
			if (input == null) {
				LOGGER.error("No exact raycast geometry resource was found for {}", blockId);
				return Map.of();
			}
			Map<Integer, List<double[]>> boxesByState = new HashMap<>();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					if (line.isBlank())
						continue;
					String[] values = line.trim().split("\\s+");
					boolean containsStateIndex = values.length == 16;
					if (!containsStateIndex && values.length != 15)
						throw new IOException("Expected 15 cube values, optionally preceded by a blockstate index");
					int stateIndex = containsStateIndex ? Integer.parseInt(values[0]) : 0;
					if (stateIndex < 0)
						throw new IOException("Raycast geometry contains a negative blockstate index");
					double[] box = new double[15];
					int valueOffset = containsStateIndex ? 1 : 0;
					for (int index = 0; index < box.length; index++) {
						box[index] = Double.parseDouble(values[index + valueOffset]);
						if (!Double.isFinite(box[index]))
							throw new IOException("Raycast geometry contains a non-finite value");
					}
					if (box[12] < 0.0D || box[13] < 0.0D || box[14] < 0.0D)
						throw new IOException("Raycast geometry contains a negative half-size");
					boxesByState.computeIfAbsent(stateIndex, ignored -> new ArrayList<>()).add(box);
				}
			}
			if (boxesByState.isEmpty())
				throw new IOException("Raycast geometry contains no oriented cubes");
			Map<Integer, List<double[]>> immutableBoxes = new HashMap<>();
			boxesByState.forEach((stateIndex, boxes) -> immutableBoxes.put(stateIndex, List.copyOf(boxes)));
			return Map.copyOf(immutableBoxes);
		} catch (IOException | NumberFormatException e) {
			LOGGER.error("Could not load exact raycast geometry for {}", blockId, e);
			return Map.of();
		}
	}

	private static Set<String> loadEnabledBlockIds() {
		try (InputStream input = AnimatedBlockRaycastGeometry.class.getClassLoader()
				.getResourceAsStream("assets/${modid}/geckolibbbox/raycast-enabled.txt")) {
			if (input == null)
				return Set.of();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
				return reader.lines().map(String::trim).filter(line -> !line.isEmpty()).collect(Collectors.toUnmodifiableSet());
			}
		} catch (IOException e) {
			throw new ExceptionInInitializerError(e);
		}
	}
}

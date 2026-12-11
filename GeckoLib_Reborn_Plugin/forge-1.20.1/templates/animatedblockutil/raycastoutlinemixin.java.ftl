package ${package}.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import ${package}.util.AnimatedBlockRaycastGeometry;

@Mixin(LevelRenderer.class)
public abstract class AnimatedBlockRaycastOutlineMixin {
	@Inject(method = "renderHitOutline", at = @At("HEAD"), cancellable = true)
	private void geckolibbbox$renderExactCubeOutline(PoseStack poseStack, VertexConsumer consumer, Entity entity,
			double cameraX, double cameraY, double cameraZ, BlockPos pos, BlockState state, CallbackInfo callback) {
		ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
		if (blockId == null || !AnimatedBlockRaycastGeometry.isEnabled(blockId))
			return;
		List<double[]> boxes = AnimatedBlockRaycastGeometry.getBoxes(blockId, state);
		if (boxes.isEmpty())
			return;

		callback.cancel();
		poseStack.pushPose();
		poseStack.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
		PoseStack.Pose pose = poseStack.last();
		for (double[] box : boxes) {
			for (int corner = 0; corner < 8; corner++) {
				double[] start = geckolibbbox$corner(box, corner);
				for (int axis = 0; axis < 3; axis++) {
					int bit = 1 << axis;
					if ((corner & bit) != 0)
						continue;
					double[] end = geckolibbbox$corner(box, corner | bit);
					geckolibbbox$vertex(consumer, pose, start);
					geckolibbbox$vertex(consumer, pose, end);
				}
			}
		}
		poseStack.popPose();
	}

	@Unique
	private static double[] geckolibbbox$corner(double[] box, int corner) {
		double xSign = (corner & 1) == 0 ? -1.0D : 1.0D;
		double ySign = (corner & 2) == 0 ? -1.0D : 1.0D;
		double zSign = (corner & 4) == 0 ? -1.0D : 1.0D;
		return new double[] {
				box[0] + box[3] * xSign * box[12] + box[6] * ySign * box[13] + box[9] * zSign * box[14],
				box[1] + box[4] * xSign * box[12] + box[7] * ySign * box[13] + box[10] * zSign * box[14],
				box[2] + box[5] * xSign * box[12] + box[8] * ySign * box[13] + box[11] * zSign * box[14]
		};
	}

	@Unique
	private static void geckolibbbox$vertex(VertexConsumer consumer, PoseStack.Pose pose, double[] point) {
		consumer.vertex(pose.pose(), (float) point[0], (float) point[1], (float) point[2])
				.color(0.0F, 0.0F, 0.0F, 0.4F)
				.normal(pose.normal(), 0.0F, 1.0F, 0.0F)
				.endVertex();
	}
}

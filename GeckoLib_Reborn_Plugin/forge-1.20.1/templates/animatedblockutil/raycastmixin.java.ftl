package ${package}.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.ForgeRegistries;
import ${package}.util.AnimatedBlockRaycastGeometry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class AnimatedBlockRaycastMixin {
	@Inject(method = "pick", at = @At("HEAD"), cancellable = true)
	private void geckolibbbox$pickRotatedCubes(double distance, float partialTick, boolean hitFluids,
			CallbackInfoReturnable<HitResult> callback) {
		Entity entity = (Entity) (Object) this;
		Level level = entity.level();
		Vec3 from = entity.getEyePosition(partialTick);
		Vec3 view = entity.getViewVector(partialTick);
		Vec3 to = from.add(view.x * distance, view.y * distance, view.z * distance);
		ClipContext context = new ClipContext(from, to, ClipContext.Block.OUTLINE,
				hitFluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, entity);

		BlockHitResult hit = BlockGetter.traverseBlocks(from, to, context, (clipContext, pos) -> {
			BlockState state = level.getBlockState(pos);
			ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
			if (blockId != null && AnimatedBlockRaycastGeometry.isEnabled(blockId)) {
				BlockHitResult exactHit = AnimatedBlockRaycastGeometry.clip(blockId, state, from, to, pos);
				if (exactHit != null)
					return exactHit;
				VoxelShape fluidShape = clipContext.getFluidShape(level.getFluidState(pos), level, pos);
				return fluidShape.clip(from, to, pos);
			}

			VoxelShape blockShape = clipContext.getBlockShape(state, level, pos);
			BlockHitResult blockHit = level.clipWithInteractionOverride(from, to, pos, blockShape, state);
			VoxelShape fluidShape = clipContext.getFluidShape(level.getFluidState(pos), level, pos);
			BlockHitResult fluidHit = fluidShape.clip(from, to, pos);
			double blockDistance = blockHit == null ? Double.MAX_VALUE : from.distanceToSqr(blockHit.getLocation());
			double fluidDistance = fluidHit == null ? Double.MAX_VALUE : from.distanceToSqr(fluidHit.getLocation());
			return blockDistance <= fluidDistance ? blockHit : fluidHit;
		}, missContext -> {
			Vec3 direction = missContext.getFrom().subtract(missContext.getTo());
			return BlockHitResult.miss(missContext.getTo(),
					Direction.getNearest(direction.x, direction.y, direction.z),
					BlockPos.containing(missContext.getTo()));
		});
		callback.setReturnValue(hit);
	}
}

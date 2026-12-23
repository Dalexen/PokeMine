package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.compat.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A spot on a block that the player can see and reach.
 *
 * @param point where to look
 * @param face the side of the block that is hit
 */
public record Aim(Vec3 point, Direction face) {
	/** The best spot on a block to hit from where the player stands, or null when it is hidden or too far away. */
	public static Aim at(LocalPlayer player, BlockPos pos) {
		Vec3 eye = player.getEyePosition();
		VoxelShape shape = player.level().getBlockState(pos).getShape(player.level(), pos);
		if (shape.isEmpty()) return null;
		AABB box = shape.bounds().move(pos);
		Vec3 center = box.getCenter();
		Aim best = test(player, eye, center, pos);
		if (best != null) return best;
		for (Direction d : Direction.values()) {
			Vec3 normal = normal(d);
			Vec3 face = new Vec3(
				center.x + normal.x * (box.getXsize() / 2 - 0.01),
				center.y + normal.y * (box.getYsize() / 2 - 0.01),
				center.z + normal.z * (box.getZsize() / 2 - 0.01));
			if (eye.subtract(face).dot(normal) <= 0) continue;
			best = test(player, eye, face, pos);
			if (best != null) return best;
			// Near the edges of the face, in case the middle is covered.
			for (int i = 0; i < 4; i++) {
				double a = (i & 1) == 0 ? 0.35 : -0.35, b = (i & 2) == 0 ? 0.35 : -0.35;
				Vec3 corner = switch (d.getAxis()) {
					case X -> face.add(0, a * box.getYsize(), b * box.getZsize());
					case Y -> face.add(a * box.getXsize(), 0, b * box.getZsize());
					case Z -> face.add(a * box.getXsize(), b * box.getYsize(), 0);
				};
				best = test(player, eye, corner, pos);
				if (best != null) return best;
			}
		}
		return null;
	}

	private static Aim test(LocalPlayer player, Vec3 eye, Vec3 target, BlockPos pos) {
		BlockHitResult hit = clip(player, eye, target);
		if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) return null;
		double reach = Compat.reach(player) - 0.05;
		if (hit.getLocation().distanceToSqr(eye) > reach * reach) return null;
		return new Aim(hit.getLocation(), hit.getDirection());
	}

	private static Vec3 normal(Direction d) {
		return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
	}

	private static BlockHitResult clip(LocalPlayer player, Vec3 eye, Vec3 target) {
		// A little past the target, so that a point on the surface counts as hit.
		Vec3 end = target.add(target.subtract(eye).normalize().scale(0.02));
		return player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
	}

	/** The block that hides another one, or null when it is just too far away. */
	public static BlockPos obstacle(LocalPlayer player, BlockPos pos) {
		BlockHitResult hit = clip(player, player.getEyePosition(), Vec3.atCenterOf(pos));
		if (hit.getType() != HitResult.Type.BLOCK || hit.getBlockPos().equals(pos)) return null;
		return hit.getBlockPos();
	}

	/** Whether a point on the side of a block can be clicked from where the player stands. */
	public static boolean clickable(LocalPlayer player, BlockPos block, Direction face, Vec3 point) {
		Vec3 eye = player.getEyePosition();
		double reach = Compat.reach(player) - 0.1;
		if (eye.distanceToSqr(point) > reach * reach) return false;
		if (eye.subtract(point).dot(normal(face)) <= 0.01) return false;
		BlockHitResult hit = clip(player, eye, point);
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(block) && hit.getDirection() == face
			|| Minecraft.getInstance().level.getBlockState(hit.getBlockPos()).canBeReplaced();
	}
}

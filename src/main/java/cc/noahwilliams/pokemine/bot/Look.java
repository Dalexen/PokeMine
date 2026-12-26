package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.compat.Compat;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Turns the player's head smoothly. */
public final class Look {
	private static final float MAX_STEP = 38;

	/** Turns toward a point. Returns whether the player is looking at it, give or take a few degrees. */
	public boolean at(LocalPlayer player, Vec3 point) {
		Vec3 eye = player.getEyePosition();
		double dx = point.x - eye.x, dy = point.y - eye.y, dz = point.z - eye.z;
		double flat = Math.sqrt(dx * dx + dz * dz);
		// Straight up or down, the direction does not matter: keep it.
		float yaw = flat < 0.05 ? player.getYRot() : (float) Math.toDegrees(Math.atan2(-dx, dz));
		return to(player, yaw, (float) -Math.toDegrees(Math.atan2(dy, flat)));
	}

	/** Like {@link #at}, for when the height does not matter much: looks lower rather than into the eyes of a calm enderman. */
	public boolean politely(LocalPlayer player, Vec3 point) {
		Vec3 eye = player.getEyePosition();
		double dx = point.x - eye.x, dy = point.y - eye.y, dz = point.z - eye.z;
		return politely(player, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
	}

	private boolean politely(LocalPlayer player, float yaw, float pitch) {
		List<LivingEntity> calm = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(48, 24, 48),
			e -> e.isAlive() && Compat.id(e).equals("enderman") && !(e instanceof Mob mob && mob.isAggressive()));
		while (pitch < 60 && stares(player, calm, yaw, pitch)) pitch += 3;
		return to(player, yaw, pitch);
	}

	/** Whether one of these endermen would feel stared at. The margin is for the game, which rounds and lags behind. */
	private static boolean stares(LocalPlayer player, List<LivingEntity> endermen, float yaw, float pitch) {
		Vec3 view = Vec3.directionFromRotation(pitch, yaw);
		for (LivingEntity enderman : endermen) {
			Vec3 way = enderman.getEyePosition().subtract(player.getEyePosition());
			double distance = way.length();
			double angle = Math.acos(Math.max(-1, Math.min(1, view.dot(way.normalize())))), limit = Math.acos(1 - 0.025 / Math.max(distance, 0.5));
			if (angle < limit + 0.05 && player.hasLineOfSight(enderman)) return true;
		}
		return false;
	}

	/** Turns toward a point on the same level, looking slightly down as when walking. */
	public boolean along(LocalPlayer player, double x, double z) {
		double dx = x - player.getX(), dz = z - player.getZ();
		if (dx * dx + dz * dz < 0.04) return true;
		return politely(player, (float) Math.toDegrees(Math.atan2(-dx, dz)), 12);
	}

	private boolean to(LocalPlayer player, float yaw, float pitch) {
		float yawLeft = Mth.wrapDegrees(yaw - player.getYRot());
		float pitchLeft = clamp(pitch, 90) - player.getXRot();
		player.setYRot(player.getYRot() + step(yawLeft));
		player.setXRot(clamp(player.getXRot() + step(pitchLeft), 90));
		return Math.abs(yawLeft) <= MAX_STEP + 4 && Math.abs(pitchLeft) <= MAX_STEP + 4;
	}

	/** Fast for a big turn, gentle for the last few degrees. */
	private static float step(float left) {
		return clamp(Math.abs(left) < 3 ? left : left * 0.65f, MAX_STEP);
	}

	private static float clamp(float value, float limit) {
		return Math.max(-limit, Math.min(limit, value));
	}
}

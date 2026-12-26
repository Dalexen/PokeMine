package cc.noahwilliams.pokemine.bot;

import cc.noahwilliams.pokemine.compat.Compat;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Defends the player against hostile mobs that come close, and keeps away from creepers that are about to explode. */
public final class Combat {
	/** Left alone unless they are already angry. */
	private static final Set<String> NEUTRAL = Set.of("enderman", "zombified_piglin", "piglin", "spider", "cave_spider");
	private static final Set<String> SHOOTERS = Set.of("skeleton", "stray", "bogged", "parched", "witch", "blaze", "pillager");
	/** Too strong to fight. PokeMine leaves instead. */
	private static final Set<String> RUN_FROM = Set.of("warden", "wither", "ender_dragon", "elder_guardian");
	private static final double REACH = 2.9;
	/** A creeper that has started to hiss only stops when the player is more than seven blocks away. */
	private static final double FUSE_RANGE = 7.6;

	/** Ticks without a hit before it stops trying. Each tick of just standing there counts three times. */
	private static final int PATIENCE = 120;
	/** After giving up on something it leaves everything alone for a while that it cannot walk to, because turning to each new mob would keep it from getting away. */
	private static final int FLIGHT = 200;
	/** For as long again it gives up sooner on those. */
	private static final int WARY_PATIENCE = 15;

	private final Bot bot;
	private final Map<Integer, Integer> ignoredUntil = new HashMap<>();
	/** Mobs that are out of reach, for example at the bottom of a cave. They only matter again when they come close. */
	private final Map<Integer, Integer> avoidedUntil = new HashMap<>();
	/** Where those are, and until when to keep away from there. */
	private final Map<BlockPos, Integer> lairs = new HashMap<>();
	private LivingEntity target;
	private int engaged, stalled, alarms, clock;
	private int fleeUntil = -FLIGHT;

	Combat(Bot bot) {
		this.bot = bot;
	}

	void reset() {
		target = null;
		stalled = 0;
		fleeUntil = -FLIGHT;
		ignoredUntil.clear();
		avoidedUntil.clear();
		lairs.clear();
	}

	/** Places to stay away from. */
	public Set<BlockPos> lairs() {
		lairs.values().removeIf(until -> until < clock);
		return Set.copyOf(lairs.keySet());
	}

	/** Goes up whenever there is a new place to stay away from. */
	public int alarms() {
		return alarms;
	}

	/** Looks for a mob that is too dangerous to stay near. */
	LivingEntity nightmare(LocalPlayer player) {
		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24))) {
			if (entity.isAlive() && RUN_FROM.contains(Compat.id(entity))) return entity;
		}
		return null;
	}

	private boolean isThreat(LocalPlayer player, LivingEntity entity) {
		if (!(entity instanceof Enemy) || !entity.isAlive() || ignoredUntil.getOrDefault(entity.getId(), 0) > clock) return false;
		String id = Compat.id(entity);
		boolean angry = entity instanceof Mob mob && mob.isAggressive();
		double distance = Math.sqrt(entity.distanceToSqr(player));
		if (NEUTRAL.contains(id) && !angry && !(id.contains("spider") && distance < 4)) return false;
		boolean lit = entity instanceof Creeper creeper && creeper.getSwellDir() > 0;
		if (!lit && gap(player, entity) > REACH && (avoidedUntil.getOrDefault(entity.getId(), 0) > clock || clock < fleeUntil && !walkable(player, entity))) return false;
		if (distance > (SHOOTERS.contains(id) ? 12 : lit ? FUSE_RANGE : 6)) return false;
		return player.hasLineOfSight(entity);
	}

	/** Does one tick of fighting. Returns whether there was something to fight, so mining has to wait. */
	boolean tick(LocalPlayer player) {
		clock++;
		if (target != null && !target.isAlive()) {
			if (target.getHealth() <= 0) bot.session().mobsFought++;
			target = null;
		}
		if (target != null && !isThreat(player, target)) target = null;
		if (target == null || clock % 10 == 0) {
			LivingEntity nearest = null;
			AABB area = player.getBoundingBox().inflate(12, 5, 12);
			for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, area, e -> isThreat(player, e))) {
				if (nearest == null || entity.distanceToSqr(player) < nearest.distanceToSqr(player)) nearest = entity;
			}
			if (nearest != target) engaged = 0;
			if (nearest != null && nearest != target) bot.debug("{} Fighting {} at {}, {} away", bot.ticks(), Compat.id(nearest), nearest.position(), gap(player, nearest));
			target = nearest;
		}
		if (target == null) {
			if (stalled > 0) stalled--;
			return false;
		}

		// Something that cannot be reached is ignored for a while instead of being stared at forever.
		if (++engaged > 240) {
			ignoredUntil.put(target.getId(), clock + 300);
			target = null;
			return false;
		}
		if (player.containerMenu != player.inventoryMenu) {
			player.closeContainer();
			return true;
		}
		if (player.isUsingItem()) Minecraft.getInstance().gameMode.releaseUsingItem(player);

		double distance = gap(player, target);
		if (target instanceof Creeper creeper && creeper.getSwellDir() > 0) {
			bot.debug("{} Creeper hisses {} away at {}, player at {}", bot.ticks(), distance, target.position(), player.position());
			bot.look.at(player, target.getEyePosition());
			step(player, 2 * player.getX() - target.getX(), 2 * player.getZ() - target.getZ());
			// Hitting it also pushes it back.
			if (distance <= REACH && player.getAttackStrengthScale(0.5f) > 0.6f) hit(player);
			return true;
		}
		if (distance > REACH && ++stalled > (clock < fleeUntil + FLIGHT && !walkable(player, target) ? WARY_PATIENCE : PATIENCE)) {
			avoid(player);
			return false;
		}
		int weapon = bot.tools.weapon();
		boolean ready = weapon < 0 || bot.inv.hold(weapon);
		boolean aligned = bot.look.politely(player, target.getEyePosition().add(0, -target.getBbHeight() * 0.25, 0));
		if (distance <= REACH) {
			float charge = player.getAttackStrengthScale(0.5f);
			if (ready && aligned && bystanders(player)) {
				// A fully charged sword also hits everything next to the target, and that makes calm mobs angry.
				if (charge > 0.8f) {
					Compat.swing(player, true);
					player.resetAttackStrengthTicker();
				} else if (charge > 0.6f) {
					hit(player);
				}
			} else if (ready && aligned && charge >= 0.95f) {
				hit(player);
			}
		} else if (!step(player, target.getX(), target.getZ())) {
			stalled += 2;
		}
		return true;
	}

	/** Whether a sweeping hit would also strike a mob that is better left alone. */
	private boolean bystanders(LocalPlayer player) {
		if (!Compat.id(player.getMainHandItem()).endsWith("_sword")) return false;
		return !player.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.5, 0.5, 1.5), entity -> entity != target && entity.isAlive()
			&& NEUTRAL.contains(Compat.id(entity)) && !(entity instanceof Mob mob && mob.isAggressive()) && entity.distanceToSqr(player) < 12).isEmpty();
	}

	/** Leaves everything alone that cannot be reached, and has the way planned again around it. */
	private void avoid(LocalPlayer player) {
		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12, 5, 12), e -> isThreat(player, e))) {
			if (gap(player, entity) <= REACH || entity != target && walkable(player, entity)) continue;
			bot.debug("Keeping away from {} at {}, {} away", Compat.id(entity), entity.position(), gap(player, entity));
			avoidedUntil.put(entity.getId(), clock + 200);
			lairs.put(entity.blockPosition().immutable(), clock + 1200);
		}
		stalled = 0;
		fleeUntil = clock + FLIGHT;
		alarms++;
		target = null;
	}

	private void hit(LocalPlayer player) {
		bot.debug("Hitting {} with {} health from {} away", Compat.id(target), target.getHealth(), gap(player, target));
		Minecraft.getInstance().gameMode.attack(player, target);
		Compat.swing(player, true);
		engaged = stalled = 0;
	}

	/** Whether there is a straight way to a mob, with steps of at most one block. */
	private boolean walkable(LocalPlayer player, LivingEntity mob) {
		double dx = mob.getX() - player.getX(), dz = mob.getZ() - player.getZ(), length = Math.sqrt(dx * dx + dz * dz);
		int y = bot.feet().getY();
		for (double d = 0.5; d < length; d += 0.5) {
			BlockPos pos = BlockPos.containing(player.getX() + dx / length * d, y, player.getZ() + dz / length * d);
			if (standable(pos)) continue;
			if (standable(pos.below())) y--;
			else if (standable(pos.above())) y++;
			else return false;
		}
		return Math.abs(mob.getY() - y) < 1.6;
	}

	private boolean standable(BlockPos feet) {
		return bot.terrain.openOrWater(feet) && bot.terrain.openOrWater(feet.above()) && bot.terrain.floor(feet.below());
	}

	/** Distance from the player's eyes to the nearest point of a mob. */
	private static double gap(LocalPlayer player, LivingEntity mob) {
		Vec3 eye = player.getEyePosition();
		AABB box = mob.getBoundingBox();
		double x = Math.max(box.minX, Math.min(eye.x, box.maxX)), y = Math.max(box.minY, Math.min(eye.y, box.maxY)), z = Math.max(box.minZ, Math.min(eye.z, box.maxZ));
		return eye.distanceTo(new Vec3(x, y, z));
	}

	/** Moves toward a point, but never over an edge or into something harmful. Returns whether that is possible. */
	private boolean step(LocalPlayer player, double x, double z) {
		double dx = x - player.getX(), dz = z - player.getZ(), length = Math.sqrt(dx * dx + dz * dz);
		if (length < 0.1) return false;
		BlockPos next = BlockPos.containing(player.getX() + dx / length * 0.9, player.getY() + 0.2, player.getZ() + dz / length * 0.9);
		boolean safe = bot.terrain.openOrWater(next) && (bot.terrain.floor(next.below()) || bot.terrain.open(next.below()) && bot.terrain.floor(next.below(2)));
		boolean stairs = !bot.terrain.openOrWater(next) && bot.terrain.floor(next) && bot.terrain.open(next.above()) && bot.terrain.open(next.above(2));
		if (!safe && !stairs) return false;
		bot.controls.moveToward(player, x, z);
		bot.controls.jump = stairs && player.onGround();
		return true;
	}
}

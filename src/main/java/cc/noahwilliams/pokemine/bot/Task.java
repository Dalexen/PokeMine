package cc.noahwilliams.pokemine.bot;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * One job, such as breaking a block or walking somewhere. The bot keeps a stack of tasks and runs the top one every
 * tick. A task can push another task and goes on when that one is finished.
 */
public abstract class Task {
	public enum Result { RUNNING, SUCCESS, FAIL }

	protected final Bot bot;
	protected final Minecraft mc = Minecraft.getInstance();
	/** How the last task that this one pushed ended, until {@link #takeChildResult()} is called. */
	Result childResult;
	/** Whether the bot started this task on its own, between two ticks of the one below. */
	boolean interrupts;

	protected Task(Bot bot) {
		this.bot = bot;
	}

	/** Does one tick of work. */
	public abstract Result tick();

	/** Called when the task ends for any reason, also when the bot is stopped. */
	public void end() {}

	/** What to show on the HUD, or null to show the task below. */
	public Component status() {
		return null;
	}

	/** Runs another task first. Return the result of this method from {@link #tick()}. */
	protected final Result push(Task task) {
		childResult = null;
		bot.push(task);
		return Result.RUNNING;
	}

	/** How the last pushed task ended, once. Null when none has ended since the last call. */
	protected final Result takeChildResult() {
		Result result = childResult;
		childResult = null;
		return result;
	}

	protected final LocalPlayer player() {
		return mc.player;
	}

	protected static Component text(String key, Object... args) {
		return Component.translatable("pokemine.status." + key, args);
	}
}

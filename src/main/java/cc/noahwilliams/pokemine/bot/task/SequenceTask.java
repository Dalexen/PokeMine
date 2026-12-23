package cc.noahwilliams.pokemine.bot.task;

import cc.noahwilliams.pokemine.bot.Bot;
import cc.noahwilliams.pokemine.bot.Task;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Runs tasks one after the other, stops at the first that fails, and always packs up at the end. */
public final class SequenceTask extends Task {
	private final Deque<Task> tasks;
	private final Component status;
	private boolean failed, packed;

	public SequenceTask(Bot bot, Component status, List<Task> tasks) {
		super(bot);
		this.status = status;
		this.tasks = new ArrayDeque<>(tasks);
	}

	@Override
	public Result tick() {
		if (takeChildResult() == Result.FAIL && !packed) failed = true;
		if (!failed && !tasks.isEmpty()) return push(tasks.poll());
		if (!packed) {
			packed = true;
			return push(new PackUpTask(bot));
		}
		return failed ? Result.FAIL : Result.SUCCESS;
	}

	@Override
	public Component status() {
		return status;
	}
}

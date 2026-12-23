package cc.noahwilliams.pokemine.gui;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** A slider for whole numbers. */
final class IntSlider extends AbstractSliderButton {
	private final int min, max, step;
	private final IntFunction<Component> label;
	private final IntConsumer changed;

	IntSlider(int x, int y, int width, int min, int max, int step, int value, Component tooltip, IntFunction<Component> label, IntConsumer changed) {
		super(x, y, width, 20, Component.empty(), (value - min) / (double) (max - min));
		this.min = min;
		this.max = max;
		this.step = step;
		this.label = label;
		this.changed = changed;
		if (tooltip != null) setTooltip(Tooltip.create(tooltip));
		updateMessage();
	}

	private int number() {
		return Math.min(max, min + (int) Math.round(value * (max - min) / step) * step);
	}

	@Override
	protected void updateMessage() {
		setMessage(label.apply(number()));
	}

	@Override
	protected void applyValue() {
		changed.accept(number());
	}
}

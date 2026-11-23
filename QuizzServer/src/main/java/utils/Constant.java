package utils;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.stage.Screen;

public final class Constant {

	public final static class ScreenSize {
		public static final double WIDTH = Screen.getPrimary().getVisualBounds().getWidth();
		public static final double HEIGHT = Screen.getPrimary().getVisualBounds().getHeight();
	}

	public final static class KeyMap {
		public static final KeyCodeCombination FullScreenKey = new KeyCodeCombination(KeyCode.F11);
	}

}
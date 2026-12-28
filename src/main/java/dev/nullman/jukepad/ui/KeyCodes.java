package dev.nullman.jukepad.ui;

/** The game reports keys by their place on the keyboard (USB numbers). */
public final class KeyCodes {

    public static final int ENTER = 40;
    public static final int ESCAPE = 41;
    public static final int BACKSPACE = 42;
    public static final int TAB = 43;
    public static final int SPACE = 44;
    public static final int HOME = 74;
    public static final int DELETE = 76;
    public static final int END = 77;
    public static final int RIGHT = 79;
    public static final int LEFT = 80;
    public static final int DOWN = 81;
    public static final int UP = 82;
    public static final int KEYPAD_ENTER = 88;
    public static final int FIRST_MODIFIER = 224;
    public static final int LAST_MODIFIER = 231;

    private KeyCodes() {
    }

    static boolean isModifier(int key) {
        return key >= FIRST_MODIFIER && key <= LAST_MODIFIER;
    }
}

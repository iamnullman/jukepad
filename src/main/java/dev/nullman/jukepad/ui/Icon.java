package dev.nullman.jukepad.ui;

/** In the order of tools/Assets.java. */
enum Icon {
    PLAY, STOP, STAR, SEARCH, DOWNLOAD, FOLDER, SETTINGS, CLOSE, MUSIC, BROWSER, COMPUTER, RADIO, WARNING, MIC_OFF, EDIT, DELETE, CHECK, HEADPHONES,
    OTHERS, KEYBOARD, REPEAT;

    static final int SIZE = Face.ICONS.size;

    final String letter = Character.toString(0xE000 + ordinal());
}

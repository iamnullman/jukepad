package dev.nullman.jukepad.ui;

/** One line of text the user can edit. */
final class TextBox {

    private final int longest;
    private String text = "";
    private int cursor;
    private boolean all;
    private Runnable changed = () -> { };
    private Runnable submitted = () -> { };

    TextBox(int longest) {
        this.longest = longest;
    }

    TextBox onChange(Runnable listener) {
        changed = listener;
        return this;
    }

    TextBox onEnter(Runnable listener) {
        submitted = listener;
        return this;
    }

    String text() {
        return text;
    }

    /** Does not count as a change by the user. */
    void set(String value) {
        text = value;
        cursor = value.length();
        all = false;
    }

    void selectAll() {
        all = !text.isEmpty();
    }

    void type(String typed) {
        StringBuilder clean = new StringBuilder();
        typed.codePoints().filter(code -> !Character.isISOControl(code)).forEach(clean::appendCodePoint);
        if (clean.isEmpty()) {
            return;
        }
        if (all) {
            set("");
        }
        int room = longest - text.length();
        String add = clean.length() > room ? clean.substring(0, Math.max(0, room)) : clean.toString();
        edit(text.substring(0, cursor) + add + text.substring(cursor), cursor + add.length());
    }

    boolean key(int key, Shortcut shortcut, Ui.Clipboard clipboard) {
        switch (shortcut) {
            case PASTE -> type(clipboard.clipboard().strip());
            case SELECT_ALL -> selectAll();
            case COPY, CUT -> {
                if (all) {
                    clipboard.clipboard(text);
                    if (shortcut == Shortcut.CUT) {
                        edit("", 0);
                    }
                }
            }
            case NONE -> {
                return plainKey(key);
            }
        }
        return true;
    }

    private boolean plainKey(int key) {
        switch (key) {
            case KeyCodes.BACKSPACE -> {
                if (all) {
                    edit("", 0);
                } else if (cursor > 0) {
                    int before = text.offsetByCodePoints(cursor, -1);
                    edit(text.substring(0, before) + text.substring(cursor), before);
                }
            }
            case KeyCodes.DELETE -> {
                if (all) {
                    edit("", 0);
                } else if (cursor < text.length()) {
                    edit(text.substring(0, cursor) + text.substring(text.offsetByCodePoints(cursor, 1)), cursor);
                }
            }
            case KeyCodes.LEFT -> move(all ? 0 : cursor > 0 ? text.offsetByCodePoints(cursor, -1) : 0);
            case KeyCodes.RIGHT -> move(all || cursor == text.length() ? text.length() : text.offsetByCodePoints(cursor, 1));
            case KeyCodes.HOME -> move(0);
            case KeyCodes.END -> move(text.length());
            case KeyCodes.ENTER, KeyCodes.KEYPAD_ENTER -> submitted.run();
            default -> {
                return false;
            }
        }
        return true;
    }

    private void move(int to) {
        cursor = to;
        all = false;
    }

    private void edit(String value, int at) {
        text = value;
        move(at);
        changed.run();
    }

    /** @param spare room on the right that something else needs */
    void draw(Ui ui, String key, String hint, double x, double y, double w, double h, Face face, Icon icon, double spare) {
        Paint paint = ui.paint();
        boolean focused = ui.focus() == this;
        double hover = ui.hover(key, x, y, w, h);
        paint.round(x, y, w, h, Ui.CORNER, Look.PAD);
        paint.outline(x, y, w, h, Ui.CORNER, focused ? Look.MUTED : Look.mix(Look.LINE, Look.STRONG_LINE, hover));
        double left = x + 12;
        if (icon != null) {
            paint.icon(icon, x + 11, y + (h - Icon.SIZE) / 2, Look.MUTED);
            left += 27;
        }
        double room = x + w - 12 - spare - left;
        double top = y + (h - face.line) / 2;
        if (text.isEmpty()) {
            paint.text(face, paint.fit(face, hint, room), left, top, Look.MUTED);
        }
        if (!text.isEmpty() || focused) {
            // Slide the text until the cursor is in view.
            int from = 0;
            while (focused && from < cursor && paint.width(face, text.substring(from, cursor)) > room - 4) {
                from = text.offsetByCodePoints(from, 1);
            }
            String shown = focused ? paint.start(face, text.substring(from), room) : paint.fit(face, text, room);
            if (all && focused) {
                paint.round(left - 2, top - 1, paint.width(face, shown) + 4, face.line + 2, 4, 0xFF3A3A42);
            }
            paint.text(face, shown, left, top, Look.TEXT);
            if (focused && !all && ui.now() / 530 % 2 == 0) {
                paint.rect(left + paint.width(face, text.substring(from, cursor)), top + 1, 1.5, face.line - 2, Look.TEXT);
            }
        }
        ui.zone(key, x, y, w, h, () -> {
            ui.focus(this);
            selectAll();
        }).isText = true;
    }
}

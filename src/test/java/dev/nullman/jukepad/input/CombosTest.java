package dev.nullman.jukepad.input;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import dev.nullman.jukepad.input.Combos.Action;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombosTest {

    private static final int CTRL = 224;
    private static final int W = 26;
    private static final int ONE = 30;

    private final Combos combos = new Combos();
    private final Set<Integer> keyboard = new HashSet<>();

    @BeforeEach
    void setUp() {
        combos.set(Map.of("plain", List.of(ONE), "ctrl", List.of(CTRL, ONE), "none", List.of()));
    }

    private Combos.Result press(int key) {
        keyboard.add(key);
        return combos.handle(Action.PRESS, key, false, keyboard::contains);
    }

    private Combos.Result release(int key) {
        keyboard.remove(key);
        return combos.handle(Action.RELEASE, key, false, keyboard::contains);
    }

    @Test
    void largerComboWins() {
        assertEquals(Optional.of("plain"), press(ONE).sound());
        release(ONE);
        assertFalse(press(CTRL).hide());
        assertEquals(Optional.of("ctrl"), press(ONE).sound());
    }

    @Test
    void worksWhileWalking() {
        press(W);
        assertEquals(Optional.of("plain"), press(ONE).sound());
    }

    @Test
    void gameSeesEveryReleaseOfAKeyItSawPressed() {
        assertFalse(press(CTRL).hide());
        assertTrue(press(ONE).hide());
        assertTrue(release(ONE).hide());
        assertFalse(release(CTRL).hide());
    }

    @Test
    void holdingDoesNotRepeat() {
        press(ONE);
        Combos.Result repeat = combos.handle(Action.REPEAT, ONE, false, keyboard::contains);
        assertTrue(repeat.hide());
        assertTrue(repeat.sound().isEmpty());
    }

    @Test
    void typingIsLeftAlone() {
        keyboard.add(ONE);
        Combos.Result result = combos.handle(Action.PRESS, ONE, true, keyboard::contains);
        assertFalse(result.hide());
        assertTrue(result.sound().isEmpty());
    }

    @Test
    void lostReleaseIsForgotten() {
        press(CTRL);
        keyboard.clear();
        assertEquals(Optional.of("plain"), press(ONE).sound());
    }
}

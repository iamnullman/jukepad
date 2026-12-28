package dev.nullman.jukepad.input;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

/** Finds out which sound the pressed keys belong to, and which key events the game should not see. */
public final class Combos {

    public enum Action {
        PRESS, REPEAT, RELEASE
    }

    /** @param hide whether the game must not see this event */
    public record Result(Optional<String> sound, boolean hide) {
    }

    private static final Result PASS = new Result(Optional.empty(), false);

    private final Map<String, Set<Integer>> combos = new HashMap<>();
    private final Set<Integer> down = new HashSet<>();
    private final Set<Integer> hidden = new HashSet<>();

    public void set(Map<String, ? extends Collection<Integer>> sounds) {
        combos.clear();
        sounds.forEach((sound, keys) -> {
            if (!keys.isEmpty()) {
                combos.put(sound, Set.copyOf(new HashSet<>(keys)));
            }
        });
    }

    /** @param isDown asks the keyboard itself, because releases get lost while another window is in front */
    public Result handle(Action action, int key, boolean typing, IntPredicate isDown) {
        switch (action) {
            case RELEASE -> {
                down.remove(key);
                // The game only misses the release of a key whose press it missed too.
                return hidden.remove(key) ? new Result(Optional.empty(), true) : PASS;
            }
            case REPEAT -> {
                return hidden.contains(key) ? new Result(Optional.empty(), true) : PASS;
            }
            default -> {
                down.removeIf(held -> !isDown.test(held));
                hidden.retainAll(down);
                down.add(key);
                if (typing) {
                    return PASS;
                }
                // Ctrl+1 wins over 1.
                Optional<String> sound = combos.entrySet().stream()
                        .filter(entry -> entry.getValue().contains(key) && down.containsAll(entry.getValue()))
                        .max(Map.Entry.comparingByValue(java.util.Comparator.comparingInt(Set::size)))
                        .map(Map.Entry::getKey);
                if (sound.isEmpty()) {
                    return PASS;
                }
                hidden.add(key);
                return new Result(sound, true);
            }
        }
    }
}

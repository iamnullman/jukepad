package dev.nullman.jukepad.live;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_INT;

/** Spotify shows "Artist - Song" as its window title while something plays. */
final class WindowTitles {

    private static final int NEXT = 2;
    private static final int MOST_WINDOWS = 5000;

    private final MethodHandle topWindow;
    private final MethodHandle nextWindow;
    private final MethodHandle processId;
    private final MethodHandle text;

    WindowTitles() {
        Linker linker = Linker.nativeLinker();
        SymbolLookup user = SymbolLookup.libraryLookup("user32.dll", Arena.global());
        topWindow = linker.downcallHandle(user.findOrThrow("GetTopWindow"), FunctionDescriptor.of(ADDRESS, ADDRESS));
        nextWindow = linker.downcallHandle(user.findOrThrow("GetWindow"), FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT));
        processId = linker.downcallHandle(user.findOrThrow("GetWindowThreadProcessId"), FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS));
        text = linker.downcallHandle(user.findOrThrow("GetWindowTextW"), FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT));
    }

    Optional<String> song(long pid) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment id = arena.allocate(JAVA_INT);
            MemorySegment buffer = arena.allocate(1024, 2);
            MemorySegment window = (MemorySegment) topWindow.invokeExact(MemorySegment.NULL);
            for (int i = 0; i < MOST_WINDOWS && !window.equals(MemorySegment.NULL); i++) {
                int ignored = (int) processId.invokeExact(window, id);
                if (id.get(JAVA_INT, 0) == (int) pid) {
                    int length = (int) text.invokeExact(window, buffer, 511);
                    String title = new String(buffer.asSlice(0, length * 2L).toArray(java.lang.foreign.ValueLayout.JAVA_BYTE), StandardCharsets.UTF_16LE);
                    if (title.contains(" - ")) {
                        return Optional.of(title);
                    }
                }
                window = (MemorySegment) nextWindow.invokeExact(window, NEXT);
            }
            return Optional.empty();
        } catch (Throwable throwable) {
            return Optional.empty();
        }
    }
}

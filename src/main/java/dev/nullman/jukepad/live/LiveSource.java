package dev.nullman.jukepad.live;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** What is captured from this computer. */
public enum LiveSource {
    SPOTIFY("spotify"),
    BROWSER("chrome", "msedge", "firefox", "opera", "brave", "vivaldi", "zen", "arc"),
    /** Everything except the game, otherwise other players would hear their own voices. */
    COMPUTER;

    private static final int MOST = 4;

    private final Set<String> programs;

    LiveSource(String... programs) {
        this.programs = Set.of(programs);
    }

    record Target(long pid, boolean exclude) {
    }

    List<Target> findTargets() {
        if (this == COMPUTER) {
            return List.of(new Target(ProcessHandle.current().pid(), true));
        }
        // A program is a tree of processes; its root stands for all of them.
        return ProcessHandle.allProcesses()
                .filter(process -> name(process).filter(programs::contains).isPresent())
                .filter(process -> process.parent().flatMap(LiveSource::name).filter(programs::contains).isEmpty())
                .limit(MOST)
                .map(process -> new Target(process.pid(), false))
                .toList();
    }

    private static Optional<String> name(ProcessHandle process) {
        return process.info().command().map(command -> command
                .substring(command.lastIndexOf(File.separatorChar) + 1)
                .toLowerCase(Locale.ROOT)
                .replace(".exe", ""));
    }
}

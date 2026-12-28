package dev.nullman.jukepad.download;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Turns links and song names into mp3 files in the sounds folder, one after the other, away from the game. */
public final class Downloads {

    private static final Logger LOGGER = LoggerFactory.getLogger("JukePad");
    private static final Pattern PERCENT = Pattern.compile("\\[download]\\s+([\\d.]+)% of.*");
    private static final int MAX_BYTES = 200_000_000;
    private static final int LISTED = 30;

    private final Path sounds;
    private final YtDlp tool;
    private final Supplier<Codecs> codecs;
    private final IntSupplier maxMinutes;
    private final Consumer<Download> onDone;
    private final List<Download> list = new CopyOnWriteArrayList<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "jukepad-download");
        thread.setDaemon(true);
        return thread;
    });

    /** @param onDone called on the download thread */
    public Downloads(Path sounds, Path tools, Supplier<Codecs> codecs, IntSupplier maxMinutes, Consumer<Download> onDone) {
        this.sounds = sounds;
        this.tool = new YtDlp(tools);
        this.codecs = codecs;
        this.maxMinutes = maxMinutes;
        this.onDone = onDone;
    }

    /** Newest first. */
    public List<Download> list() {
        return list;
    }

    public boolean needsTool() {
        return !tool.isInstalled();
    }

    public static boolean isLink(String typed) {
        return Request.parse(typed).filter(request -> !(request instanceof Request.Search)).isPresent();
    }

    /** Returns false when the text is neither a link nor a name. */
    public boolean add(String typed) {
        Optional<Request> request = Request.parse(typed);
        request.ifPresent(value -> {
            Download download = new Download(value, typed.strip());
            list.addFirst(download);
            while (list.size() > LISTED && list.getLast().step().isOver()) {
                list.removeLast();
            }
            worker.execute(() -> run(download));
        });
        return request.isPresent();
    }

    private void run(Download download) {
        if (download.isCancelled()) {
            return;
        }
        Path work = null;
        try {
            work = Files.createTempDirectory("jukepad-");
            download(download, work);
            onDone.accept(download);
        } catch (Problem problem) {
            LOGGER.warn("Download of '{}' failed: {}", download.title(), problem.getMessage());
            download.fail(problem.key());
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Download of '{}' failed", download.title(), exception);
            download.fail("jukepad.problem.unknown");
        } catch (OutOfMemoryError error) {
            download.fail("jukepad.problem.memory");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            if (download.isCancelled()) {
                download.step(Download.Step.CANCELLED);
            }
            if (work != null) {
                delete(work);
            }
        }
    }

    private void download(Download download, Path work) throws Problem, IOException, InterruptedException {
        Codecs tools = codecs.get();
        if (tools == null) {
            throw new Problem("jukepad.problem.voicechat");
        }
        String target;
        String title = null;
        List<String> filter = new ArrayList<>();
        int limit = maxMinutes.getAsInt() * 60;
        switch (download.request) {
            case Request.Link link -> {
                target = link.url();
                // A page may hold a whole list; one link is one sound.
                filter.addAll(List.of("--match-filters", "!is_live & duration<=?" + limit, "--playlist-items", "1"));
            }
            case Request.Search search -> {
                target = "ytsearch5:" + search.words();
                filter.addAll(List.of("--match-filters", "!is_live & duration<=" + limit, "--max-downloads", "1"));
            }
            case Request.SpotifyTrack track -> {
                download.step(Download.Step.SEARCHING);
                SpotifyPage.Song song = SpotifyPage.load(track.id());
                title = song.title();
                download.title(title);
                target = "ytsearch8:" + title;
                // The same length means the same recording, not a cover or a ten hour loop.
                filter.addAll(List.of("--match-filters", "!is_live & duration>=" + (song.seconds() - 6) + " & duration<=" + (song.seconds() + 6),
                        "--max-downloads", "1"));
            }
            case Request.Collection _ -> throw new Problem("jukepad.problem.collection");
        }

        download.step(Download.Step.TOOL);
        tool.prepare(download::progress);
        stopIfCancelled(download);

        download.step(Download.Step.SEARCHING);
        Path titleFile = work.resolve("title.txt");
        boolean ffmpeg = YtDlp.findOnPath("ffmpeg").isPresent();
        List<String> arguments = new ArrayList<>(List.of(
                "--max-filesize", "200M",
                "-f", "bestaudio[acodec=opus][ext=webm]/bestaudio[ext=mp3]/best[ext=mp3]" + (ffmpeg ? "/bestaudio/best" : ""),
                "-o", work.resolve("audio.%(ext)s").toString(),
                "--print-to-file", "before_dl:%(title)s", titleFile.toString()));
        arguments.addAll(filter);
        String[] skipped = new String[1];
        String known = title;
        Optional<String> error = tool.run(arguments, target, line -> {
            Matcher percent = PERCENT.matcher(line);
            if (percent.matches()) {
                if (download.step() != Download.Step.LOADING) {
                    download.step(Download.Step.LOADING);
                    if (known == null) {
                        readTitle(titleFile).ifPresent(download::title);
                    }
                }
                download.progress(Double.parseDouble(percent.group(1)) / 100);
            } else if (line.contains("does not pass filter")) {
                skipped[0] = line;
            }
        }, download::isCancelled);
        stopIfCancelled(download);
        if (error.isPresent()) {
            throw explain(error.get(), ffmpeg);
        }
        Path audio = find(work).orElseThrow(() -> new Problem(
                download.request instanceof Request.Link && skipped[0] != null ? "jukepad.problem.long" : "jukepad.problem.nothing"));

        if (title == null) {
            title = readTitle(titleFile).orElse(download.title());
            download.title(title);
        }
        download.step(Download.Step.SAVING);
        Path ready = save(audio, work, tools, download);
        stopIfCancelled(download);
        Files.createDirectories(sounds);
        String extension = ready.toString().substring(ready.toString().lastIndexOf('.'));
        Path file = FileNames.free(sounds, FileNames.clean(title), extension);
        Files.move(ready, file);
        download.done(file.getFileName().toString());
    }

    private static Optional<String> readTitle(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).lines().map(String::strip).filter(line -> !line.isEmpty()).findFirst();
        } catch (IOException exception) {
            return Optional.empty();
        }
    }

    static Problem explain(String error, boolean ffmpeg) {
        String text = error.toLowerCase(Locale.ROOT);
        String key;
        if (text.contains("rate-limit") || text.contains("too many requests") || text.contains("not a bot")) {
            key = "jukepad.problem.limited";
        } else if (text.contains("requested format is not available") && !ffmpeg) {
            key = "jukepad.problem.ffmpeg";
        } else if (text.contains("unsupported url") || text.contains("is not a valid url")) {
            key = "jukepad.problem.site";
        } else if (text.contains("sign in") || text.contains("log in") || text.contains("login") || text.contains("private") || text.contains("cookies")) {
            key = "jukepad.problem.login";
        } else if (text.contains("unavailable") || text.contains("removed") || text.contains("404")) {
            key = "jukepad.problem.gone";
        } else if (text.contains("getaddrinfo") || text.contains("timed out") || text.contains("connection")) {
            key = "jukepad.problem.internet";
        } else {
            key = "jukepad.problem.unknown";
        }
        return new Problem(key, error, null);
    }

    private static void stopIfCancelled(Download download) throws InterruptedException, Problem {
        if (download.isCancelled()) {
            throw new Problem("jukepad.problem.cancelled");
        }
    }

    private static Optional<Path> find(Path work) throws IOException {
        try (Stream<Path> files = Files.list(work)) {
            return files.filter(file -> file.getFileName().toString().startsWith("audio.") && !file.toString().endsWith(".part")).findFirst();
        }
    }

    private static Path save(Path audio, Path work, Codecs codecs, Download download) throws IOException, Problem, InterruptedException {
        String name = audio.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp3")) {
            return audio;
        }
        if (Files.size(audio) > MAX_BYTES) {
            throw new Problem("jukepad.problem.long");
        }
        if (name.endsWith(".webm")) {
            Function<byte[], short[]> opus = codecs.openOpus();
            List<byte[]> packets = null;
            try {
                packets = WebmOpus.packets(Files.readAllBytes(audio));
            } catch (IOException exception) {
                LOGGER.info("Reading {} with ffmpeg instead: {}", name, exception.getMessage());
            }
            // The decoder of the voice chat only takes packets of 20 ms, which is what websites use.
            if (opus != null && packets != null && packets.stream().allMatch(packet -> WebmOpus.samples(packet) == 960)) {
                Path out = work.resolve("ready.mp3");
                try (OutputStream file = new BufferedOutputStream(Files.newOutputStream(out))) {
                    Codecs.Writer mp3 = codecs.openMp3(file);
                    if (mp3 != null) {
                        for (int i = 0; i < packets.size() && !download.isCancelled(); i++) {
                            mp3.write(opus.apply(packets.get(i)));
                            download.progress((double) i / packets.size());
                        }
                        mp3.close();
                        return out;
                    }
                }
            }
        }
        Path ffmpeg = YtDlp.findOnPath("ffmpeg").orElseThrow(() -> new Problem("jukepad.problem.ffmpeg"));
        Path out = work.resolve("converted.mp3");
        Process process = new ProcessBuilder(ffmpeg.toString(), "-nostdin", "-loglevel", "error", "-y", "-i", audio.toString(),
                "-vn", "-ac", "1", "-ar", "48000", "-b:a", "160k", out.toString())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        if (process.waitFor() != 0) {
            throw new Problem("jukepad.problem.unknown", "ffmpeg could not read " + name, null);
        }
        return out;
    }

    private static void delete(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }
            Files.deleteIfExists(folder);
        } catch (IOException exception) {
            LOGGER.debug("Could not clean up {}", folder, exception);
        }
    }
}

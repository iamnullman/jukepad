package dev.nullman.jukepad.download;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The program that knows how to get audio out of websites. Fetched from its official releases on first use. */
final class YtDlp {

    private static final Logger LOGGER = LoggerFactory.getLogger("JukePad");
    private static final String RELEASE = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/";
    private static final Duration FRESH = Duration.ofDays(7);

    private final Path folder;
    private final String fileName;

    YtDlp(Path folder) {
        this.folder = folder;
        String system = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        boolean arm = System.getProperty("os.arch").equals("aarch64");
        if (system.startsWith("windows")) {
            fileName = arm ? "yt-dlp_arm64.exe" : "yt-dlp.exe";
        } else if (system.startsWith("mac")) {
            fileName = "yt-dlp_macos";
        } else {
            fileName = arm ? "yt-dlp_linux_aarch64" : "yt-dlp_linux";
        }
    }

    private Path file() {
        return folder.resolve(fileName);
    }

    boolean isInstalled() {
        return Files.isRegularFile(file());
    }

    /** Websites change often, so an old copy is replaced; without internet the old one stays. */
    void prepare(DoubleConsumer progress) throws Problem {
        try {
            if (isInstalled() && Files.getLastModifiedTime(file()).toInstant().isAfter(Instant.now().minus(FRESH))) {
                return;
            }
        } catch (IOException ignored) {
            // Fetch it again.
        }
        try {
            fetch(progress);
        } catch (IOException exception) {
            if (!isInstalled()) {
                throw new Problem("jukepad.problem.tool", exception.toString(), exception);
            }
            LOGGER.warn("Could not update yt-dlp: {}", exception.toString());
        }
    }

    private void fetch(DoubleConsumer progress) throws IOException {
        Files.createDirectories(folder);
        String sums = Web.get(RELEASE + "SHA2-256SUMS", (in, length) -> new String(in.readNBytes(100_000), StandardCharsets.UTF_8));
        String expected = sums.lines()
                .map(line -> line.split("\\s+"))
                .filter(parts -> parts.length == 2 && parts[1].equals(fileName))
                .map(parts -> parts[0])
                .findFirst()
                .orElseThrow(() -> new IOException("No checksum for " + fileName));
        Path temporary = Files.createTempFile(folder, "yt-dlp", ".tmp");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            Web.get(RELEASE + fileName, (in, length) -> {
                try (DigestInputStream checked = new DigestInputStream(in, digest); OutputStream out = Files.newOutputStream(temporary)) {
                    byte[] buffer = new byte[1 << 16];
                    long done = 0;
                    int count;
                    while ((count = checked.read(buffer)) > 0) {
                        out.write(buffer, 0, count);
                        done += count;
                        if (length > 0) {
                            progress.accept((double) done / length);
                        }
                    }
                }
                return null;
            });
            if (!HexFormat.of().formatHex(digest.digest()).equalsIgnoreCase(expected)) {
                throw new IOException("Checksum of yt-dlp does not match");
            }
            if (!temporary.toFile().setExecutable(true) && !fileName.endsWith(".exe")) {
                throw new IOException("Could not make yt-dlp executable");
            }
            Files.move(temporary, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (NoSuchAlgorithmException exception) {
            throw new IOException(exception);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Runs it without a shell and returns the last error it printed, or empty after success. */
    Optional<String> run(List<String> arguments, String target, Consumer<String> onLine, BooleanSupplier cancelled)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of(file().toString(), "--ignore-config", "--no-playlist", "--newline",
                "--encoding", "utf-8", "--socket-timeout", "20", "--retries", "3"));
        for (String runtime : List.of("node", "bun")) {
            if (findOnPath(runtime).isPresent()) {
                command.addAll(List.of("--js-runtimes", runtime));
            }
        }
        command.addAll(arguments);
        command.add("--");
        command.add(target);
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        process.getOutputStream().close();
        Thread watcher = Thread.ofPlatform().daemon().name("jukepad-download-watch").start(() -> {
            try {
                while (!process.waitFor(200, TimeUnit.MILLISECONDS)) {
                    if (cancelled.getAsBoolean()) {
                        process.descendants().forEach(ProcessHandle::destroyForcibly);
                        process.destroyForcibly();
                    }
                }
            } catch (InterruptedException ignored) {
                // The download is over.
            }
        });
        String error = "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("ERROR:")) {
                    error = line;
                }
                onLine.accept(line);
            }
        }
        int code = process.waitFor();
        watcher.interrupt();
        // 101 means that the wished number of downloads is reached.
        return code == 0 || code == 101 ? Optional.empty() : Optional.of(error.isEmpty() ? "Exit code " + code : error);
    }

    static Optional<Path> findOnPath(String program) {
        String path = System.getenv("PATH");
        if (path == null) {
            return Optional.empty();
        }
        boolean windows = File.separatorChar != '/';
        for (String folder : path.split(File.pathSeparator)) {
            try {
                Path file = Path.of(folder, windows ? program + ".exe" : program);
                if (Files.isRegularFile(file)) {
                    return Optional.of(file);
                }
            } catch (RuntimeException ignored) {
                // Not a valid folder name.
            }
        }
        return Optional.empty();
    }
}

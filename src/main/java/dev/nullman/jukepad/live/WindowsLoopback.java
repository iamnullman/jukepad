package dev.nullman.jukepad.live;

import java.io.IOException;
import java.lang.foreign.AddressLayout;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;
import static java.lang.foreign.ValueLayout.JAVA_SHORT;

/**
 * Records what one program plays, without touching what the user hears.
 * Uses the process loopback of the Windows audio API (Windows 10 2004 and later).
 * All methods have to be called from the same thread.
 */
final class WindowsLoopback implements AutoCloseable {

    /** Fewer channels than the sound card has make Windows turn the audio down, so always ask for 7.1. */
    private static final int CHANNELS = 8;
    private static final int SPEAKERS_7_1 = 0x63F;
    private static final int FRAME_BYTES = CHANNELS * Float.BYTES;
    private static final int LOOPBACK_FLAG = 0x00020000;
    private static final int CONVERT_FLAGS = 0x80000000 | 0x08000000;
    private static final int SILENT_FLAG = 2;
    private static final int E_NOINTERFACE = 0x80004002;

    private static final UUID IUNKNOWN = UUID.fromString("00000000-0000-0000-C000-000000000046");
    private static final UUID IAGILE_OBJECT = UUID.fromString("94EA2B94-E9CC-49E0-C0FF-EE64CA8F5B90");
    private static final UUID COMPLETION_HANDLER = UUID.fromString("41D949AB-9862-444A-80F6-C261334DA5EB");
    private static final UUID AUDIO_CLIENT = UUID.fromString("1CB9AD4C-DBFA-4C32-B178-C2F568A703B2");
    private static final UUID CAPTURE_CLIENT = UUID.fromString("C8ADBD64-E71E-48A0-A4DE-185C395CD317");

    private static final UUID FLOAT_SAMPLES = UUID.fromString("00000003-0000-0010-8000-00AA00389B71");

    private static final Linker LINKER = Linker.nativeLinker();
    private static final AddressLayout POINTER = ADDRESS;

    /** Windows may release the handler late, so it lives as long as the game. */
    private static MemorySegment completionHandler;
    private static volatile CountDownLatch activation;

    private final Arena arena = Arena.ofConfined();
    private boolean comInitialized;
    private MemorySegment audioClient = MemorySegment.NULL;
    private MemorySegment captureClient = MemorySegment.NULL;
    private final MemorySegment packetFrames = arena.allocate(JAVA_INT);
    private final MemorySegment data = arena.allocate(POINTER);
    private final MemorySegment frames = arena.allocate(JAVA_INT);
    private final MemorySegment flags = arena.allocate(JAVA_INT);

    static boolean isSupported() {
        return System.getProperty("os.name").startsWith("Windows") && System.getProperty("os.arch").contains("64");
    }

    WindowsLoopback(long pid, boolean excludeProcess) throws IOException {
        try {
            open(pid, excludeProcess);
        } catch (IOException | RuntimeException exception) {
            close();
            throw exception;
        }
    }

    private void open(long pid, boolean excludeProcess) throws IOException {
        SymbolLookup ole = SymbolLookup.libraryLookup("ole32.dll", arena);
        int initialized = call(ole, "CoInitializeEx", MemorySegment.NULL, 0);
        comInitialized = initialized >= 0;

        audioClient = activate(pid, excludeProcess);

        MemorySegment format = arena.allocate(40, 4);
        format.set(JAVA_SHORT, 0, (short) 0xFFFE);
        format.set(JAVA_SHORT, 2, (short) CHANNELS);
        format.set(JAVA_INT, 4, 48_000);
        format.set(JAVA_INT, 8, 48_000 * FRAME_BYTES);
        format.set(JAVA_SHORT, 12, (short) FRAME_BYTES);
        format.set(JAVA_SHORT, 14, (short) 32);
        format.set(JAVA_SHORT, 16, (short) 22);
        format.set(JAVA_SHORT, 18, (short) 32);
        format.set(JAVA_INT, 20, SPEAKERS_7_1);
        MemorySegment.copy(guid(arena, FLOAT_SAMPLES), 0, format, 24, 16);
        check("Initialize", method(audioClient, 3, 0, LOOPBACK_FLAG | CONVERT_FLAGS, 2_000_000L, 0L, format, MemorySegment.NULL));

        MemorySegment out = arena.allocate(POINTER);
        check("GetService", method(audioClient, 14, guid(arena, CAPTURE_CLIENT), out));
        captureClient = out.get(POINTER, 0);
        check("Start", method(audioClient, 10));
    }

    private MemorySegment activate(long pid, boolean excludeProcess) throws IOException {
        MemorySegment parameters = arena.allocate(12, 4);
        parameters.set(JAVA_INT, 0, 1);
        parameters.set(JAVA_INT, 4, (int) pid);
        parameters.set(JAVA_INT, 8, excludeProcess ? 1 : 0);

        // PROPVARIANT that points to the parameters as a blob.
        MemorySegment variant = arena.allocate(24, 8);
        variant.set(JAVA_SHORT, 0, (short) 65);
        variant.set(JAVA_INT, 8, (int) parameters.byteSize());
        variant.set(POINTER, 16, parameters);

        MemorySegment device = arena.allocateFrom("VAD" + (char) 92 + "Process_Loopback", StandardCharsets.UTF_16LE);
        MemorySegment operationOut = arena.allocate(POINTER);
        SymbolLookup devices = SymbolLookup.libraryLookup("mmdevapi.dll", arena);

        synchronized (WindowsLoopback.class) {
            CountDownLatch latch = new CountDownLatch(1);
            activation = latch;
            check("ActivateAudioInterfaceAsync", call(devices, "ActivateAudioInterfaceAsync",
                    device, guid(arena, AUDIO_CLIENT), variant, handler(), operationOut));
            MemorySegment operation = operationOut.get(POINTER, 0);
            try {
                if (!latch.await(5, TimeUnit.SECONDS)) {
                    throw new IOException("Windows did not answer the capture request");
                }
                MemorySegment result = arena.allocate(JAVA_INT);
                MemorySegment client = arena.allocate(POINTER);
                check("GetActivateResult", method(operation, 3, result, client));
                check("Activation", result.get(JAVA_INT, 0));
                return client.get(POINTER, 0);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted", exception);
            } finally {
                method(operation, 2);
            }
        }
    }

    /** Fills the array with mono samples from -1 to 1 and returns their count, or 0 when nothing is waiting. */
    int read(float[] target) throws IOException {
        int written = 0;
        while (true) {
            check("GetNextPacketSize", method(captureClient, 5, packetFrames));
            int next = packetFrames.get(JAVA_INT, 0);
            if (next == 0 || written + next > target.length) {
                return written;
            }
            check("GetBuffer", method(captureClient, 3, data, frames, flags, MemorySegment.NULL, MemorySegment.NULL));
            int count = frames.get(JAVA_INT, 0);
            boolean silent = (flags.get(JAVA_INT, 0) & SILENT_FLAG) != 0;
            MemorySegment pcm = data.get(POINTER, 0).reinterpret((long) count * FRAME_BYTES);
            for (int i = 0; i < count; i++) {
                long offset = (long) i * FRAME_BYTES;
                target[written++] = silent ? 0 : mono(pcm, offset);
            }
            check("ReleaseBuffer", method(captureClient, 4, count));
        }
    }

    /** Front left, front right, centre, bass, back pair, side pair. */
    private static float mono(MemorySegment pcm, long offset) {
        float front = pcm.get(JAVA_FLOAT, offset) + pcm.get(JAVA_FLOAT, offset + 4);
        float centre = pcm.get(JAVA_FLOAT, offset + 8);
        float around = pcm.get(JAVA_FLOAT, offset + 16) + pcm.get(JAVA_FLOAT, offset + 20)
                + pcm.get(JAVA_FLOAT, offset + 24) + pcm.get(JAVA_FLOAT, offset + 28);
        return front / 2 + centre * 0.707f + around * 0.354f;
    }

    @Override
    public void close() {
        if (!audioClient.equals(MemorySegment.NULL)) {
            method(audioClient, 11);
        }
        if (!captureClient.equals(MemorySegment.NULL)) {
            method(captureClient, 2);
            captureClient = MemorySegment.NULL;
        }
        if (!audioClient.equals(MemorySegment.NULL)) {
            method(audioClient, 2);
            audioClient = MemorySegment.NULL;
        }
        if (comInitialized) {
            comInitialized = false;
            MemorySegment address = SymbolLookup.libraryLookup("ole32.dll", arena).findOrThrow("CoUninitialize");
            try {
                LINKER.downcallHandle(address, FunctionDescriptor.ofVoid()).invoke();
            } catch (Throwable throwable) {
                throw new IllegalStateException(throwable);
            }
        }
        arena.close();
    }

    // -- completion handler, called by Windows on its own thread --

    private static MemorySegment handler() {
        if (completionHandler == null) {
            Arena global = Arena.global();
            MemorySegment table = global.allocate(MemoryLayout.sequenceLayout(4, POINTER));
            table.setAtIndex(POINTER, 0, upcall("queryInterface", MemorySegment.class, MemorySegment.class, MemorySegment.class));
            table.setAtIndex(POINTER, 1, upcall("keepAlive", MemorySegment.class));
            table.setAtIndex(POINTER, 2, upcall("keepAlive", MemorySegment.class));
            table.setAtIndex(POINTER, 3, upcall("activateCompleted", MemorySegment.class, MemorySegment.class));
            MemorySegment object = global.allocate(POINTER);
            object.set(POINTER, 0, table);
            completionHandler = object;
        }
        return completionHandler;
    }

    private static MemorySegment upcall(String name, Class<?>... parameters) {
        try {
            MethodHandle handle = MethodHandles.lookup().findStatic(
                    WindowsLoopback.class, name, MethodType.methodType(int.class, parameters));
            MemoryLayout[] layouts = new MemoryLayout[parameters.length];
            java.util.Arrays.fill(layouts, POINTER);
            return LINKER.upcallStub(handle, FunctionDescriptor.of(JAVA_INT, layouts), Arena.global());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @SuppressWarnings("unused")
    private static int queryInterface(MemorySegment self, MemorySegment id, MemorySegment out) {
        MemorySegment requested = id.reinterpret(16);
        MemorySegment target = out.reinterpret(POINTER.byteSize());
        for (UUID supported : new UUID[]{IUNKNOWN, IAGILE_OBJECT, COMPLETION_HANDLER}) {
            try (Arena local = Arena.ofConfined()) {
                if (requested.mismatch(guid(local, supported)) == -1) {
                    target.set(POINTER, 0, self);
                    return 0;
                }
            }
        }
        target.set(POINTER, 0, MemorySegment.NULL);
        return E_NOINTERFACE;
    }

    @SuppressWarnings("unused")
    private static int keepAlive(MemorySegment self) {
        return 1;
    }

    @SuppressWarnings("unused")
    private static int activateCompleted(MemorySegment self, MemorySegment operation) {
        CountDownLatch latch = activation;
        if (latch != null) {
            latch.countDown();
        }
        return 0;
    }

    // -- calling helpers --

    private static MemorySegment guid(Arena arena, UUID id) {
        MemorySegment segment = arena.allocate(16, 8);
        long high = id.getMostSignificantBits();
        segment.set(JAVA_INT, 0, (int) (high >>> 32));
        segment.set(JAVA_SHORT, 4, (short) (high >>> 16));
        segment.set(JAVA_SHORT, 6, (short) high);
        segment.set(JAVA_LONG, 8, Long.reverseBytes(id.getLeastSignificantBits()));
        return segment;
    }

    private static int call(SymbolLookup library, String name, Object... arguments) {
        return invoke(library.findOrThrow(name), arguments);
    }

    /** Calls a COM method by its position in the interface. */
    private static int method(MemorySegment object, int index, Object... arguments) {
        MemorySegment table = object.reinterpret(POINTER.byteSize()).get(POINTER, 0);
        MemorySegment address = table.reinterpret((index + 1) * POINTER.byteSize()).getAtIndex(POINTER, index);
        Object[] all = new Object[arguments.length + 1];
        all[0] = object;
        System.arraycopy(arguments, 0, all, 1, arguments.length);
        return invoke(address, all);
    }

    private static final java.util.Map<java.util.List<MemoryLayout>, MethodHandle> HANDLES =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static int invoke(MemorySegment address, Object... arguments) {
        MemoryLayout[] layouts = new MemoryLayout[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            layouts[i] = switch (arguments[i]) {
                case Integer _ -> JAVA_INT;
                case Long _ -> JAVA_LONG;
                default -> POINTER;
            };
        }
        MethodHandle handle = HANDLES.computeIfAbsent(java.util.List.of(layouts), key ->
                LINKER.downcallHandle(FunctionDescriptor.of(JAVA_INT, key.toArray(MemoryLayout[]::new)))
                        .asSpreader(1, Object[].class, key.size()));
        try {
            return (int) handle.invoke(address, arguments);
        } catch (Throwable throwable) {
            throw new IllegalStateException(throwable);
        }
    }

    private static void check(String step, int result) throws IOException {
        if (result < 0) {
            throw new IOException(step + " failed: 0x" + Integer.toHexString(result));
        }
    }
}

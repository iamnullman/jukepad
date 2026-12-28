package dev.nullman.jukepad.download;

/** One song on its way into the library. Written by the download thread, read by the menu. */
public final class Download {

    public enum Step {
        WAITING, TOOL, SEARCHING, LOADING, SAVING, DONE, FAILED, CANCELLED;

        public boolean isOver() {
            return this == DONE || this == FAILED || this == CANCELLED;
        }
    }

    final Request request;
    private volatile String title;
    private volatile Step step = Step.WAITING;
    private volatile double progress;
    private volatile String problem = "";
    private volatile String sound = "";
    private volatile boolean cancelled;

    Download(Request request, String title) {
        this.request = request;
        this.title = title;
    }

    public String title() {
        return title;
    }

    public Step step() {
        return step;
    }

    /** From 0 to 1 within the current step. */
    public double progress() {
        return progress;
    }

    /** The key of the sentence that explains the failure. */
    public String problem() {
        return problem;
    }

    /** The file name of the finished sound. */
    public String sound() {
        return sound;
    }

    public void cancel() {
        cancelled = true;
        if (step == Step.WAITING) {
            step = Step.CANCELLED;
        }
    }

    boolean isCancelled() {
        return cancelled;
    }

    void title(String value) {
        title = value;
    }

    void step(Step value) {
        progress = 0;
        step = value;
    }

    void progress(double value) {
        progress = Math.clamp(value, 0, 1);
    }

    void fail(String key) {
        problem = key;
        step(Step.FAILED);
    }

    void done(String file) {
        sound = file;
        step(Step.DONE);
    }
}

package dev.nullman.jukepad.download;

import java.util.List;

/** Downloads in every state, without the internet. */
public final class FakeDownloads {

    private FakeDownloads() {
    }

    public static void fill(List<Download> list) {
        Download loading = new Download(new Request.Search(""), "Tarkan - Şımarık (Official Video) çok uzun bir başlık ki satıra asla sığmasın diye uzatıldı da uzatıldı");
        loading.step(Download.Step.LOADING);
        loading.progress(0.62);
        Download waiting = new Download(new Request.Search(""), "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC");
        Download failed = new Download(new Request.Search(""), "https://www.youtube.com/watch?v=xxxxxxxxxxx");
        failed.fail("jukepad.problem.long");
        Download done = new Download(new Request.Search(""), "Me at the zoo");
        done.done("Bruh.wav");
        Download searching = new Download(new Request.Search(""), "tarkan şımarık");
        searching.step(Download.Step.SEARCHING);
        list.addAll(List.of(waiting, searching, loading, failed, done));
    }
}

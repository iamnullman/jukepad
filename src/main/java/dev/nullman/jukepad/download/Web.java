package dev.nullman.jukepad.download;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;

final class Web {

    private Web() {
    }

    interface Reader<T> {
        T read(InputStream in, long length) throws IOException;
    }

    static <T> T get(String url, Reader<T> reader) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(20_000);
        connection.setRequestProperty("User-Agent", "Mozilla/5.0");
        try {
            int status = connection.getResponseCode();
            if (status != 200) {
                throw new IOException("Status " + status + " from " + connection.getURL().getHost());
            }
            try (InputStream in = connection.getInputStream()) {
                return reader.read(in, connection.getContentLengthLong());
            }
        } finally {
            connection.disconnect();
        }
    }
}

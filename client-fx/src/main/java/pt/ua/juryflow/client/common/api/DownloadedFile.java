package pt.ua.juryflow.client.common.api;

/** A file fetched from the server; the name comes from Content-Disposition when present. */
public record DownloadedFile(String fileName, String contentType, byte[] content) {

    public long size() {
        return content.length;
    }
}

package pt.ua.juryflow.deliverable;

public record FileDownload(String fileName, String contentType, byte[] content) {
}

package pt.ua.juryflow.deliverable;

/** A file as received from the client, independent of the web layer. */
public record UploadedFile(String name, byte[] content) {
}

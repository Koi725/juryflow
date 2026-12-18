package pt.ua.juryflow.client.common.ui;

/** The banner styles of a screen message. */
public enum MessageKind {
    INFO,
    SUCCESS,
    WARNING,
    ERROR;

    String styleClass() {
        return "banner-" + name().toLowerCase();
    }
}

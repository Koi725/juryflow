package pt.ua.juryflow.client.common;

import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.common.ui.Navigator;

/** What a controller may use: the services, the session and the navigator. */
public record AppContext(AppServices services, Session session, Navigator navigator) {
}

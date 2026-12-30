package pt.ua.juryflow.client.common;

import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.common.ui.Navigator;

/**
 * What a controller may use: the services, the session and the navigator.
 *
 * @param target plain text for where the app is connected ("On this computer" or the address); null when unknown
 * @param changeConnection opens the connect view again; null when the app cannot do that (tests)
 */
public record AppContext(AppServices services, Session session, Navigator navigator, String target,
                         Runnable changeConnection) {

    public AppContext(AppServices services, Session session, Navigator navigator) {
        this(services, session, navigator, null, null);
    }
}

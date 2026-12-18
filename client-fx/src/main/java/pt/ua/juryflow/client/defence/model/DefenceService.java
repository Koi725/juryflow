package pt.ua.juryflow.client.defence.model;

import java.util.List;
import java.util.Optional;
import pt.ua.juryflow.client.common.api.ApiClient;

/** Defence scheduling and the session record. Blocking calls: run them in a background task. */
public class DefenceService {

    private final ApiClient api;

    public DefenceService(ApiClient api) {
        this.api = api;
    }

    /** Schedules the defence, or reschedules it when one exists (PUT). */
    public DefenceResponse schedule(long projectId, ScheduleDefenceRequest request) {
        return api.put("/api/projects/" + projectId + "/defence", request, DefenceResponse.class);
    }

    /** The defence of the project; empty when none is scheduled (204). */
    public Optional<DefenceResponse> get(long projectId) {
        return Optional.ofNullable(api.get("/api/projects/" + projectId + "/defence", DefenceResponse.class));
    }

    /** Every defence, by start. */
    public List<DefenceWithProjectResponse> all() {
        return api.getList("/api/defences", DefenceWithProjectResponse.class);
    }

    /** The defences where the caller sits on the jury. */
    public List<DefenceWithProjectResponse> jury() {
        return api.getList("/api/defences/jury", DefenceWithProjectResponse.class);
    }

    public SessionResponse session(long projectId) {
        return api.get("/api/projects/" + projectId + "/session", SessionResponse.class);
    }

    public SessionResponse saveSession(long projectId, SessionRequest request) {
        return api.put("/api/projects/" + projectId + "/session", request, SessionResponse.class);
    }

    /** Closes the session; the project becomes DEFENDED. */
    public SessionResponse closeSession(long projectId, SessionRequest request) {
        return api.post("/api/projects/" + projectId + "/session/close", request, SessionResponse.class);
    }
}

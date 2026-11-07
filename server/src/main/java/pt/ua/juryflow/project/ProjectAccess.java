package pt.ua.juryflow.project;

import java.util.Set;
import org.springframework.stereotype.Component;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.defence.DefenceRepository;

/** Loads projects and works out how the caller relates to them. */
@Component
public class ProjectAccess {

    private final ProjectRepository projectRepository;
    private final DefenceRepository defenceRepository;

    public ProjectAccess(ProjectRepository projectRepository, DefenceRepository defenceRepository) {
        this.projectRepository = projectRepository;
        this.defenceRepository = defenceRepository;
    }

    public Project load(Long projectId) {
        return projectRepository.findWithDetailsById(projectId)
                .orElseThrow(() -> new NotFoundException("Project not found"));
    }

    public ProjectRelations relationsOf(AuthenticatedUser caller, Project project) {
        Set<Long> jury = defenceRepository.findJuryMemberIds(project.getId());
        return new ProjectRelations(
                caller.isStudent(),
                caller.isProfessor(),
                caller.admin(),
                project.hasMember(caller.userId()),
                project.isSupervisedBy(caller.userId()),
                jury.contains(caller.userId()));
    }

    public static void require(boolean allowed, String message) {
        if (!allowed) {
            throw new ForbiddenException(message);
        }
    }
}

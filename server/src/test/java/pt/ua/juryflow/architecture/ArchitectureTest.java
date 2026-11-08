package pt.ua.juryflow.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

/** The layering rules of AGENTS.md, checked on the compiled classes of the server. */
@AnalyzeClasses(packages = "pt.ua.juryflow", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final DescribedPredicate<JavaClass> ENTITIES = DescribedPredicate.describe(
            "JPA entities", type -> type.isAnnotatedWith(Entity.class));

    @ArchTest
    static final ArchRule controllersNeverCallRepositories = noClasses()
            .that().areAnnotatedWith(RestController.class)
            .should().dependOnClassesThat().areAssignableTo(Repository.class)
            .because("controllers go through a service, which checks who may do what");

    @ArchTest
    static final ArchRule servicesDoNotDependOnControllers = noClasses()
            .that().areAnnotatedWith(Service.class)
            .should().dependOnClassesThat().areAnnotatedWith(RestController.class)
            .because("the dependency points from the web layer to the service layer, never back");

    @ArchTest
    static final ArchRule controllersDoNotExposeEntities = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
            .and().arePublic()
            .should(notUseEntitiesInSignature())
            .because("DTO records are the API boundary; entities are never serialized");

    @ArchTest
    static final ArchRule entitiesDoNotDependOnTheWebLayer = noClasses()
            .that(ENTITIES)
            .should().dependOnClassesThat().areAnnotatedWith(RestController.class)
            .because("persistence code knows nothing about HTTP");

    @ArchTest
    static final ArchRule entitiesDoNotDependOnDtos = noClasses()
            .that(ENTITIES)
            .should().dependOnClassesThat().resideInAPackage("..dto..")
            .because("entities are below the API boundary");

    @ArchTest
    static final ArchRule nothingDependsOnTheLeafFeatures = noClasses()
            .that().resideOutsideOfPackages("..demo..", "..importer..", "..minutes..")
            .should().dependOnClassesThat().resideInAnyPackage("..demo..", "..importer..", "..minutes..")
            .because("demo data, the Excel import and the minutes sit on top of the other features");

    /**
     * Feature packages (the first package under {@code pt.ua.juryflow}) are not free of cycles. The two groups below
     * are the whole of it (see docs/domain.md, "Architecture rules"); a package outside them, or a cycle that joins
     * the two groups, fails this test.
     */
    static final List<Set<String>> DOCUMENTED_CYCLE_GROUPS = List.of(
            Set.of("audit", "auth", "common", "user"),
            Set.of("criterion", "defence", "deliverable", "edition", "grading", "milestone", "project"));

    @ArchTest
    static void featurePackageCyclesStayInsideTheDocumentedGroups(JavaClasses classes) {
        Map<String, Set<String>> graph = new TreeMap<>();
        for (JavaClass type : classes) {
            String from = feature(type);
            if (from == null) {
                continue;
            }
            graph.computeIfAbsent(from, key -> new TreeSet<>());
            for (Dependency dependency : type.getDirectDependenciesFromSelf()) {
                String to = feature(dependency.getTargetClass());
                if (to != null && !to.equals(from)) {
                    graph.get(from).add(to);
                    graph.computeIfAbsent(to, key -> new TreeSet<>());
                }
            }
        }
        List<Set<String>> cycles = stronglyConnectedComponents(graph).stream().filter(c -> c.size() > 1).toList();
        for (Set<String> cycle : cycles) {
            assertThat(DOCUMENTED_CYCLE_GROUPS.stream().anyMatch(group -> group.containsAll(cycle)))
                    .as("the dependency cycle %s is not inside a documented group %s", cycle, DOCUMENTED_CYCLE_GROUPS)
                    .isTrue();
        }
    }

    private static String feature(JavaClass type) {
        String name = type.getPackageName();
        String prefix = "pt.ua.juryflow.";
        if (!name.startsWith(prefix)) {
            return null;
        }
        String rest = name.substring(prefix.length());
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    /** Tarjan's algorithm on a small graph. */
    private static List<Set<String>> stronglyConnectedComponents(Map<String, Set<String>> graph) {
        Map<String, Integer> index = new HashMap<>();
        Map<String, Integer> low = new HashMap<>();
        Deque<String> stack = new ArrayDeque<>();
        Set<String> onStack = new HashSet<>();
        List<Set<String>> result = new ArrayList<>();
        int[] counter = {0};
        for (String node : graph.keySet()) {
            if (!index.containsKey(node)) {
                visit(node, graph, index, low, stack, onStack, result, counter);
            }
        }
        return result;
    }

    private static void visit(String node, Map<String, Set<String>> graph, Map<String, Integer> index,
            Map<String, Integer> low, Deque<String> stack, Set<String> onStack, List<Set<String>> result, int[] counter) {
        index.put(node, counter[0]);
        low.put(node, counter[0]);
        counter[0]++;
        stack.push(node);
        onStack.add(node);
        for (String next : graph.get(node)) {
            if (!index.containsKey(next)) {
                visit(next, graph, index, low, stack, onStack, result, counter);
                low.put(node, Math.min(low.get(node), low.get(next)));
            } else if (onStack.contains(next)) {
                low.put(node, Math.min(low.get(node), index.get(next)));
            }
        }
        if (low.get(node).equals(index.get(node))) {
            Set<String> component = new TreeSet<>();
            String member;
            do {
                member = stack.pop();
                onStack.remove(member);
                component.add(member);
            } while (!member.equals(node));
            result.add(component);
        }
    }

    /** Return type, generic arguments and parameters of a controller method must not be entities. */
    private static ArchCondition<JavaMethod> notUseEntitiesInSignature() {
        return new ArchCondition<>("not return or accept JPA entities") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                method.getReturnType().getAllInvolvedRawTypes().stream().filter(ENTITIES).forEach(entity ->
                        events.add(SimpleConditionEvent.violated(method,
                                method.getFullName() + " returns the entity " + entity.getName())));
                method.getParameterTypes().stream().flatMap(type -> type.getAllInvolvedRawTypes().stream())
                        .filter(ENTITIES).forEach(entity ->
                                events.add(SimpleConditionEvent.violated(method,
                                        method.getFullName() + " accepts the entity " + entity.getName())));
            }
        };
    }
}

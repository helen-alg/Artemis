package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * All check classes by simple name, as referenced by {@code checkClass} in the Artemis binding.
 * This map is the manual PIM-to-PSM transformation of the expectations in code.
 */
public final class CheckRegistry {

    private static final Map<String, Check<?>> CHECKS = List.<Check<?>>of(new ImageAltTextCheck(), new GenericLinkTextCheck(), new DiagramTextAlternativeCheck(),
            new ProblemStatementLanguageCheck(), new DiagramTextContrastCheck()).stream()
            .collect(Collectors.toUnmodifiableMap(check -> check.getClass().getSimpleName(), Function.identity()));

    private CheckRegistry() {
    }

    /**
     * @param name simple class name as in the binding, e.g. {@code ImageAltTextCheck}
     * @return the check, or empty if there is none with that name
     */
    public static Optional<Check<?>> find(String name) {
        return Optional.ofNullable(CHECKS.get(name));
    }
}

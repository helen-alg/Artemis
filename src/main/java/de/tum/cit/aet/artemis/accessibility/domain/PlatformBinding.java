package de.tum.cit.aet.artemis.accessibility.domain;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Mapping of the rule catalog onto one platform (PSM)
 * Reflects {@code accessibility/binding-artemis.json}
 */
public record PlatformBinding(String platform, String format, Map<String, ContentTypeBinding> contentTypes, Map<String, ExpectationBinding> expectations) {

    /** Where a PIM content type comes from on this platform and which attributes the format provides. */
    public record ContentTypeBinding(String source, Map<String, String> attributes) {
    }

    /** Substitute action offered when authors cannot fix a violation on this platform. */
    public record Substitute(RuleCatalog.RemediationType type, RuleCatalog.LocalizedText description) {
    }

    /**
     * Platform-specific part of one expectation.
     * {@code authorCanFix = false} marks a platform limitation (category G); {@code reason} is then shown to authors.
     */
    public record ExpectationBinding(@Nullable String checkClass, Boolean authorCanFix, @Nullable List<String> assumptions, @Nullable String reason,
            @Nullable Substitute substitute, @Nullable String scope, @Nullable List<String> backgrounds) {
    }
}

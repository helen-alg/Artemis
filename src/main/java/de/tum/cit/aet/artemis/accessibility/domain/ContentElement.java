package de.tum.cit.aet.artemis.accessibility.domain;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Element of the platform-independent content model (PIM). The simple names of the records are the content types that rules refer to
 * with {@code target} in the rule catalog
 * Just the elements, that are needed right now
 */
public sealed interface ContentElement permits ContentElement.Image, ContentElement.Link, ContentElement.Diagram, ContentElement.ProblemStatement {

    /**
     * @return where the element is in the source text (trace link, A3)
     */
    SourcePosition position();

    /**
     * @return the content type as named in {@code target} of the rule catalog
     */
    default String type() {
        return getClass().getSimpleName();
    }

    /**
     * Position in the source text
     * {@code start} and {@code end} are character offsets (end exclusive), {@code line} and {@code column} start at 1
     */
    record SourcePosition(int start, int end, int line, int column) {
    }

    /**
     * An image
     * {@code altText} is null if the format has no text alternative at all (e.g. an HTML image without alt attribute)
     */
    record Image(@Nullable String altText, @Nullable String fileName, boolean decorative, SourcePosition position) implements ContentElement {
    }

    record Link(String linkText, String href, SourcePosition position) implements ContentElement {
    }

    /**
     * A diagram. {@code textAlternative} is null if the format offers none
     * {@code source} is the diagram source
     * colours are derived from it by the platform binding.
     */
    record Diagram(@Nullable String textAlternative, String source, SourcePosition position) implements ContentElement {
    }

    /**
     * The whole problem statement
     * {@code elements} holds all other elements in source order
     */
    record ProblemStatement(@Nullable String language, String source, List<ContentElement> elements, SourcePosition position) implements ContentElement {

        /**
         * @param type the content type to filter by
         * @param <T>  the content type
         * @return all elements of that type in source order
         */
        public <T extends ContentElement> List<T> elementsOf(Class<T> type) {
            return elements.stream().filter(type::isInstance).map(type::cast).toList();
        }
    }
}

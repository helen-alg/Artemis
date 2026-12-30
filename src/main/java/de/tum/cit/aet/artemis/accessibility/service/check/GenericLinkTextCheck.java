package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Link;
import de.tum.cit.aet.artemis.accessibility.dto.TextEditDTO;

/**
 * R2.a: {@code not isGenericLinkText(self.linkText) and self.linkText <> self.href}
 */
public class GenericLinkTextCheck implements Check<Link> {

    // isGenericLinkText(s) from the rule catalog: own heuristic (assumption of R2), German and English
    private static final Set<String> GENERIC = Set.of("hier", "hier klicken", "klick hier", "klicken sie hier", "link", "dieser link", "mehr", "mehr erfahren", "weiter",
            "weiterlesen", "details", "info", "here", "click here", "this", "this link", "more", "read more", "learn more", "see here");

    private static final Pattern URL = Pattern.compile("(?i)(https?://|www\\.)\\S+");

    @Override
    public Class<Link> target() {
        return Link.class;
    }

    @Override
    public CheckResult check(Link link) {
        String text = link.linkText().trim();
        if (text.equals(link.href().trim()) || URL.matcher(text).matches()) {
            return CheckResult.fail("url");
        }
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+", " ").trim();
        if (normalized.isEmpty() || GENERIC.contains(normalized)) {
            return CheckResult.fail("generic");
        }
        return CheckResult.pass();
    }

    /** Replaces the link text by the author's input; a bare URL or autolink becomes a Markdown link with that text. */
    @Override
    public Repair repair(Link link, CheckResult result, String source) {
        int start = link.position().start();
        int end = link.position().end();
        if (source.startsWith("[", start)) {
            int textEnd = source.indexOf("](", start + 1);
            if (textEnd > 0 && textEnd < end) {
                return Repair.withInput(new TextEditDTO(start + 1, textEnd, TextEditDTO.INPUT));
            }
        }
        return Repair.withInput(new TextEditDTO(start, end, "[" + TextEditDTO.INPUT + "](" + link.href() + ")"));
    }
}

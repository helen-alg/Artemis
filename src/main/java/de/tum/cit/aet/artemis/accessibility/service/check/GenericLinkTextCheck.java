package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Link;

/**
 * R2.a: {@code not isGenericLinkText(self.linkText) and self.linkText <> self.href}
 * <p>
 * No repair on purpose: a violation is only a suspicion (semi-automatic), since WCAG 2.4.4 allows the link purpose to follow from the
 * surrounding text. The remediation stays guidance, the author decides whether to change anything.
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
}

package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.regex.Pattern;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Image;

/**
 * R1.a: {@code self.decorative or (self.altText <> null and self.altText.trim() <> '' and not isFileName(self.altText))}
 */
public class ImageAltTextCheck implements Check<Image> {

    // isFileName(s) from the rule catalog
    private static final Pattern FILE_NAME = Pattern.compile("(?i)\\S+\\.(png|jpe?g|gif|svg|webp)");

    @Override
    public Class<Image> target() {
        return Image.class;
    }

    @Override
    public CheckResult check(Image image) {
        if (image.decorative()) {
            return CheckResult.pass();
        }
        String altText = image.altText();
        if (altText == null) {
            return CheckResult.fail("missing");
        }
        if (altText.isBlank()) {
            return CheckResult.fail("empty");
        }
        if (FILE_NAME.matcher(altText.trim()).matches()) {
            return CheckResult.fail("fileName");
        }
        return CheckResult.pass();
    }
}

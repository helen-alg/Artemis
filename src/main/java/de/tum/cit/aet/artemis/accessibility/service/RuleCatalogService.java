package de.tum.cit.aet.artemis.accessibility.service;

import static de.tum.cit.aet.artemis.core.config.Constants.PROFILE_CORE;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding;
import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding.ExpectationBinding;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog;

/**
 * Loads the accessibility rule catalog (PIM) and its Artemis binding (PSM) from the classpath and checks that both are well-formed.
 */
@Profile(PROFILE_CORE)
@Lazy
@Service
public class RuleCatalogService {

    static final String CATALOG_PATH = "accessibility/rule-catalog.json";

    static final String BINDING_PATH = "accessibility/binding-artemis.json";

    // Strict on purpose: a typo in the catalog must fail instead of silently becoming null.
    private static final JsonMapper MAPPER = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    private final RuleCatalog catalog;

    private final PlatformBinding binding;

    /**
     * Reads catalog and binding and fails fast if they are not well-formed.
     */
    public RuleCatalogService() {
        this.catalog = read(CATALOG_PATH, RuleCatalog.class);
        this.binding = read(BINDING_PATH, PlatformBinding.class);
        List<String> violations = CatalogWellFormedness.check(catalog, binding);
        if (!violations.isEmpty()) {
            throw new IllegalStateException("Accessibility rule catalog is not well-formed:\n- " + String.join("\n- ", violations));
        }
    }

    private static <T> T read(String path, Class<T> type) {
        try (InputStream input = new ClassPathResource(path).getInputStream()) {
            return MAPPER.readValue(input, type);
        }
        catch (IOException e) {
            throw new UncheckedIOException("Could not read " + path, e);
        }
    }

    public RuleCatalog getCatalog() {
        return catalog;
    }

    public PlatformBinding getBinding() {
        return binding;
    }

    /**
     * @param expectationId id of an expectation, e.g. {@code R1.a}
     * @return the platform-specific part of that expectation, if the binding contains it
     */
    public Optional<ExpectationBinding> getExpectationBinding(String expectationId) {
        return Optional.ofNullable(binding.expectations().get(expectationId));
    }
}

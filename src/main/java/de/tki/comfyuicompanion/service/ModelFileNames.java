package de.tki.comfyuicompanion.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Matches a workflow model name to the file ComfyUI actually has.
 */
public final class ModelFileNames {

    private ModelFileNames() {
    }

    /**
     * Returns the only installed name that contains every token of the request
     * and at most one extra token, such as {@code turbo}. Empty when none or several match.
     *
     * @param requested the name in the workflow
     * @param options   names ComfyUI listed
     * @return the unique near match, or an empty string
     */
    public static String uniqueNearMatch(String requested, Iterable<String> options) {
        Set<String> wanted = tokens(fileName(requested));
        if (wanted.size() < 3 || options == null) {
            return "";
        }
        List<String> hits = new ArrayList<>();
        for (String option : options) {
            if (option == null || option.isBlank()) {
                continue;
            }
            Set<String> have = tokens(fileName(option));
            if (have.containsAll(wanted) && have.size() <= wanted.size() + 1) {
                hits.add(option);
            }
        }
        return hits.size() == 1 ? hits.get(0) : "";
    }

    private static String fileName(String value) {
        String clean = value == null ? "" : value.replace('\\', '/').trim().toLowerCase(Locale.ROOT);
        int slash = clean.lastIndexOf('/');
        return slash >= 0 ? clean.substring(slash + 1) : clean;
    }

    private static Set<String> tokens(String fileName) {
        String stem = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        Set<String> tokens = new LinkedHashSet<>();
        for (String part : stem.split("[^a-z0-9]+")) {
            if (!part.isBlank()) {
                tokens.add(part);
            }
        }
        return tokens;
    }
}

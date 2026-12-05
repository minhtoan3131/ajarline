package vn.io.ajarline.administration.api;

import java.util.LinkedHashSet;
import java.util.Set;
import vn.io.ajarline.media.contract.MediaLicense;
import vn.io.ajarline.media.contract.MediaListQuery;
import vn.io.ajarline.platform.web.ApiQueryException;
import vn.io.ajarline.platform.web.PageQuery;

/**
 * Holds the checked query of the Admin media list.
 *
 * <p>{@code licenses} is a comma-separated list of upper case license names with no repeats.
 * {@code q} is trimmed and has 1 to 300 characters when it is given. {@code page} and
 * {@code pageSize} follow {@link PageQuery}, with 24 as the default size and 100 as the largest.</p>
 */
record MediaListParams(Set<MediaLicense> licenses, String q, int page, int pageSize) {
    static final int DEFAULT_PAGE_SIZE = 24;
    static final int MAX_PAGE_SIZE = 100;

    private static final int MAX_Q_LENGTH = 300;
    private static final String TITLE = "Admin media query is invalid";

    MediaListParams {
        licenses = Set.copyOf(licenses);
    }

    /**
     * Checks the raw values in the order licenses, q, page, pageSize.
     *
     * @throws ApiQueryException when a value has the wrong shape
     */
    static MediaListParams parse(String licenses, String q, String page, String pageSize) {
        Set<MediaLicense> parsedLicenses = parseLicenses(licenses);
        String text = parseText(q);
        PageQuery paging = PageQuery.parse(page, pageSize, MAX_PAGE_SIZE, DEFAULT_PAGE_SIZE);
        return new MediaListParams(parsedLicenses, text, paging.page(), paging.size());
    }

    MediaListQuery toQuery() {
        return new MediaListQuery(licenses, q, page, pageSize);
    }

    private static Set<MediaLicense> parseLicenses(String raw) {
        if (raw == null) {
            return Set.of();
        }
        Set<MediaLicense> licenses = new LinkedHashSet<>();
        // The limit -1 keeps empty parts, so "OWN," is rejected.
        for (String part : raw.split(",", -1)) {
            MediaLicense license = MediaLicense.parse(part.strip()).orElseThrow(MediaListParams::invalidLicenses);
            if (!licenses.add(license)) {
                throw invalidLicenses();
            }
        }
        return licenses;
    }

    private static String parseText(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.strip();
        if (text.isEmpty() || text.codePointCount(0, text.length()) > MAX_Q_LENGTH) {
            throw new ApiQueryException(
                    "INVALID_REQUEST", TITLE, "q must have 1 to " + MAX_Q_LENGTH + " characters.");
        }
        return text;
    }

    private static ApiQueryException invalidLicenses() {
        return new ApiQueryException(
                "INVALID_REQUEST", TITLE, "licenses must be known license names without repeats.");
    }
}

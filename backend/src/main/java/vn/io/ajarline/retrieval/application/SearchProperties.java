package vn.io.ajarline.retrieval.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

/**
 * Settings of search. They may differ between environments.
 *
 * @param defaultPolicy the policy of a search that names no policy
 */
@ConfigurationProperties("ajarline.search")
public record SearchProperties(SearchPolicy defaultPolicy) {

    public SearchProperties {
        // No default in code: the environment must say which search it runs.
        // S0 is only for comparison, so no environment may choose it.
        if (defaultPolicy == null || defaultPolicy == SearchPolicy.S0) {
            throw new IllegalArgumentException(
                    "ajarline.search.default-policy must be S1, S2, S3, S4 or S5");
        }
    }
}

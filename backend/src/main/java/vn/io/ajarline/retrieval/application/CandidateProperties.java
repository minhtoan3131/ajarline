package vn.io.ajarline.retrieval.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Settings that only an evaluation run uses.
 *
 * @param candidateFile a file of config values to try; null when no file is given
 */
@ConfigurationProperties("ajarline.retrieval")
public record CandidateProperties(Path candidateFile) {
}

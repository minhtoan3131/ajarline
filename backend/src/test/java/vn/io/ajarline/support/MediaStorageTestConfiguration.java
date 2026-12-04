package vn.io.ajarline.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * Points the media store and the media temp folder of application tests to a folder that is
 * deleted when the test JVM ends.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MediaStorageTestConfiguration {

    private static final Path ROOT = createRoot();

    public static Path storageRoot() {
        return ROOT.resolve("store");
    }

    @Bean
    DynamicPropertyRegistrar mediaTestProperties() {
        return registry -> {
            registry.add("ajarline.media.storage-root", () -> storageRoot().toString());
            registry.add("ajarline.media.temp-dir", () -> ROOT.resolve("tmp").toString());
        };
    }

    private static Path createRoot() {
        try {
            Path root = Files.createTempDirectory("ajarline-media-test");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> deleteTree(root)));
            return root;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void deleteTree(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // A leftover folder in the system temp folder does no harm.
        }
    }
}

package vn.io.ajarline.media.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.application.GeneratedVariant;
import vn.io.ajarline.media.application.ImageHeader;
import vn.io.ajarline.media.application.MediaImageProcessor;
import vn.io.ajarline.media.application.MediaProperties;
import vn.io.ajarline.media.application.TempMediaFile;
import vn.io.ajarline.media.application.VariantPlan;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Reads and resizes images with the libvips command line tools.
 *
 * <p>A tool that cannot start, or that runs too long, is killed and reported as a processing
 * failure. A tool that runs but fails, or that warns "read gave", means the image is damaged.
 * libvips makes a partial file from a cut JPEG and still exits with 0, so the warning is checked.</p>
 */
@Component
public class VipsImageProcessor implements MediaImageProcessor {
    private static final Logger LOG = LoggerFactory.getLogger(VipsImageProcessor.class);
    private static final String DAMAGED_IMAGE_WARNING = "read gave";

    private final MediaProperties properties;

    public VipsImageProcessor(MediaProperties properties) {
        this.properties = properties;
    }

    @Override
    public ImageHeader readHeader(Path file) {
        int width = headerNumber(file, "width")
                .orElseThrow(() -> unreadable("The image header cannot be read."));
        int height = headerNumber(file, "height")
                .orElseThrow(() -> unreadable("The image header cannot be read."));
        // Many files have no orientation. The header then has no valid number and we use 1.
        int orientation = headerNumber(file, "orientation").orElse(1);
        return new ImageHeader(width, height, orientation);
    }

    @Override
    public List<GeneratedVariant> generateVariants(TempMediaFile source, VariantPlan plan) {
        List<GeneratedVariant> variants = new ArrayList<>();
        for (int width : plan.widths()) {
            Path output = source.sibling("w" + width + ".webp");
            ToolResult result = run(List.of(
                    properties.vipsthumbnailCommand(),
                    source.path().toString(),
                    "--size", width + "x",
                    "--rotate",
                    "--export-profile", "srgb",
                    "-o", output + "[Q=" + plan.quality() + ",strip]"));
            if (result.exitCode() != 0 || result.errorText().contains(DAMAGED_IMAGE_WARNING)) {
                LOG.warn("The image cannot be resized (exit {}): {}", result.exitCode(), result.errorText());
                throw unreadable("The image is damaged.");
            }
            if (Files.notExists(output)) {
                throw new MediaOperationException(
                        MediaFailureCode.IMAGE_PROCESSING_FAILED, "The image tool made no file.");
            }
            variants.add(new GeneratedVariant(width, output));
        }
        return variants;
    }

    private Optional<Integer> headerNumber(Path file, String field) {
        ToolResult result = run(List.of(properties.vipsheaderCommand(), "-f", field, file.toString()));
        if (result.exitCode() != 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(Integer.parseInt(result.outputText().strip()));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    private ToolResult run(List<String> command) {
        ProcessBuilder builder = new ProcessBuilder(command);
        // One thread keeps the peak memory low (about 120 MB for a 40 megapixel JPEG).
        builder.environment().put("VIPS_CONCURRENCY", "1");
        Process process;
        try {
            process = builder.start();
            process.getOutputStream().close();
        } catch (IOException exception) {
            throw new MediaOperationException(
                    MediaFailureCode.IMAGE_PROCESSING_FAILED, "The image tool cannot start.", exception);
        }

        CompletableFuture<String> output = readAsync(process.getInputStream());
        CompletableFuture<String> errors = readAsync(process.getErrorStream());
        try {
            long timeout = properties.processingTimeout().toMillis();
            if (!process.waitFor(timeout, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new MediaOperationException(
                        MediaFailureCode.IMAGE_PROCESSING_FAILED, "The image tool ran too long and was stopped.");
            }
            return new ToolResult(process.exitValue(), output.get(5, TimeUnit.SECONDS), errors.get(5, TimeUnit.SECONDS));
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new MediaOperationException(
                    MediaFailureCode.IMAGE_PROCESSING_FAILED, "The image tool was interrupted.", exception);
        } catch (ExecutionException | TimeoutException exception) {
            process.destroyForcibly();
            throw new MediaOperationException(
                    MediaFailureCode.IMAGE_PROCESSING_FAILED, "The output of the image tool cannot be read.", exception);
        }
    }

    private CompletableFuture<String> readAsync(InputStream stream) {
        CompletableFuture<String> future = new CompletableFuture<>();
        Thread.startVirtualThread(() -> {
            try (stream) {
                future.complete(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException exception) {
                future.completeExceptionally(exception);
            }
        });
        return future;
    }

    private MediaOperationException unreadable(String message) {
        return new MediaOperationException(MediaFailureCode.IMAGE_UNREADABLE, message);
    }

    private record ToolResult(int exitCode, String outputText, String errorText) {
    }
}

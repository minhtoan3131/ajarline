package vn.io.ajarline.support;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Stops a test class with a clear message when libvips is not installed.
 * A skipped test would look green and hide the broken promises it guards.
 */
public final class LibvipsRequirement {

    private LibvipsRequirement() {
    }

    public static void check() {
        for (String tool : new String[]{"vipsthumbnail", "vipsheader", "vips"}) {
            try {
                Process process = new ProcessBuilder(tool, "--version").redirectErrorStream(true).start();
                process.getInputStream().readAllBytes();
                if (!process.waitFor(10, TimeUnit.SECONDS) || process.exitValue() != 0) {
                    fail("The command " + tool + " did not work. Install libvips: brew install vips");
                }
            } catch (IOException exception) {
                fail("The command " + tool + " was not found. Install libvips: brew install vips");
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                fail("Interrupted while checking libvips.");
            }
        }
    }
}

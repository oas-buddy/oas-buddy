package no.maddin.oasbuddy.desktop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locates packaging input in the source tree.
 *
 * <p>Desktop entries and maintainer scripts are handed to jpackage and makepkg as files, not
 * packaged as classpath resources, so a test that checks them has to read them from the source
 * tree. Surefire runs with the module directory as the working directory; an IDE may use the
 * repository root instead, so both are tried before giving up.
 */
final class PackagingFiles {

    private PackagingFiles() {
    }

    static Path inSourceTree(String relativePath) {
        Path fromModule = Path.of(relativePath);
        Path candidate = Files.exists(fromModule) ? fromModule : Path.of("oas-buddy-desktop", relativePath);
        assertTrue(Files.exists(candidate), "cannot find " + relativePath + " from " + Path.of("").toAbsolutePath());
        return candidate;
    }

    static String read(String relativePath) throws IOException {
        return Files.readString(inSourceTree(relativePath));
    }
}

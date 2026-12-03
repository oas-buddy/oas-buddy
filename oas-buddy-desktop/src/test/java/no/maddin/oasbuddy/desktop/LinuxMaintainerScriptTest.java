package no.maddin.oasbuddy.desktop;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the two DEB maintainer scripts the project vendors from jpackage's own templates.
 *
 * <p>They exist for one reason: jpackage's generated scripts register the application menu entry
 * with {@code xdg-desktop-menu}, which exits 3 when the system has no writable menu directory, and
 * under {@code set -e} that aborts {@code dpkg}'s configure step. A machine with no desktop stack
 * installed — a container, a headless server, a stock Windows Subsystem for Linux distribution —
 * has no {@code /usr/share/applications} at all, so the package failed to install there (#118).
 *
 * <p>The scripts keep jpackage's substitution points, because the commands themselves are still
 * generated: the vendored copies own only the shell around them. Dropping one of those points
 * while tidying a script is the silent failure worth a test — the package would still build and
 * install, and only the menu entry would quietly stop appearing.
 */
class LinuxMaintainerScriptTest {

    private static final String POSTINST = "src/main/jpackage/linux/postinst";
    private static final String PRERM = "src/main/jpackage/linux/prerm";

    /** jpackage's placeholders are upper case with underscores; nothing else in the scripts is. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\b[A-Z][A-Z_]{4,}\\b");

    @Test
    void thePostinstKeepsEveryPlaceholderItInheritedFromTheTemplate() throws IOException {
        assertEquals(
                Set.of("APPLICATION_PACKAGE",
                        "LAUNCHER_AS_SERVICE_SCRIPTS",
                        "DESKTOP_COMMANDS_INSTALL",
                        "LAUNCHER_AS_SERVICE_COMMANDS_INSTALL"),
                placeholdersIn(POSTINST));
    }

    @Test
    void thePrermKeepsEveryPlaceholderItInheritedFromTheTemplate() throws IOException {
        assertEquals(
                Set.of("APPLICATION_PACKAGE",
                        "COMMON_SCRIPTS",
                        "DESKTOP_SCRIPTS",
                        "LAUNCHER_AS_SERVICE_SCRIPTS",
                        "DESKTOP_COMMANDS_UNINSTALL",
                        "LAUNCHER_AS_SERVICE_COMMANDS_UNINSTALL"),
                placeholdersIn(PRERM));
    }

    /**
     * The fix itself: the directory xdg-utils tests for has to exist before the entry is
     * registered, or the registration fails exactly as it did in #118.
     */
    @Test
    void theMenuDirectoryIsCreatedBeforeTheEntryIsRegistered() throws IOException {
        String script = PackagingFiles.read(POSTINST);

        int created = script.indexOf("mkdir -p /usr/share/applications");
        int registered = script.indexOf("DESKTOP_COMMANDS_INSTALL");

        assertTrue(created >= 0, "the postinst no longer creates the system menu directory");
        assertTrue(created < registered,
                "the system menu directory has to be created before the entry is registered");
    }

    private static Set<String> placeholdersIn(String relativePath) throws IOException {
        Matcher matcher = PLACEHOLDER.matcher(PackagingFiles.read(relativePath));
        Set<String> found = new LinkedHashSet<>();
        while (matcher.find()) {
            found.add(matcher.group());
        }
        return found;
    }
}

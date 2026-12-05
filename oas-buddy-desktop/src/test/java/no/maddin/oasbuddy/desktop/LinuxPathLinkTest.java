package no.maddin.oasbuddy.desktop;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The DEB and RPM put the launcher on {@code PATH} as {@code /usr/bin/oas-buddy} (#121), each its
 * own way: the RPM spec makes the link in the build root, so rpm owns it; the DEB's maintainer
 * scripts create and remove it, since jpackage gives a DEB no hook into its file list.
 *
 * <p>Both spell out the launcher's installed path, which follows from the Linux app name in the
 * POM ({@code oas-buddy}, installed under {@code /opt}). A link to a path that is not there is a
 * dangling command that still packages and installs cleanly, so the three files are checked to
 * agree with each other and with that path.
 */
class LinuxPathLinkTest {

    private static final String LINK = "/usr/bin/oas-buddy";
    private static final String LAUNCHER = "/opt/oas-buddy/bin/oas-buddy";

    @Test
    void theDebCreatesTheLinkAndRemovesItAgain() throws IOException {
        String postinst = PackagingFiles.read("src/main/jpackage/linux/postinst");
        String prerm = PackagingFiles.read("src/main/jpackage/linux/prerm");

        assertAll(
                () -> assertTrue(postinst.contains("ln -sfn " + LAUNCHER + " " + LINK),
                        "the postinst no longer links the launcher onto PATH"),
                () -> assertTrue(prerm.contains("rm -f " + LINK),
                        "the prerm no longer removes the link"));
    }

    /**
     * Someone else's file at that path is left alone, and only our own link is removed — a
     * package's scripts must not delete what the package did not create.
     */
    @Test
    void theDebOnlyTouchesALinkThatIsItsOwn() throws IOException {
        String postinst = PackagingFiles.read("src/main/jpackage/linux/postinst");
        String prerm = PackagingFiles.read("src/main/jpackage/linux/prerm");
        String ownLink = "\"$(readlink " + LINK + ")\" = " + LAUNCHER;

        assertAll(
                () -> assertTrue(postinst.contains(ownLink), "the postinst would overwrite a foreign " + LINK),
                () -> assertTrue(prerm.contains(ownLink), "the prerm would remove a foreign " + LINK),
                () -> assertTrue(prerm.contains("[ \"$1\" != upgrade ]"),
                        "the prerm would remove the command for the length of an upgrade"));
    }

    @Test
    void theRpmOwnsTheLinkThroughItsBuildRoot() throws IOException {
        String spec = PackagingFiles.read("src/main/jpackage/linux/oas-buddy.spec");

        int copied = spec.indexOf("cp -r %{_sourcedir}APPLICATION_DIRECTORY/*");
        int linked = spec.indexOf("ln -s APPLICATION_DIRECTORY/bin/oas-buddy %{buildroot}" + LINK);
        int listed = spec.indexOf("find . -not -type d");

        assertAll(
                () -> assertTrue(linked >= 0, "the spec no longer links the launcher onto PATH"),
                // Without this the package claims /usr/bin itself, and Fedora refuses it.
                () -> assertTrue(spec.contains("{ rpm -q --quiet filesystem && rpm -ql filesystem"
                                + " || echo %{default_filesystem} | tr ' ' '\\n'; }"),
                        "the fallback list of system directories has to be one per line, and clean"),
                () -> assertTrue(copied < linked && linked < listed,
                        "the link has to be in the build root before the file list is derived from it"));
    }
}

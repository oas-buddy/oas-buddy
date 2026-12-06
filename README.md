# OAS Buddy

<img src="docs/branding/oas-buddy-icon.svg" width="88" align="left" alt="">

[![CI](https://github.com/oas-buddy/oas-buddy/actions/workflows/ci.yml/badge.svg)](https://github.com/oas-buddy/oas-buddy/actions/workflows/ci.yml)

A desktop editor for OpenAPI Specification (OAS) documents.

See [CLAUDE.md](CLAUDE.md) for the full project vision, MVP scope, and architecture decisions.

## Project Metrics

[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=oas-buddy_oas-buddy&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=oas-buddy_oas-buddy)

[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=oas-buddy_oas-buddy&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=oas-buddy_oas-buddy)

[![Reliability Rating](https://sonarcloud.io/api/project_badges/measure?project=oas-buddy_oas-buddy&metric=reliability_rating)](https://sonarcloud.io/summary/new_code?id=oas-buddy_oas-buddy)

[![Security issues](https://sonarcloud.io/api/project_badges/measure?project=oas-buddy_oas-buddy&metric=software_quality_security_issues)](https://sonarcloud.io/summary/new_code?id=oas-buddy_oas-buddy)

## Supported versions

OAS Buddy edits and validates OpenAPI 3.0, 3.1 and 3.2. **Document → Convert to** converts
between them. Anything the target version cannot express is kept as an `x-oasbuddy-*`
extension rather than dropped, and converting back restores it.

The editor does not yet have forms for these OpenAPI 3.2 features:

- a media type's encodings: `itemEncoding` and `prefixEncoding`, and the `encoding` they build on
  ([#141](https://github.com/oas-buddy/oas-buddy/issues/141))
- a schema's `discriminator.defaultMapping`, and the `discriminator` it belongs to
  ([#142](https://github.com/oas-buddy/oas-buddy/issues/142))
- a schema's `xml.nodeType`, and the `xml` it belongs to
  ([#143](https://github.com/oas-buddy/oas-buddy/issues/143))
- security requirements that name a scheme by URI instead of by name
  ([#144](https://github.com/oas-buddy/oas-buddy/issues/144))

A document that uses them still opens, validates and saves with them unchanged. You just
cannot edit them in a form yet.

## Swagger 2.0

OAS Buddy 3.0 and later no longer read Swagger 2.0 documents. They edit and validate
OpenAPI 3.0, 3.1 and 3.2 only.

If you still have Swagger 2.0 contracts, convert them **before** you upgrade:

1. Install the latest OAS Buddy 2.x release from the
   [releases page](https://github.com/oas-buddy/oas-buddy/releases).
2. Open each Swagger 2.0 file and choose **Document → Convert to → OpenAPI 3.0**
   (or **OpenAPI 3.1**).
3. Read the list of conversion notes. Anything the target version cannot express is
   kept as an `x-oasbuddy-*` extension rather than dropped.
4. Save the result. Save As suggests a new name (`legacy.yaml` → `legacy-3.0.yaml`),
   so your original file stays as it was.
5. Then upgrade to OAS Buddy 3.x and keep working on the converted file.

## Modules

- `oas-buddy-core` — document model, file I/O, and validation. No UI dependencies.
- `oas-buddy-desktop` — JavaFX desktop application.

## Requirements

- Java 25 and Maven, pinned via [mise](https://mise.jdx.dev/) (`mise install`).

## Build and run

```
mvn test                        # run all tests
cd oas-buddy-desktop
mvn javafx:run                  # run the desktop app
```

The `javafx:run` plugin prefix only resolves correctly when Maven is invoked from inside
`oas-buddy-desktop` itself; running it from the repo root via `-pl oas-buddy-desktop -am` fails
with "No plugin found for prefix 'javafx'".

**Running from an IDE:** run `no.maddin.oasbuddy.desktop.Launcher`, not `MainApp`, as the main
class. `MainApp` extends `javafx.application.Application` directly, and the JVM refuses to launch
a main class that does that from a plain classpath (no module-path) — even with the JavaFX jars
present — failing with "JavaFX runtime components are missing". `Launcher` is a plain class that
delegates to `MainApp`, which sidesteps that check.

## Packaging a native installer

```
cd oas-buddy-desktop
mvn -Djpackage package     # builds the installer(s) for whichever OS you're on
```

Produces, in `oas-buddy-desktop/target/dist/`:

| OS | Output |
|---|---|
| Linux | `.deb`, `.rpm`, and a portable app-image (own JVM, no installer) |
| macOS | `.pkg` |
| Windows | `.exe` |

The Linux app-image is for direct download/manual install, and what the Arch package is built
from (see below). The `package.yml` workflow tars it as `oas-buddy-linux-x86_64.tar.gz`.

Each installer bundles its own JVM, so the target machine doesn't need Java installed. This is
opt-in (`-Djpackage`) and only activates for the OS you're actually running on, so a plain
`mvn package` is unaffected.

### Debian and Ubuntu (apt)

Add the OAS Buddy apt repository once, and `apt upgrade` brings each new release:

```
sudo install -d -m 0755 /etc/apt/keyrings
curl -fsSL https://oas-buddy.github.io/oas-buddy/apt/oas-buddy.asc | sudo tee /etc/apt/keyrings/oas-buddy.asc >/dev/null
sudo tee /etc/apt/sources.list.d/oas-buddy.sources >/dev/null <<'EOF'
Types: deb
URIs: https://oas-buddy.github.io/oas-buddy/apt
Suites: stable
Components: main
Architectures: amd64
Signed-By: /etc/apt/keyrings/oas-buddy.asc
EOF
sudo apt update && sudo apt install oas-buddy
```

The repository is signed, and the key is trusted for this repository only (`Signed-By`), not for
every source apt uses. It carries the same `.deb` that is attached to each release, built on Ubuntu
24.04. Each release's `.deb` is installed and started on Ubuntu 24.04 LTS, Ubuntu 26.04 LTS and
Debian 13 before it ships (and the `.rpm` on Fedora). Downloading that `.deb` from the release and
running `sudo apt install ./oas-buddy_X.Y.Z_amd64.deb` still works too, without updates.

Up to and including v2.0.3, the packages did not declare the GTK and OpenGL libraries JavaFX needs.
On a desktop they are installed anyway; on a system without them (a server, a container, WSL) the
app installed but then stopped with `Unable to load glass GTK library`. Installing `libgtk-3-0t64
libgl1 libxxf86vm1` (or Fedora's `gtk3 libglvnd-glx libXxf86vm`) fixes an older version; later
releases pull them in themselves.

**On a machine with no desktop environment installed** — the Windows Subsystem for Linux, a
container, a headless server — releases up to and including v2.0.1 failed to install, with
`No writable system menu directory found` followed by `postinst maintainer script subprocess
returned error exit status 3`. The package registers its application menu entry with
`xdg-desktop-menu`, which gives up when there is no `/usr/share/applications` to write the entry
into. Later releases create that directory and carry on regardless.

If v2.0.1 is already installed and wedged, the fixed version cannot replace it on its own, because
dpkg runs the *old* package's removal script first and that one fails the same way. Create the
directory once, then upgrade:

```
sudo mkdir -p /usr/share/applications
sudo apt install --reinstall oas-buddy
```

### Arch Linux

On Arch and its derivatives (CachyOS, Manjaro, EndeavourOS, …) download the package attached to the
release, `oas-buddy-bin-X.Y.Z-1-x86_64.pkg.tar.zst`, and install the downloaded file:

```
curl -LO https://github.com/oas-buddy/oas-buddy/releases/download/vX.Y.Z/oas-buddy-bin-X.Y.Z-1-x86_64.pkg.tar.zst
sudo pacman -U ./oas-buddy-bin-X.Y.Z-1-x86_64.pkg.tar.zst
```

Download it first rather than handing pacman the URL: the package is not signed, and by default
pacman insists on a signature for a package it fetches itself (`RemoteFileSigLevel` falls back to
`SigLevel = Required`), failing with a 404 for the `.sig` file. A package file already on disk falls
under `LocalFileSigLevel = Optional` and installs unsigned, just like a package built from the AUR.

pacman does not update a package installed this way; install the next release the same way. The
package will also be published to the AUR as `oas-buddy-bin` (`yay -S oas-buddy-bin`), which does
update — it is not there yet, because AUR account registration is closed for the moment.

It repackages the release's app-image (own JVM, no Java dependency) into `/opt/oas-buddy`, adds the
application menu entry and icon, and puts `oas-buddy` on `PATH` as `/usr/bin/oas-buddy`. The
`PKGBUILD` lives in `oas-buddy-desktop/src/main/aur/`; the `package.yml` workflow builds the package
on every release and publishes the `PKGBUILD` to the AUR once that is set up. To build it by hand,
set `pkgver` in a copy of that directory to a released version, then:

```
updpkgsums && makepkg -si
```

### Running it from a terminal on Linux

The `.deb`, the `.rpm` and the Arch package install to `/opt/oas-buddy` and put the launcher on
`PATH` as `/usr/bin/oas-buddy`, so `oas-buddy` starts it (from v2.1.0 for the `.deb` and `.rpm`).
The `.deb` leaves an existing `/usr/bin/oas-buddy` that is not its own link alone and says so;
`/opt/oas-buddy/bin/oas-buddy` always works.

The portable app-image has no installer to do this, so link it yourself, pointed at wherever you
unpacked it:

```
sudo ln -s /path/to/oas-buddy/bin/oas-buddy /usr/local/bin/oas-buddy
```

`/usr/local/bin` is the FHS location for software the local admin installs, and it comes before
`/usr/bin` on a default `PATH`. A link made there by hand for an older `.deb` or `.rpm` can stay
or go; it points at the same launcher.

Requires the OS-native packaging tool to be installed: `dpkg-deb`/`rpmbuild` on Linux, Xcode
command line tools on macOS, or the [WiX Toolset](https://wixtoolset.org/) on Windows — all
preinstalled on GitHub's hosted runners except `rpmbuild`. The `.github/workflows/package.yml`
workflow builds all four installers across an OS matrix; trigger it manually or by pushing a `v*`
tag.

## Releasing

Versions are CI-friendly (`${revision}`) — the POMs never carry a real
version, so there's nothing to bump in git. To cut a release, run the **Release** workflow
(Actions tab → Release → Run workflow) with a version like `1.2.0`. It tags `v1.2.0` and pushes
it; that tag push triggers `package.yml`, which builds the installers with that version baked in
and attaches them to the GitHub Release for `v1.2.0` (created automatically).

The release notes are generated by GitHub from the pull requests merged since the previous tag,
grouped by label as `.github/release.yml` says: give each PR a meaningful title and a label
(`enhancement`, `bug`, `documentation`) — the title *is* its release note. Unlabelled PRs land
under "Other changes". The notes can be edited on the Release page after the fact. In the app,
Help → Release Notes and the About dialog link to them.

## Branding

The app icon and its palette live in [docs/branding/](docs/branding/). `oas-buddy-icon.svg` is the
single hand-edited source; every other icon file is generated from it by `tools/generate-icons.sh`.


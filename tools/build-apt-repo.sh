#!/usr/bin/env bash
#
# Builds a signed apt repository holding the .deb files of one release.
#
# The repository only ever holds the latest release: apt needs nothing older, and package.yml
# deploys it to GitHub Pages as a fresh artifact each time, so nothing has to be kept between runs.
#
#   Requires: apt-utils (apt-ftparchive), gpg when signing
#   Usage:    tools/build-apt-repo.sh <dir-with-debs> <out-dir> [<gpg-key-id>]
#
# Without a key id the repository is unsigned, which apt accepts only with [trusted=yes]: good
# for a dry run, never for publishing.

set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
    echo "usage: $0 <dir-with-debs> <out-dir> [<gpg-key-id>]" >&2
    exit 2
fi

DEBS="$1"
OUT="$2"
KEY="${3:-}"
SUITE=stable
COMPONENT=main
ARCH=amd64

command -v apt-ftparchive >/dev/null || {
    echo "error: apt-ftparchive not found. Install: sudo apt install apt-utils" >&2
    exit 1
}

shopt -s nullglob
debs=("$DEBS"/*.deb)
if [[ ${#debs[@]} -eq 0 ]]; then
    echo "error: no .deb files in $DEBS" >&2
    exit 1
fi

rm -rf "$OUT"
pool="pool/$COMPONENT/o/oas-buddy"
binary="dists/$SUITE/$COMPONENT/binary-$ARCH"
mkdir -p "$OUT/$pool" "$OUT/$binary"
cp "${debs[@]}" "$OUT/$pool/"

cd "$OUT"
# Paths in Packages are relative to the repository root, so this runs from there.
apt-ftparchive packages pool > "$binary/Packages"
gzip -9nk "$binary/Packages"

apt-ftparchive \
    -o APT::FTPArchive::Release::Origin="OAS Buddy" \
    -o APT::FTPArchive::Release::Label="OAS Buddy" \
    -o APT::FTPArchive::Release::Suite="$SUITE" \
    -o APT::FTPArchive::Release::Codename="$SUITE" \
    -o APT::FTPArchive::Release::Architectures="$ARCH" \
    -o APT::FTPArchive::Release::Components="$COMPONENT" \
    -o APT::FTPArchive::Release::Description="OAS Buddy, an OpenAPI Specification editor" \
    release "dists/$SUITE" > Release.tmp
mv Release.tmp "dists/$SUITE/Release"

if [[ -n "$KEY" ]]; then
    gpg --batch --yes --local-user "$KEY" --clearsign \
        --output "dists/$SUITE/InRelease" "dists/$SUITE/Release"
    gpg --batch --yes --local-user "$KEY" --armor --detach-sign \
        --output "dists/$SUITE/Release.gpg" "dists/$SUITE/Release"
    gpg --batch --yes --armor --export "$KEY" > oas-buddy.asc
fi

cat > index.html <<'EOF'
<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><title>OAS Buddy apt repository</title></head>
<body>
<p>This is the apt repository of OAS Buddy. See the
<a href="https://github.com/oas-buddy/oas-buddy#debian-and-ubuntu-apt">README</a> for how to add it.</p>
</body>
</html>
EOF

echo "apt repository written to $OUT (${#debs[@]} package(s), signed: $([[ -n "$KEY" ]] && echo yes || echo no))"

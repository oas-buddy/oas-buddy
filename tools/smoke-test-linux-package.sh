#!/usr/bin/env bash
# Installs a Linux package of OAS Buddy on the system this runs on and starts it, to prove the
# package's declared dependencies are enough for the app to open its window (issue #110).
#
#   tools/smoke-test-linux-package.sh <package.deb|package.rpm> [seconds]
#
# Meant for a bare container (CI runs it in ubuntu:24.04, ubuntu:26.04, debian:13 and fedora), so
# that nothing the package forgot to declare happens to be installed already. Runs as root; it
# installs the package and, only afterwards, Xvfb to give the app a display.
#
# The app counts as started when it is still running after the given number of seconds (default
# 20): a JavaFX app that cannot load its native libraries, or finds no display, exits within a
# second or two with an exception. The app's output is printed either way.
set -euo pipefail

package=${1:?usage: $0 <package.deb|package.rpm> [seconds]}
seconds=${2:-20}
launcher=/opt/oas-buddy/bin/oas-buddy
command_link=/usr/bin/oas-buddy

case "$package" in
    *.deb)
        export DEBIAN_FRONTEND=noninteractive
        apt-get update -qq
        # apt resolves the package's own Depends here; nothing else is installed before it.
        apt-get install -y -qq "$(realpath "$package")"
        apt-get install -y -qq xvfb xauth
        ;;
    *.rpm)
        dnf install -y -q "$(realpath "$package")"
        dnf install -y -q xorg-x11-server-Xvfb xorg-x11-xauth which
        ;;
    *)
        echo "not a .deb or .rpm: $package" >&2
        exit 2
        ;;
esac

if [[ "$(readlink "$command_link")" != "$launcher" ]]; then
    echo "FAIL: $command_link does not link to $launcher" >&2
    exit 1
fi

log=$(mktemp)
status=0
(cd /tmp && timeout "$seconds" xvfb-run -a oas-buddy) >"$log" 2>&1 || status=$?
cat "$log"

if [[ $status -ne 124 ]]; then
    echo "FAIL: oas-buddy exited with status $status within ${seconds}s instead of staying up" >&2
    exit 1
fi
echo "OK: $(basename "$package") installed and oas-buddy was still running after ${seconds}s"

#!/usr/bin/env bash
# Build, sign and publish a GitHub release for the version in app/build.gradle.
# Needs ANDROID_HOME, JDK 17+, gh (logged in), CALLBRIDGE_KEYSTORE and CALLBRIDGE_KEY_ALIAS.
set -euo pipefail
cd "$(dirname "$0")"
: "${CALLBRIDGE_KEYSTORE:?Set CALLBRIDGE_KEYSTORE to the release keystore.}"
: "${CALLBRIDGE_KEY_ALIAS:?Set CALLBRIDGE_KEY_ALIAS to the release key alias.}"
if [[ -n "${CALLBRIDGE_UPDATE_URL:-}" ]]; then echo 'Unset CALLBRIDGE_UPDATE_URL: it is for test builds only.' >&2; exit 1; fi
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
tools="${BUILD_TOOLS_DIR:-$sdk/build-tools/35.0.0}"
version=$(sed -n "s/^ *versionName '\([0-9][0-9.]*\)' *$/\1/p" app/build.gradle)
tag="v$version"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo 'versionName in app/build.gradle must look like 1.2.3.' >&2; exit 1; }
[[ "$(git rev-parse --abbrev-ref HEAD)" == main ]] || { echo 'Run release.sh on main.' >&2; exit 1; }
[[ -z "$(git status --porcelain --untracked-files=no)$(git status --porcelain -- app tests)" ]] || { echo 'Commit or stash your changes first.' >&2; exit 1; }
gh auth status >/dev/null 2>&1 || { echo 'Log in to GitHub first: gh auth login' >&2; exit 1; }
git fetch --tags origin main
[[ "$(git rev-parse HEAD)" == "$(git rev-parse origin/main)" ]] || { echo 'Push main first: HEAD differs from origin/main.' >&2; exit 1; }
resume=
if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
    # A run that stopped after tagging leaves a tag without a release. Continue only from the same commit.
    if [[ "$(git rev-parse "$tag^{commit}")" != "$(git rev-parse HEAD)" ]] || gh release view "$tag" >/dev/null 2>&1; then
        echo "Tag $tag already exists." >&2; exit 1
    fi
    resume=1; echo "Tag $tag exists without a release: continuing."
fi
code_of() { sed -n 's/^ *versionCode \([0-9][0-9]*\) *$/\1/p'; }
previous=$(git describe --tags --abbrev=0 --match 'v*' --exclude "$tag" 2>/dev/null || true)
if [[ -n "$previous" ]] && (( $(code_of < app/build.gradle) <= $(git show "$previous:app/build.gradle" | code_of) )); then
    echo "Raise versionCode in app/build.gradle: it must be higher than in $previous." >&2; exit 1
fi

./build-local.sh
apk=local-build/CallBridge-S24.apk
cert=$("$tools/apksigner" verify --print-certs "$apk" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')
[[ -n "$cert" ]] || { echo 'Cannot read the signing certificate of the APK.' >&2; exit 1; }
if [[ ! -f release-cert.sha256 ]]; then
    echo "Release certificate SHA-256: $cert"
    echo "Check that this is your release key, then pin it and run release.sh again:"
    echo "  echo $cert > release-cert.sha256 && git add release-cert.sha256 && git commit -m 'Pin the release signing certificate' && git push"
    exit 1
fi
if [[ "$cert" != "$(tr -d '[:space:]' < release-cert.sha256)" ]]; then
    echo 'This keystore does not match release-cert.sha256. Installed copies could not update.' >&2; exit 1
fi
out="local-build/CallBridge-S24-$tag.apk"
cp "$apk" "$out"
[[ -n "$resume" ]] || git tag -a "$tag" -m "Call Bridge $tag"
git push origin "$tag"
gh release create "$tag" "$out" --title "Call Bridge $tag" --generate-notes --verify-tag || {
    echo "The tag $tag is pushed but the release was not created. Fix the problem and run release.sh again." >&2; exit 1; }
remote=$(gh api "repos/{owner}/{repo}/releases/tags/$tag" --jq ".assets[] | select(.name==\"$(basename "$out")\") | .digest")
expected="sha256:$(sha256sum "$out" | cut -d' ' -f1)"
if [[ "$remote" != "$expected" ]]; then
    echo "The uploaded asset digest ($remote) does not match $expected. The app will not install this release." >&2; exit 1
fi
echo "Published $tag: $(gh release view "$tag" --json url --jq .url)"

#!/usr/bin/env bash
#
# Publish the VisionPush Huawei (HMS) SDK to a PUBLIC mirror repo for JitPack.
#
# ⚠️ YOU run this — the AI agent is hard-blocked from pushing private→public.
#    Prereqs: `gh auth login` (GitHub CLI) + git configured. Run from anywhere in the repo.
#
# Like the Android SDK, JitPack builds straight from a public repo + tag — no
# Sonatype/GPG needed. This splits sdks/huawei to the mirror's root + tags it;
# the JitPack coordinate version equals the tag.
#
#   VERSION=1.0.0 ./publish.sh   # override the default pre-release
#
set -euo pipefail

VERSION="${VERSION:-1.0.0}"   # owner-chosen STABLE. NB: 0 automated tests — 1.0.0 attests
                              # a stability the test suite doesn't back. Pre-release:
                              #   VERSION=1.0.0-beta.1 ./publish.sh
REPO="VisionLab-de/visionpush-huawei-sdk"
PREFIX="sdks/huawei"
URL="https://github.com/$REPO.git"
BRANCH="huawei-export-$$"

cd "$(git rev-parse --show-toplevel)"
echo "▶ Publishing $PREFIX → $REPO @ $VERSION (JitPack)"

# 1. ensure the public mirror exists (no-op if it already does)
gh repo view "$REPO" >/dev/null 2>&1 \
  || gh repo create "$REPO" --public --description "VisionPush Huawei (HMS) Push Kit SDK"

# 2. split sdks/huawei to root, push to mirror main
git branch -D "$BRANCH" 2>/dev/null || true
git subtree split --prefix="$PREFIX" -b "$BRANCH"
git push --force "$URL" "$BRANCH:main"

# 3. tag it — JitPack builds this tag; the coordinate version IS the tag name
git tag -f "$VERSION" "$BRANCH"
git push --force "$URL" "$VERSION"
git branch -D "$BRANCH"

echo "✓ Pushed. Trigger the first build, then it is live:"
echo "    https://jitpack.io/#$REPO   (→ 'Get it' on $VERSION)"
echo "  Consumers (settings.gradle has maven('https://jitpack.io') + the HMS repo):"
echo "    implementation(\"com.github.VisionLab-de:visionpush-huawei-sdk:$VERSION\")"

#!/usr/bin/env bash
# Releases myaiVersion (server/app/gradle.properties), a Maven-style <major>.<minor>.<service>-SNAPSHOT:
#   1. commits the version without -SNAPSHOT ("Release <version>") and tags that commit v<version>,
#   2. commits the next service version with -SNAPSHOT ("Prepare <next>"),
#   3. pushes the current branch and the tag. The tag runs .github/workflows/myai-image.yml,
#      which builds and pushes the image of the release.
#
#   scripts/release.sh [-n|--dry-run] [-y|--yes] [-r|--remote REMOTE]
set -euo pipefail

usage() {
    echo "Usage: $0 [-n|--dry-run] [-y|--yes] [-r|--remote REMOTE]"
    echo "  -n, --dry-run   only check and print what would be released"
    echo "  -y, --yes       do not ask before committing, tagging and pushing"
    echo "  -r, --remote    the remote to push to (default: origin)"
}

dry_run=false
assume_yes=false
remote=origin
while (($#)); do
    case "$1" in
        -n|--dry-run) dry_run=true ;;
        -y|--yes) assume_yes=true ;;
        -r|--remote) shift; remote="${1:?--remote needs a value}" ;;
        -h|--help) usage; exit 0 ;;
        *) usage >&2; exit 2 ;;
    esac
    shift
done

properties=server/app/gradle.properties
version_key=myaiVersion

fail() {
    echo "release: $*" >&2
    exit 1
}

current_version() {
    local line
    while IFS= read -r line || [[ -n "$line" ]]; do
        if [[ "$line" == "$version_key="* ]]; then
            printf '%s' "${line#"$version_key="}"
            return
        fi
    done < "$properties"
}

write_version() {
    local line lines=()
    while IFS= read -r line || [[ -n "$line" ]]; do
        if [[ "$line" == "$version_key="* ]]; then
            line="$version_key=$1"
        fi
        lines+=("$line")
    done < "$properties"
    printf '%s\n' "${lines[@]}" > "$properties"
}

commit_version() {
    write_version "$1"
    git add -- "$properties"
    git commit --quiet --message "$2" -- "$properties"
}

check_the_branch_can_be_released() {
    [[ -n "$branch" ]] || fail "HEAD is detached: check out the branch to release"
    [[ -z "$(git status --porcelain --untracked-files=no)" ]] \
        || fail "there are uncommitted changes: commit or stash them first"
    git fetch --quiet --tags "$remote" || fail "cannot fetch from $remote"
    if git rev-parse --quiet --verify "refs/remotes/$remote/$branch" > /dev/null; then
        git merge-base --is-ancestor "$remote/$branch" HEAD \
            || fail "$branch is behind $remote/$branch or has diverged: pull first"
    fi
}

root="$(git rev-parse --show-toplevel)" || fail "not inside a Git repository"
cd "$root"
branch="$(git symbolic-ref --quiet --short HEAD || true)"

check_the_branch_can_be_released

snapshot="$(current_version)"
[[ "$snapshot" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)-SNAPSHOT$ ]] \
    || fail "$version_key in $properties is '$snapshot', not <major>.<minor>.<service>-SNAPSHOT"
release="${snapshot%-SNAPSHOT}"
next="${BASH_REMATCH[1]}.${BASH_REMATCH[2]}.$((10#${BASH_REMATCH[3]} + 1))-SNAPSHOT"
tag="v$release"
git rev-parse --quiet --verify "refs/tags/$tag" > /dev/null && fail "tag $tag exists already"

echo "Branch:  $branch (pushed to $remote)"
echo "Release: $release, tagged $tag"
echo "Next:    $next"
if $dry_run; then
    exit 0
fi
if ! $assume_yes; then
    read -r -p "Commit and tag $release, commit $next and push both to $remote? [y/N] " answer
    [[ "$answer" == [yY] || "$answer" == [yY][eE][sS] ]] || fail "cancelled"
fi

commit_version "$release" "Release $release"
git tag --annotate "$tag" --message "myai $release"
commit_version "$next" "Prepare $next"
git push --atomic "$remote" "HEAD:refs/heads/$branch" "refs/tags/$tag" \
    || fail "push failed: the commits and the tag $tag are only local; push them with: git push --atomic $remote HEAD:refs/heads/$branch refs/tags/$tag"
echo "Released $tag: the workflow myai image builds and pushes the image $release."

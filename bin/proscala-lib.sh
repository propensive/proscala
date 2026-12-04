# proscala-lib.sh — shared helpers for the bin/proscala-* tools. Sourced, not run.
#
# The repository model these helpers encode (see AGENTS.md):
#
#   .jiku/                 the patches, as a Jiku store (see proscala-store.sh):
#                             what each patch does at each scala/scala3 commit, and
#                             the one order the patches are applied in, `zflags` (the
#                             stream base) first
#   patches/<p>/message       the patch's author, date and commit message, which ends
#                             `Proscala-Patch: <p>`
#   patches/<p>/meta          where <p> applies, if not everywhere:
#       needed-from   <sha>   only on descendants of <sha> (upstream introduced the need)
#       obsolete-from <sha>   not on descendants of <sha> (upstream fixed it)
#       absent-from   <sha>   not on descendants of <sha> (deliberately not carried there)
#
# Upstream targets (any scala/scala3 commit: a stream's pin, a release tag, a
# nightly, a branch head) get every patch in range, as the store has it at the
# nearest earlier commit at which something was checked in, carried onto the target.

# shellcheck shell=bash

PROSCALA_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROSCALA_PROG="${PROSCALA_PROG:-$(basename "$0")}"
PROSCALA_SCALA3_URL="${PROSCALA_SCALA3_URL:-https://github.com/scala/scala3.git}"
# The supported window of upstream history: every commit of the store and every bound must be newer.
PROSCALA_SINCE="${PROSCALA_SINCE:-2026-05-01}"
# How many commits of history a shallow clone fetches behind each upstream commit
# it needs: enough to reach back past PROSCALA_SINCE (about 1000 in October 2026).
# Choosing patches tests ancestry, which a shallow boundary would silently falsify,
# so the tools refuse to choose when a commit they need sits on one (see check_history).
PROSCALA_DEPTH="${PROSCALA_DEPTH:-5000}"
P="$PROSCALA_ROOT/patches"

die()  { echo >&2 "$PROSCALA_PROG: $*"; exit 1; }
note() { echo ">> $*"; }
warn() { echo >&2 "!! $*"; }
g()    { git -C "$PROSCALA_ROOT" "$@"; }

# git diff, with every user setting that would change its bytes pinned
gdiff() {
  g -c diff.noprefix=false -c diff.mnemonicPrefix=false -c diff.algorithm=myers -c diff.relative=false \
    -c diff.suppressBlankEmpty=false -c core.quotePath=true -c color.ui=false \
    diff --no-color --no-ext-diff --no-renames --full-index --src-prefix=a/ --dst-prefix=b/ "$@"
}

# --- streams -------------------------------------------------------------------
# A stream is a named, pinned target that is released: mk/<s>.mk with UPSTREAM_SHA.

mkvar() { sed -nE "s/^$2[[:space:]]*:=[[:space:]]*([^[:space:]]+).*/\1/p" "$PROSCALA_ROOT/mk/$1.mk" 2>/dev/null | head -1; }

streams() {
  local f s
  for f in "$PROSCALA_ROOT"/mk/*.mk; do
    s="$(basename "$f" .mk)"
    if [ -n "$(mkvar "$s" UPSTREAM_SHA)" ]; then echo "$s"; fi
  done | sort -V
}

is_stream() { [ -n "${1:-}" ] && [ -f "$PROSCALA_ROOT/mk/$1.mk" ] && [ -n "$(mkvar "$1" UPSTREAM_SHA)" ]; }

require_stream() {
  is_stream "${1:-}" || die "unknown stream '${1:-}' (one of: $(streams | tr '\n' ' '))"
}

upstream_sha() {
  local sha
  sha="$(mkvar "$1" UPSTREAM_SHA)"
  [[ "$sha" =~ ^[0-9a-f]{40}$ ]] || die "mk/$1.mk: UPSTREAM_SHA must be a full 40-hex commit id (got '$sha')"
  printf '%s\n' "$sha"
}

# --- upstream history ------------------------------------------------------------

have_commit() { g cat-file -e "$1^{commit}" 2>/dev/null; }

# fetch_upstream <ref-or-sha>... — fetch from the `upstream` remote if there is one,
# else straight from scala/scala3; in a shallow clone, PROSCALA_DEPTH commits deep.
# (Not --shallow-since: commits merged with old committer dates cut such a fetch
# short, well inside the window.)
fetch_upstream() {
  local src=("$PROSCALA_SCALA3_URL") depth=()
  if g remote get-url upstream >/dev/null 2>&1; then src=(upstream); fi
  if [ "$(g rev-parse --is-shallow-repository)" = true ]; then depth=(--depth="$PROSCALA_DEPTH"); fi
  g fetch --quiet --no-tags ${depth[@]+"${depth[@]}"} "${src[@]}" "$@"
}

# ensure_commits <sha>... — make every commit (and its history inside the window) present
ensure_commits() {
  local missing=() c
  for c in "$@"; do have_commit "$c" || missing+=("$c"); done
  [ "${#missing[@]}" -eq 0 ] && return 0
  fetch_upstream "${missing[@]}" || die "cannot fetch scala/scala3 commit(s) ${missing[*]}"
  for c in "${missing[@]}"; do have_commit "$c" || die "scala/scala3 commit $c is still missing after fetching"; done
}

# ls_upstream <ref> — the commit a scala/scala3 tag or branch names, or nothing
ls_upstream() {
  local out
  out="$(git ls-remote "$PROSCALA_SCALA3_URL" "refs/tags/$1" "refs/tags/$1^{}" "refs/heads/$1" 2>/dev/null || true)"
  awk -v r="refs/tags/$1^{}" '$2 == r { print $1; exit }' <<<"$out" | grep . && return 0
  awk -v r="refs/tags/$1" '$2 == r { print $1; exit }' <<<"$out" | grep . && return 0
  awk -v r="refs/heads/$1" '$2 == r { print $1; exit }' <<<"$out"
  return 0
}

# resolve_target <spec> — a full commit id for: a stream name (its pin), a
# 40-hex id, an abbreviated id, a nightly version (…-bin-<date>-<sha>-NIGHTLY),
# or a scala/scala3 tag or branch (3.10.0, 3.9.0-RC3, main, lts-3.9, release-3.10.1).
resolve_target() {
  local spec="$1" sha="" abbrev=""
  if is_stream "$spec"; then sha="$(upstream_sha "$spec")"; ensure_commits "$sha"; echo "$sha"; return; fi
  if [[ "$spec" =~ ^[0-9a-f]{40}$ ]]; then ensure_commits "$spec"; echo "$spec"; return; fi
  if [[ "$spec" =~ -bin-[0-9]{8}-([0-9a-f]{7,})-NIGHTLY$ ]]; then abbrev="${BASH_REMATCH[1]}"
  elif [[ "$spec" =~ ^[0-9a-f]{7,39}$ ]]; then abbrev="$spec"; fi
  if [ -z "$abbrev" ]; then
    sha="$(ls_upstream "$spec")"
    [ -n "$sha" ] || die "'$spec' is not a stream, a commit, a nightly version, or a scala/scala3 tag or branch"
    ensure_commits "$sha"
    echo "$sha"; return
  fi
  if ! sha="$(g rev-parse --verify --quiet "$abbrev^{commit}")"; then
    # an abbreviation cannot be fetched by itself: fetch the lines it could be on
    fetch_upstream main lts-3.9 2>/dev/null || true
    sha="$(g rev-parse --verify --quiet "$abbrev^{commit}")" \
      || die "no scala/scala3 commit $abbrev on main or lts-3.9 since $PROSCALA_SINCE; give the full id"
  fi
  echo "$sha"
}

# check_history <commit>... — in a shallow clone, refuse if any of these commits
# lies on a shallow boundary, where an ancestry test could not see past it
check_history() {
  local sh c
  sh="$(g rev-parse --git-path shallow)"
  case "$sh" in /*) ;; *) sh="$PROSCALA_ROOT/$sh" ;; esac
  [ -f "$sh" ] || return 0
  for c in "$@"; do
    if [ "$(grep -cx "$c" "$sh")" -gt 0 ]; then
      die "upstream commit $c is at the edge of this shallow clone's history, so which patches apply cannot be decided; fetch deeper (PROSCALA_DEPTH, now $PROSCALA_DEPTH) or use a full clone"
    fi
  done
  # and the first commit's history must reach back past the window's start
  local b
  while read -r b; do
    if [ "$(g log -1 --format=%cs "$b" 2>/dev/null)" \> "$PROSCALA_SINCE" ] && g merge-base --is-ancestor "$b" "$1" 2>/dev/null; then
      die "this shallow clone's history of $1 stops at $b, inside the supported window (from $PROSCALA_SINCE); fetch deeper (PROSCALA_DEPTH, now $PROSCALA_DEPTH) or use a full clone"
    fi
  done < "$sh"
  return 0
}

# --- ancestry, cached ------------------------------------------------------------
declare -gA _ANC=() _DIST=()
# is_anc <a> <t> — a is t or an ancestor of it
is_anc() {
  local k="$1 $2"
  if [ -z "${_ANC[$k]:-}" ]; then
    if [ "$1" = "$2" ] || g merge-base --is-ancestor "$1" "$2" 2>/dev/null; then _ANC[$k]=1; else _ANC[$k]=0; fi
  fi
  [ "${_ANC[$k]}" = 1 ]
}
# dist <a> <t> — commits in a...t (both sides): how far apart they are
dist() {
  local k="$1 $2"
  if [ -z "${_DIST[$k]:-}" ]; then
    _DIST[$k]="$(g rev-list --count "$1...$2" 2>/dev/null || echo 999999)"
  fi
  echo "${_DIST[$k]}"
}

# --- the patches -------------------------------------------------------------------

series() { store_patches; }
in_series() { [ "$(series | grep -cx -- "$1")" -gt 0 ]; }

meta() { sed 's/#.*//' "$P/$1/meta" 2>/dev/null | awk 'NF' || true; }
# bounds <p> — "<kind> <sha>" lines
bounds() { meta "$1" | awk '$1 ~ /^(needed|obsolete|absent)-from$/ { print $1, $2 }'; }
# every commit named in a bound, or which is a value of the store
all_anchors() {
  local p
  { for p in $(series); do bounds "$p" | awk '{ print $2 }'; done; store_values | awk '{ print $3 }'; } | sort -u
}

# in_range <p> <t> — prints "in", or "<kind> <sha>" for the bound that excludes it
in_range() {
  local kind sha needed=0 met=0 first=""
  while read -r kind sha; do
    case "$kind" in
      needed-from) needed=1; [ -n "$first" ] || first="$sha"; if is_anc "$sha" "$2"; then met=1; fi ;;
      *)           if is_anc "$sha" "$2"; then echo "$kind $sha"; return 0; fi ;;
    esac
  done < <(bounds "$1")
  if [ "$needed" = 1 ] && [ "$met" = 0 ]; then echo "needed-from $first"; return 0; fi
  echo in
}

# --- what a patch changes ------------------------------------------------------------

# diff_id <tree> <tree> — identifies a change, whatever lines it is at
diff_id() { gdiff "$1" "$2" | g patch-id --stable | cut -d' ' -f1; }
# payload <file|-> — what a diff changes: file headers and +/- lines, no context, so
# the same change made at different places, among different lines, compares equal
payload() {
  awk '/^diff --git / { d = 1; print; next } d && /^(\+\+\+|---) / { next } d && /^[-+]/ { print }' "${1:-/dev/stdin}"
}
# payload_id <tree> <tree>
payload_id() { gdiff "$1" "$2" | payload | g hash-object --stdin; }

# --- a patch's message -----------------------------------------------------------------
# patches/<p>/message: `Author: <name> <<email>>`, `Date: <date>`, an empty line, and
# the commit message, whose last trailer is `Proscala-Patch: <p>`.

message_author() { sed -n '1,/^$/ s/^Author: //p' "$P/$1/message" | head -1; }
message_date()   { sed -n '1,/^$/ s/^Date: //p' "$P/$1/message" | head -1; }
message_body()   { awk 'body { print } /^$/ { body = 1 }' "$P/$1/message"; }
message_trailer() {
  message_body "$1" | sed -nE 's/^Proscala-Patch:[[:space:]]*([^[:space:]]+)[[:space:]]*$/\1/p' | tail -1
}
# write_message <p> <dir> <commit> — take a patch's message from a commit of a tree
write_message() {
  mkdir -p "$P/$1"
  { git -C "$2" log -1 --format='Author: %an <%ae>%nDate: %aD%n' "$3"
    git -C "$2" log -1 --format=%B "$3" \
      | awk '{ l[NR] = $0 } END { n = NR; while (n > 0 && l[n] == "") n--; for (i = 1; i <= n; i++) print l[i] }'
  } > "$P/$1/message"
}
# commit_patch <p> <tree> <parent> — a commit of the patch, with its message; prints it
commit_patch() {
  local author name email date
  author="$(message_author "$1")"; date="$(message_date "$1")"
  name="${author% <*}"; email="${author##*<}"; email="${email%>}"
  message_body "$1" \
    | GIT_AUTHOR_NAME="$name" GIT_AUTHOR_EMAIL="$email" GIT_AUTHOR_DATE="$date" GIT_COMMITTER_DATE="$date" \
      GIT_COMMITTER_NAME="$(g config user.name || echo 'Proscala build')" \
      GIT_COMMITTER_EMAIL="$(g config user.email || echo 'build@proscala.invalid')" \
      g commit-tree "$2" -p "$3" -F -
}

# --- bounds ------------------------------------------------------------------------
add_bound() { # add_bound <p> <kind> <sha> <reason>
  mkdir -p "$P/$1"
  printf '%-13s %s   # %s\n' "$2" "$3" "$4" >> "$P/$1/meta"
}

# --- generated trees ---------------------------------------------------------------

gitdir_of() { git -C "$1" rev-parse --absolute-git-dir; }
tree_target() { cat "$(gitdir_of "$1")/proscala-target" 2>/dev/null || true; }
tree_profile() { if [ -f "$1/.proscala-stream" ]; then tr -d '[:space:]' < "$1/.proscala-stream"; fi; return 0; }

in_progress() {
  local gd x
  gd="$(gitdir_of "$1")"
  for x in rebase-apply rebase-merge MERGE_HEAD CHERRY_PICK_HEAD REVERT_HEAD; do
    if [ -e "$gd/$x" ]; then echo "$x"; return 0; fi
  done
  return 0
}

commit_patch_name() {
  git -C "$1" log -1 --format='%(trailers:key=Proscala-Patch,valueonly,separator=%x0a)' "$2" \
    | sed 's/[[:space:]]//g' | { grep -v '^$' || true; } | tail -1
}

# tree_base <dir> — the upstream commit beneath a tree's patches: the newest commit
# in its first-parent history without a Proscala-Patch trailer
tree_base() {
  local c
  while IFS= read -r c; do
    if [ -z "$(commit_patch_name "$1" "$c")" ]; then echo "$c"; return 0; fi
  done < <(git -C "$1" rev-list --first-parent HEAD)
  die "$1: every commit has a Proscala-Patch trailer; cannot find its upstream base"
}

# The applied-manifest: for each patch the tool put in a tree, "<p>\t<diff-id>\t<payload-id>":
# what its commit changed, as it was built. A commit which still changes that holds
# no work; if the store has come to say otherwise since, the tree is merely out of date.
manifest_path() { printf '%s/proscala-applied\n' "$(gitdir_of "$1")"; }
manifest_field() { # manifest_field <dir> <p> <2|3>
  local m; m="$(manifest_path "$1")"
  if [ -f "$m" ]; then awk -F'\t' -v p="$2" -v f="$3" '$1 == p { v = $f } END { if (v) print v }' "$m"; fi
  return 0
}
manifest_set() { # manifest_set <dir> <p> <diff-id> <payload-id>
  local m; m="$(manifest_path "$1")"
  touch "$m"
  { awk -F'\t' -v p="$2" '$1 != p' "$m"; printf '%s\t%s\t%s\n' "$2" "$3" "$4"; } > "$m.tmp" && mv "$m.tmp" "$m"
}

# default_targets — the targets coverage is measured on: the streams, every
# scala/scala3 release tag from 3.9.0-RC1 on, and the heads of main, lts-3.9 and
# the release-3.x.y branches from 3.9 on
default_targets() {
  streams
  git ls-remote --tags --heads --refs "$PROSCALA_SCALA3_URL" 2>/dev/null | awk '{ print $2 }' | sed -E 's#refs/(tags|heads)/##' \
    | { grep -E '^(3\.(9|[1-9][0-9])\.[0-9]+(-RC[0-9]+)?|main|lts-3\.(9|[1-9][0-9])|release-3\.(9|[1-9][0-9])\.[0-9]+)$' || true; } \
    | sort -V
}

# --- releases ----------------------------------------------------------------------
# A Proscala release (tag <x.y.z>) is built for every scala/scala3 final release
# 3.<y>.<z> with y >= 9, and for a snapshot of every upstream branch developing a
# version not yet released: main, lts-3.<y> and release-3.<y>.<z>, from 3.9 on.
# Each build's version puts the upstream first, so that sbt reads it as Scala 3
# (sbt needs a full 3.x.y at the front, or it fetches Scala 2):
#
#   a release        3.10.0-pro-1.0.0
#   a snapshot       3.10.2-88be2f56a1103b0e-pro-1.0.0   (developed version, then
#                    PROSCALA_HASH_LENGTH hex digits of the commit)
PROSCALA_HASH_LENGTH="${PROSCALA_HASH_LENGTH:-16}"

# sbt_val <name> <text> — the value of `val <name> = …` in sbt build sources: a
# string ("3.10.0"), an interpolation (s"$developedVersion-RC1") or a bare
# reference to another val (developedVersion), resolved
sbt_val() {
  local line v=""
  line="$(printf '%s\n' "$2" | { grep -E "val $1 *= *" || true; } | head -1)"
  if [[ "$line" =~ =\ *s?\"([^\"]*)\" ]]; then v="${BASH_REMATCH[1]}"
  elif [[ "$line" =~ =\ *([A-Za-z][A-Za-z0-9]*)\ *$ ]]; then v="$(sbt_val "${BASH_REMATCH[1]}" "$2")"
  fi
  while [[ "$v" =~ \$\{?([A-Za-z]+)\}? ]]; do v="${v/${BASH_REMATCH[0]}/$(sbt_val "${BASH_REMATCH[1]}" "$2")}"; done
  printf '%s' "$v"
}

# sbt_versions <commit> — the `val … =` lines of a scala/scala3 commit's sbt build
sbt_versions() { g grep -h -E 'val [A-Za-z]+ *=' "$1" -- project/ 2>/dev/null || true; }

# upstream_version <commit> — the Scala version a scala/scala3 commit builds as
upstream_version() {
  local v
  v="$(sbt_val baseVersion "$(sbt_versions "$1")")"
  [ -n "$v" ] || die "cannot read the Scala version of scala/scala3 $1"
  printf '%s\n' "$v"
}

# developed_version <commit> — the version a scala/scala3 commit is working towards
developed_version() {
  local v
  v="$(sbt_val developedVersion "$(sbt_versions "$1")")"
  [[ "$v" =~ ^3\.[0-9]+\.[0-9]+$ ]] || die "cannot read the developed version of scala/scala3 $1 (got '$v')"
  printf '%s\n' "$v"
}

# snapshot_pin <branch> — what etc/snapshot-pins says of an upstream branch: the
# commit a release builds it at instead of its head, `-` if it is not built at
# all, or nothing if the file does not mention it. Each line of the file is
# `<branch> <full commit | ->   # reason`.
snapshot_pin() {
  local file="$PROSCALA_ROOT/etc/snapshot-pins" pin
  [ -f "$file" ] || return 0
  pin="$(awk -v b="$1" '{ sub(/#.*/, "") } $1 == b { print $2 }' "$file")"
  [ -n "$pin" ] || return 0
  [[ "$pin" != *$'\n'* ]] || die "etc/snapshot-pins names $1 more than once"
  [[ "$pin" == - || "$pin" =~ ^[0-9a-f]{40}$ ]] \
    || die "etc/snapshot-pins: $1 must be pinned to a full commit, or to - (got '$pin')"
  printf '%s\n' "$pin"
}

# release_targets — "<spec> <commit> <scala version>" for every target a release is
# built for: each final release tag 3.<y>.<z>, y >= 9; then the head of each of
# main, lts-3.<y> and release-3.<y>.<z> (y >= 9) whose developed version has no
# release tag yet, as <developed version>-<hash>. A branch which etc/snapshot-pins
# pins is built at that commit, which must be on the branch, and not at its head;
# one pinned to `-` is left out.
release_targets() {
  local refs tag sha b dev pin head
  local -A released=() seen=()
  refs="$(git ls-remote --tags --heads --refs "$PROSCALA_SCALA3_URL" 2>/dev/null)" \
    || die "cannot list scala/scala3's tags and branches"
  while read -r tag; do
    released[$tag]=1
    sha="$(resolve_target "$tag")"
    seen[$sha]=1
    echo "$tag $sha $tag"
  done < <(awk '$2 ~ /^refs\/tags\// { sub(/^refs\/tags\//, "", $2); print $2 }' <<<"$refs" \
             | { grep -E '^3\.(9|[1-9][0-9])\.[0-9]+$' || true; } | sort -V)
  while read -r b; do
    pin="$(snapshot_pin "$b")" || exit 1
    [ "$pin" != - ] || continue
    sha="$(resolve_target "$b")"
    if [ -n "$pin" ]; then
      head="$sha"
      sha="$(resolve_target "$pin")"
      g merge-base --is-ancestor "$sha" "$head" \
        || die "etc/snapshot-pins pins $b to $pin, which is not on that branch"
    fi
    [ -z "${seen[$sha]:-}" ] || continue
    dev="$(developed_version "$sha")"
    [ -z "${released[$dev]:-}" ] || continue
    seen[$sha]=1
    echo "$b $sha $dev-$(g rev-parse --short="$PROSCALA_HASH_LENGTH" "$sha")"
  done < <(awk '$2 ~ /^refs\/heads\// { sub(/^refs\/heads\//, "", $2); print $2 }' <<<"$refs" \
             | { grep -E '^(main|lts-3\.(9|[1-9][0-9])|release-3\.(9|[1-9][0-9])\.[0-9]+)$' || true; } | sort -V)
}

# artifact_version <scala version> <proscala version>
artifact_version() { printf '%s-pro-%s\n' "$1" "$2"; }

# shellcheck source=proscala-store.sh
. "$PROSCALA_ROOT/bin/proscala-store.sh"

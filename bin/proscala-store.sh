# proscala-store.sh — the patches, as a Jiku store. Sourced by proscala-lib.sh.
#
# The store (see AGENTS.md, and Jiku's own readme and spec/store.md):
#
#   .jiku/config.tel       two axes:
#       patch      a chain, `none` then every patch in the one order they are applied
#                  in, each the child of the one before it; `zflags` first
#       upstream   sourced: its values are scala/scala3 commits, and the content at a
#                  commit is that commit's tree, read from this repository
#   .jiku/data/<patch>/<commit>/_/<path>[.delta]
#                             what a patch does at a commit: hunks against the content
#                             the patch before it has there (or a whole new file),
#                             which Jiku carries onto every later commit
#
# So the content of a document at (patch, commit) is the upstream file with every
# patch up to that one applied. Nothing is stored where a patch does at a commit just
# what it did at the nearest earlier value.
#
# Jiku decides which value a commit is beneath by ancestry, which its own git
# reader answers by walking the whole of upstream's history: too slowly to use. So
# these helpers make a commit a value themselves (store_register), with git's answer,
# and every command is run in a *view*: a scratch copy of the store in which the
# commits being asked about are values. A view is thrown away, or, when something was
# checked in, written back over the store (store_save).

# shellcheck shell=bash

JIKU="${JIKU:-jiku}"
STORE="$PROSCALA_ROOT/.jiku"
STORE_PATCH_AXIS=patch
STORE_UPSTREAM_AXIS=upstream

need_jiku() {
  command -v "$JIKU" >/dev/null 2>&1 \
    || die "jiku is not installed (see https://github.com/propensive/jiku; or set JIKU)"
  [ -f "$STORE/config.tel" ] || die "there is no Jiku store at $STORE"
}

# --- reading the configuration (its written form: Jiku spec §7.5) ----------------

# store_axis <config> <axis> — "<name> <parent|-> <commit|->" for each value
store_axis() {
  awk -v want="$2" '
    function flush() { if (inval && axis == want) print vname, (vparent == "" ? "-" : vparent), (vcommit == "" ? "-" : vcommit); inval = 0 }
    /^axis$/      { flush(); axis = ""; fresh = 1; next }
    /^  value$/   { flush(); inval = 1; vname = vparent = vcommit = ""; next }
    /^  [a-z]/    { if (fresh && $1 == "name") { axis = $2; fresh = 0 } else flush(); next }
    /^    name /  { if (inval) vname = $2; next }
    /^    parent / { if (inval) vparent = $2; next }
    /^    commit / { if (inval) vcommit = $2; next }
    END           { flush() }
  ' "$1"
}

# store_patches [<config>] — the patches, in order: the chain beneath the root
store_patches() {
  store_axis "${1:-$STORE/config.tel}" "$STORE_PATCH_AXIS" | awk '
    { parent[$1] = $2; if ($2 == "-") root = $1; else { kids[$2]++; child[$2] = $1 } }
    END {
      for (v in kids) if (kids[v] > 1) { print "the patch axis forks at " v > "/dev/stderr"; exit 1 }
      for (v = child[root]; v != ""; v = child[v]) print v
    }'
}
store_root_patch() { store_axis "${1:-$STORE/config.tel}" "$STORE_PATCH_AXIS" | awk '$2 == "-" { print $1 }'; }

# store_values [<config>] — "<name> <parent|-> <commit>" for each upstream value
store_values() { store_axis "${1:-$STORE/config.tel}" "$STORE_UPSTREAM_AXIS"; }
store_value_name() { store_values "$1" | awk -v c="$2" '$3 == c { print $1 }'; }

# store_documents <home> — every document the store has a record of
store_documents() {
  [ -d "$1/.jiku/data" ] || return 0
  (cd "$1/.jiku/data" && find . -type f -path '*/_/*') | sed -E 's#^.*/_/##; s#\.delta$##' | sort -u
}
# store_patch_documents <home> <patch> — the documents a patch has a record of, anywhere
store_patch_documents() {
  [ -d "$1/.jiku/data/$2" ] || return 0
  (cd "$1/.jiku/data/$2" && find . -type f -path '*/_/*') | sed -E 's#^.*/_/##; s#\.delta$##' | sort -u
}

# --- values ----------------------------------------------------------------------

# store_register <home> <commit> — make a scala/scala3 commit a value of the upstream
# axis, beneath the nearest value which is its ancestor, and above those of that
# value's children which descend from it; prints its name. Nothing is stored at it, so
# no content changes.
store_register() {
  local home="$1" c="$2" cfg="$1/.jiku/config.tel" name vn vp vc parent="" pc="" best="" d rep=" "
  name="$(store_value_name "$cfg" "$c")"
  if [ -n "$name" ]; then echo "$name"; return 0; fi
  while read -r vn vp vc; do
    if is_anc "$vc" "$c"; then
      # the nearest ancestor: the one with the fewest commits between
      d="$(g rev-list --count "$vc..$c")"
      if [ -z "$best" ] || [ "$d" -lt "$best" ]; then best="$d"; parent="$vn"; pc="$vc"; fi
    fi
  done < <(store_values "$cfg")
  [ -n "$parent" ] || die "scala/scala3 commit $c does not descend from the root of the store's upstream axis ($(store_values "$cfg" | awk '$2 == "-" { print $3 }')): it is older than what the patches cover"
  name="${c:0:12}"
  [ -z "$(store_axis "$cfg" "$STORE_UPSTREAM_AXIS" | awk -v n="$name" '$1 == n')" ] || name="$c"
  while read -r vn vp vc; do
    if [ "$vp" = "$parent" ] && is_anc "$c" "$vc"; then rep+="$vn "; fi
  done < <(store_values "$cfg")
  awk -v ax="$STORE_UPSTREAM_AXIS" -v name="$name" -v parent="$parent" -v commit="$c" -v rep="$rep" '
    /^axis$/     { axis = ""; fresh = 1; print; next }
    /^  name /   { if (fresh) { axis = $2; fresh = 0 } print; next }
    /^  prefer / { print; if (axis == ax) { print "  value"; print "    name " name; print "    parent " parent; print "    commit " commit } next }
    /^    name / { cur = $2; print; next }
    /^    parent / { if (axis == ax && index(rep, " " cur " ")) print "    parent " name; else print; next }
    { print }
  ' "$cfg" > "$cfg.tmp" && mv "$cfg.tmp" "$cfg"
  echo "$name"
}

# --- views -----------------------------------------------------------------------

# store_view [<commit>...] — a scratch copy of the store in which each commit is a
# value. Sets VIEW (remove it with store_drop) and VIEW_NAME[<commit>].
VIEW=""
declare -gA VIEW_NAME=()
store_view() {
  local c
  need_jiku
  VIEW="$(mktemp -d "${TMPDIR:-/tmp}/proscala-view.XXXXXX")"
  mkdir -p "$VIEW/.jiku"
  if [ -d "$STORE/data" ]; then cp -R "$STORE/data" "$VIEW/.jiku/data"; fi
  # the view is not in the repository, so it is told where its source is
  awk -v root="$PROSCALA_ROOT" '
    /^tree /         { print "tree work"; next }
    /^    repository / { next }
    /^  source$/     { print; print "    repository " root; next }
    { print }' "$STORE/config.tel" > "$VIEW/.jiku/config.tel"
  grep -q '^    repository ' "$VIEW/.jiku/config.tel" || die "the store's upstream axis has no source"
  for c in "$@"; do store_view_add "$c"; done
}
store_view_add() { VIEW_NAME[$1]="$(store_register "$VIEW" "$1")"; }
store_drop() { if [ -n "$VIEW" ] && [ -d "$VIEW" ]; then rm -rf "$VIEW"; fi; VIEW=""; }

# store_prune — forget each value of the view's upstream axis at which nothing is
# stored (a target which was only looked at), giving its children to its parent
store_prune() {
  local cfg="$VIEW/.jiku/config.tel" vn vp vc drop=" "
  while read -r vn vp vc; do
    [ "$vp" != - ] || continue
    if [ -z "$(find "$VIEW/.jiku/data" -type d -name "$vn" -print -quit 2>/dev/null)" ]; then drop+="$vn "; fi
  done < <(store_values "$cfg")
  [ "$drop" != " " ] || return 0
  store_values "$cfg" > "$cfg.values"
  awk -v ax="$STORE_UPSTREAM_AXIS" -v drop="$drop" '
    function live(v) { while (index(drop, " " v " ")) v = par[v]; return v }
    function emit(   i) {
      if (n == 0) return
      if (!(axis == ax && index(drop, " " vname " ")))
        for (i = 1; i <= n; i++) {
          if (axis == ax && block[i] ~ /^    parent /) print "    parent " live(par[vname]); else print block[i]
        }
      n = 0
    }
    NR == FNR    { par[$1] = $2; next }
    /^axis$/     { emit(); axis = ""; fresh = 1; print; next }
    /^  value$/  { emit(); n = 1; block[1] = $0; vname = ""; next }
    /^  [a-z]/   { emit(); if (fresh && $1 == "name") { axis = $2; fresh = 0 } print; next }
    n > 0        { block[++n] = $0; if ($1 == "name") vname = $2; next }
    { print }
    END          { emit() }
  ' "$cfg.values" "$cfg" > "$cfg.tmp" && mv "$cfg.tmp" "$cfg"
  rm -f "$cfg.values"
  # Jiku's working tree may be checked out at a value just forgotten, which every
  # later command would then make a value again, by Jiku's own (slow) ancestry
  rm -rf "$VIEW/.jiku/work"
}

# store_save — write the view back over the store: what was checked in, in it
store_save() {
  local tree
  store_prune
  tree="$(awk '$1 == "tree" { print $2; exit }' "$STORE/config.tel")"
  rm -rf "$STORE/data"
  if [ -d "$VIEW/.jiku/data" ]; then cp -R "$VIEW/.jiku/data" "$STORE/data"; fi
  awk -v tree="$tree" '
    /^tree /           { print "tree " tree; next }
    /^    repository / { print "    repository ."; next }
    { print }' "$VIEW/.jiku/config.tel" > "$STORE/config.tel.tmp" && mv "$STORE/config.tel.tmp" "$STORE/config.tel"
}

# The tools' own stderr: most calls of `o` have theirs redirected, and what is said
# about a call which hangs or breaks must still be seen.
exec {STORE_ERR}>&2

# o <args> — jiku, in the view (and not reading what a loop around it reads). A
# call is given PROSCALA_JIKU_TIMEOUT seconds (600; 0 for no limit; needs
# `timeout`): one takes seconds, and the daemon has been seen never to answer. A call
# which overruns ends the tool, saying which it was and how the daemon stands.
JIKU_TIMEOUT="${PROSCALA_JIKU_TIMEOUT:-600}"
o() {
  local rc=0 out err try start
  local -a run=("$JIKU")
  if [ "$JIKU_TIMEOUT" != 0 ] && command -v timeout >/dev/null 2>&1; then
    run=(timeout -k 10 "$JIKU_TIMEOUT" "$JIKU")
  fi
  out="$(mktemp)"; err="$(mktemp)"
  for try in 1 2; do
    # Jiku's background process fetches what it runs on from Maven Central the first
    # time it starts on a machine, and Central refuses runners which ask for the same
    # files at once (the release's builds do). A call which found no process, and
    # could start none, did nothing: it is asked again, whatever it is, after a wait.
    for start in 1 2 3 4 5 6; do
      rc=0
      (cd "$VIEW" && "${run[@]}" "$@" </dev/null) >"$out" 2>"$err" || rc=$?
      [ "$rc" != 0 ] && [ "$start" != 6 ] && grep -q 'daemon failed to start' "$out" "$err" || break
      echo >&"$STORE_ERR" "   note: jiku's background process did not start ($(cat "$out" "$err" | grep -m1 'Exception' | sed 's/^[[:space:]]*//')); trying again in $((start * 20))s"
      sleep $((start * 20))
    done
    if [ "${#run[@]}" -gt 1 ] && { [ "$rc" = 124 ] || [ "$rc" = 137 ]; }; then
      rm -f "$out" "$err"
      store_diagnose
      echo >&"$STORE_ERR" "$PROSCALA_PROG: 'jiku $*' did not finish in ${JIKU_TIMEOUT}s (PROSCALA_JIKU_TIMEOUT), in the view $VIEW; stopping the jiku Java process lets the next call start another"
      exit 1
    fi
    # Jiku's background process can run out of heap: it keeps what it has read for each
    # view it has served, and by default has a quarter of the machine's memory (4 GB on
    # a GitHub runner), which a tool run after another in one process (the release's
    # check, after its targets) fills. From 0.12.1 Jiku holds much less, and when its
    # heap does fill it says that its background process ran out of memory and has
    # been stopped; before that it failed with an OutOfMemoryError or, as often,
    # saying nothing at all. A call which only reads, and fails in any of these ways,
    # is asked once more of a new process; one which writes is not, as it may have
    # half-written.
    [ "$rc" != 0 ] || break
    grep -q 'OutOfMemoryError\|ran out of memory' "$out" "$err" || { [ ! -s "$out" ] && [ ! -s "$err" ]; } || break
    case "${1:-}" in
      export|cat|check) ;;
      *) echo >&"$STORE_ERR" "$PROSCALA_PROG: 'jiku $*' failed (status $rc) as jiku does when its background process is out of memory"; break ;;
    esac
    if [ "$try" = 2 ]; then
      echo >&"$STORE_ERR" "$PROSCALA_PROG: 'jiku $*' failed again (status $rc) in a new background process"
      break
    fi
    echo >&"$STORE_ERR" "   note: 'jiku ${1:-}' failed (status $rc) as jiku does when its background process is out of memory; starting another, and asking again"
    store_restart
    if [ "${1:-}" = export ] && [ -n "${2:-}" ]; then (cd "$VIEW" && rm -rf "$2"); fi
  done
  cat "$out"; cat >&2 "$err"; rm -f "$out" "$err"
  return "$rc"
}

# store_restart — stop Jiku's background process; the next call starts another, with
# an empty heap. Never fails.
store_restart() {
  local state="${XDG_STATE_HOME:-$HOME/.local/state}/jiku" pid="" n=0
  [ ! -f "$state/pid" ] || pid="$(tr -cd '0-9' < "$state/pid")"
  [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null || return 0
  kill "$pid" 2>/dev/null || true
  while kill -0 "$pid" 2>/dev/null && [ "$n" -lt 20 ]; do sleep 0.5; n=$((n + 1)); done
  ! kill -0 "$pid" 2>/dev/null || kill -9 "$pid" 2>/dev/null || true
  return 0
}

# store_diagnose — how Jiku's background process stands, on the tools' stderr: for
# a call which did not finish, or failed for a reason of Jiku's own. Its errors can
# mislead (any exception it does not know is reported as "not supported by the
# filesystem"), so the log, the memory and the threads are shown with them. Never fails.
store_diagnose() {
  local state="${XDG_STATE_HOME:-$HOME/.local/state}/jiku" pid=""
  {
    echo ">> jiku: diagnostics"
    echo "   version: $("$JIKU" --version </dev/null 2>&1 | head -1) (the tools are tested with $(cat "$PROSCALA_ROOT/etc/jiku-version" 2>/dev/null))"
    [ ! -f "$state/pid" ] || pid="$(tr -cd '0-9' < "$state/pid")"
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      echo "   daemon: pid, resident memory (kB), running for, command"
      ps -o pid=,rss=,etime=,args= -p "$pid" | cut -c1-400 | sed 's/^/     /'
    else
      echo "   daemon: not running (pid file: ${pid:-none})"; pid=""
    fi
    if command -v free >/dev/null 2>&1; then echo "   memory (MB):"; free -m | sed 's/^/     /'; fi
    echo "   view: ${VIEW:-none}$([ -z "${VIEW:-}" ] || [ ! -d "$VIEW" ] || echo ", $(du -sk "$VIEW" 2>/dev/null | cut -f1) kB; $(df -Pk "$VIEW" 2>/dev/null | awk 'NR == 2 { print $4 }') kB free")"
    if [ -s "$state/daemon.log" ]; then
      echo "   the last of $state/daemon.log:"; tail -n 60 "$state/daemon.log" | cut -c1-600 | sed 's/^/     /'
    else
      echo "   $state/daemon.log: empty or absent"
    fi
    if [ -n "$pid" ] && command -v jcmd >/dev/null 2>&1; then
      echo "   heap:"; jcmd "$pid" GC.heap_info 2>&1 | head -n 30 | sed 's/^/     /'
      echo "   threads:"; jcmd "$pid" Thread.print 2>&1 | head -n 400 | cut -c1-300 | sed 's/^/     /'
    fi
    echo ">> jiku: end of diagnostics"
  } >&"$STORE_ERR" 2>&1 || true
  return 0
}

# store_fail <message> — die, for a failure of Jiku's own, with the diagnostics
store_fail() { store_diagnose; die "$@"; }

# store_export <patch> <value> <dir> — the documents at a point, into an empty <dir>;
# succeeds only if none of them wants attention there (a hunk which no longer finds
# its lines as they were: stale, in conflict, or without its file)
store_export() {
  rm -rf "$3"
  if o export "$3" "$1" "$2" --strict >/dev/null 2>&1; then mkdir -p "$3"; return 0; fi
  rm -rf "$3"
  o export "$3" "$1" "$2" >/dev/null 2>"$VIEW/export.err" \
    || store_fail "jiku cannot derive the patch $1 at $2: $(cat "$VIEW/export.err")"
  mkdir -p "$3"
  return 1
}

# store_put <patch> <value> <dir> [<jiku checkin option>...] — make the content at a
# point, of every document the store knows or <dir> has, what <dir> has (a document
# <dir> lacks is absent there; PUT_ABSENT may list, one to a line, files of upstream's
# which are to be absent too). Checks in only what differs; PUT_COUNT is how many
# documents did. Fails if Jiku refuses the check-in, with its reasons in
# $VIEW/put.out.
PUT_COUNT=0
store_put() {
  local p="$1" v="$2" src="$3"; shift 3
  local f c changed=() w="$VIEW/work"
  o checkout "$p" "$v" --direct --force >/dev/null 2>"$VIEW/put.err" \
    || store_fail "jiku cannot check out $p at $v: $(cat "$VIEW/put.err")"
  c="$(store_values "$VIEW/.jiku/config.tel" | awk -v n="$v" '$1 == n { print $3 }')"
  store_documents "$VIEW" > "$VIEW/put.docs"
  while IFS= read -r f; do
    if [ -f "$src/$f" ]; then
      if ! cmp -s "$src/$f" "$w/$f"; then
        # A file which is not a document yet, and is as upstream has it, has nothing to
        # check in: no patch up to this one changes it. Checking it in all the same asks
        # Jiku to derive it at every point of the store, once for each patch which is put.
        if [ ! -e "$w/$f" ] && ! grep -qxF -- "$f" "$VIEW/put.docs" \
           && g cat-file blob "$c:$f" 2>/dev/null | cmp -s - "$src/$f"; then continue; fi
        mkdir -p "$(dirname "$w/$f")"; cp "$src/$f" "$w/$f"; changed+=("$f")
      fi
    elif [ -f "$w/$f" ]; then
      rm -f "$w/$f"; changed+=("$f")
    fi
  done < <({ store_documents "$VIEW"; if [ -d "$src" ]; then (cd "$src" && find . -type f | sed 's#^\./##'); fi; } | sort -u)
  # A file of upstream's which no patch has touched is not a document yet, so the loop
  # above did not see it. To take one away it is first taken up, as upstream has it.
  if [ -n "${PUT_ABSENT:-}" ]; then
    while IFS= read -r f; do
      [ -n "$f" ] && [ ! -e "$src/$f" ] && [ ! -e "$w/$f" ] && g cat-file -e "$c:$f" 2>/dev/null || continue
      # one which is a document, and not there, an earlier patch has taken away already
      ! grep -qxF -- "$f" "$VIEW/put.docs" || continue
      mkdir -p "$(dirname "$w/$f")"; g cat-file blob "$c:$f" > "$w/$f"
      o checkin "$f" >"$VIEW/put.out" 2>&1 || return 1
      rm -f "$w/$f"; changed+=("$f")
    done <<< "$PUT_ABSENT"
  fi
  PUT_COUNT="${#changed[@]}"
  if [ "${#changed[@]}" -gt 0 ]; then
    o checkin --remove "$@" "${changed[@]}" >"$VIEW/put.out" 2>&1 || return 1
  fi
  return 0
}
# store_put_or_die <patch> <value> <dir> [<option>...]
store_put_or_die() {
  store_put "$@" || { cat >&2 "$VIEW/put.out"; die "jiku refused to check in $1 at $2"; }
}

# store_confirm <patch> <value> — record that the patch's stale hunks at a point are
# right as they are shown: they are stored there, against the lines upstream now has
store_confirm() {
  o checkout "$1" "$2" --direct --force >/dev/null 2>"$VIEW/put.err" \
    || store_fail "jiku cannot check out $1 at $2: $(cat "$VIEW/put.err")"
  o confirm >"$VIEW/put.out" 2>&1 || { cat >&2 "$VIEW/put.out"; die "jiku could not confirm $1 at $2"; }
}

# store_add_patch <patch> <after> — a new patch in the view's chain, after another (or
# after the root): what followed that one now follows the new one
store_add_patch() {
  local p="$1" after="$2" cfg="$VIEW/.jiku/config.tel" next
  next="$(store_axis "$cfg" "$STORE_PATCH_AXIS" | awk -v a="$after" '$2 == a { print $1 }')"
  o axis value "$STORE_PATCH_AXIS" "$p" "$after" >"$VIEW/put.out" 2>&1 \
    || { cat >&2 "$VIEW/put.out"; die "jiku would not add the patch $p"; }
  [ -n "$next" ] || return 0
  awk -v ax="$STORE_PATCH_AXIS" -v nxt="$next" -v p="$p" '
    /^axis$/       { axis = ""; fresh = 1; print; next }
    /^  name /     { if (fresh) { axis = $2; fresh = 0 } print; next }
    /^    name /   { cur = $2; print; next }
    /^    parent / { if (axis == ax && cur == nxt) print "    parent " p; else print; next }
    { print }' "$cfg" > "$cfg.tmp" && mv "$cfg.tmp" "$cfg"
}

# store_remove_patch <patch> — take a patch out of the view's chain, with all it holds
store_remove_patch() {
  local p="$1" cfg="$VIEW/.jiku/config.tel" parent
  parent="$(store_axis "$cfg" "$STORE_PATCH_AXIS" | awk -v p="$p" '$1 == p { print $2 }')"
  [ -n "$parent" ] && [ "$parent" != - ] || die "'$p' is not a patch of the store"
  awk -v ax="$STORE_PATCH_AXIS" -v p="$p" -v parent="$parent" '
    function emit(   i) { if (n && !(axis == ax && vname == p)) for (i = 1; i <= n; i++) print block[i]; n = 0 }
    /^axis$/       { emit(); axis = ""; fresh = 1; print; next }
    /^  value$/    { emit(); n = 1; block[1] = $0; vname = ""; next }
    /^  [a-z]/     { emit(); if (fresh && $1 == "name") { axis = $2; fresh = 0 } print; next }
    n > 0          { if ($1 == "name") vname = $2
                     if (axis == ax && $1 == "parent" && $2 == p) block[++n] = "    parent " parent; else block[++n] = $0
                     next }
    { print }
    END            { emit() }' "$cfg" > "$cfg.tmp" && mv "$cfg.tmp" "$cfg"
  rm -rf "$VIEW/.jiku/data/$p"
}

# store_lineage <config> <value> — the value and those above it, to the root
store_lineage() {
  store_values "$1" | awk -v v="$2" '{ par[$1] = $2 } END { while (v != "" && v != "-") { print v; v = par[v] } }'
}
# store_has <patch> <lineage-file> — whether the view holds anything for a patch at
# any of those values: if not, the patch does nothing there
store_has() {
  local n
  [ -d "$VIEW/.jiku/data/$1" ] || return 1
  while IFS= read -r n; do [ ! -d "$VIEW/.jiku/data/$1/$n" ] || return 0; done < "$2"
  return 1
}

# --- choosing patches for a target -------------------------------------------------

# store_derive <target> <planfile>
# Derive every patch at <target>, a value of the view.
# Writes "<p>\t<status>\t<detail>" lines to <planfile>, with status one of:
#   plain     the patch is there, every hunk of it finding its lines as they were
#   stale     it is there, but upstream changed lines it changes or sits beside: what
#             it does there wants a person's eye (as a three-way merge did)
#   out       the patch's bounds exclude the target (detail: the bound)
#   missing   in range, but the store has nothing for it at the target
# STORE_PRE[<p>] / STORE_POST[<p>] are the git trees before and after each patch, and
# STORE_TREE the last. A patch which is out has the tree before it: if what the store
# holds says otherwise (upstream moved beneath the bound's cancelling hunks), the view
# is put right, and the detail says so.
declare -gA STORE_PRE=() STORE_POST=()
STORE_TREE=""
store_derive() {
  local t="$1" plan="$2" v p r idx before prev tree st detail f clean docs n
  local -a pending
  local -A mode=()
  v="${VIEW_NAME[$t]}"
  STORE_PRE=() STORE_POST=()
  idx="$VIEW/index"
  rm -f "$idx"
  GIT_INDEX_FILE="$idx" g read-tree "$t"
  docs="$VIEW/documents"; store_documents "$VIEW" > "$docs"
  while IFS=$'\t' read -r n f; do mode[$f]="$n"; done < <(g ls-tree -r "$t" \
    | awk -F'\t' 'NR == FNR { doc[$0] = 1; next } ($2 in doc) { split($1, a, " "); print a[1] "\t" $2 }' "$docs" -)
  prev="$(g rev-parse "$t^{tree}")"
  # every patch at once: Jiku derives the chain in one call, writing for each patch
  # only the documents it changes, and saying which patches want attention
  store_along "$v"
  # The index takes each patch's changes in turn. Those of a patch which is passed
  # over (and the documents as they are before any patch, which Jiku writes with
  # their last lines ended) wait for the next patch which is not.
  before="$(store_root_patch "$VIEW/.jiku/config.tel")"; pending=("$before")
  store_lineage "$VIEW/.jiku/config.tel" "$v" > "$VIEW/lineage"
  : > "$plan"
  while IFS= read -r p; do
    r="$(in_range "$p" "$t")"
    if ! store_has "$p" "$VIEW/lineage"; then
      # nothing of the patch reaches this commit
      if [ "$r" = in ]; then st=missing; detail="-"; else st=out; detail="$r"; fi
      STORE_PRE[$p]="$prev"; STORE_POST[$p]="$prev"
      printf '%s\t%s\t%s\n' "$p" "$st" "$detail" >> "$plan"
      pending+=("$p")
      continue
    fi
    pending+=("$p")
    if grep -qxF -- "$p" "$VIEW/along.wanting"; then clean=0; else clean=1; fi
    tree="$(store_index "$idx" "${pending[@]}")"
    detail="-"
    if [ "$r" != in ]; then
      st=out; detail="$r"
      if [ "$tree" != "$prev" ]; then
        # the patch is made to leave everything as the patch before it has it
        rm -rf "$VIEW/before"
        o export "$VIEW/before" "$before" "$v" >/dev/null 2>"$VIEW/export.err" \
          || store_fail "jiku cannot derive the patch $before at $v: $(cat "$VIEW/export.err")"
        mkdir -p "$VIEW/before"
        store_put_or_die "$p" "$v" "$VIEW/before"
        rm -rf "$VIEW/before"
        store_along "$v"
        GIT_INDEX_FILE="$idx" g read-tree "$prev"
        tree="$(store_index "$idx" "${pending[@]}")"
        [ "$tree" = "$prev" ] || die "cannot make the patch $p absent at $t, as its bound ($r) says it is"
        detail="$r (not so in the store at this commit: put right in the view)"
      fi
    elif [ "$tree" = "$prev" ]; then st=missing
    elif [ "$clean" = 1 ]; then st=plain
    else st=stale
    fi
    STORE_PRE[$p]="$prev"; STORE_POST[$p]="$tree"
    printf '%s\t%s\t%s\n' "$p" "$st" "$detail" >> "$plan"
    prev="$tree"
    before="$p"; pending=()
  done < <(store_patches "$VIEW/.jiku/config.tel")
  STORE_TREE="$prev"
  return 0
}

# store_along <value> — what every patch changes at a value, in one call: under
# $VIEW/along/<patch>, the documents which differ after the patch from what they were
# after the one before it (under the root's, every document, as it is before any
# patch); in $VIEW/along.removed, "<patch>\t<document>" for each document a patch
# takes away; and in $VIEW/along.wanting, each patch at which some document wants
# attention. A patch which changes nothing has no directory. Needs Jiku 0.10.0.
store_along() {
  rm -rf "$VIEW/along"
  o export "$VIEW/along" "$1" --along "$STORE_PATCH_AXIS" --changes >"$VIEW/along.out" 2>"$VIEW/export.err" \
    || store_fail "jiku cannot derive the patches at $1: $(cat "$VIEW/export.err"; [ -s "$VIEW/export.err" ] || tail -n 5 "$VIEW/along.out")"
  sed -n -E 's/^  removed  ([^ ]+)  (.*)$/\1\t\2/p' "$VIEW/along.out" > "$VIEW/along.removed"
  sed -n -E 's/^Exported [0-9]+ documents? at ([^ ]+) to .*; [0-9]+ documents? wants? attention there$/\1/p' \
    "$VIEW/along.out" > "$VIEW/along.wanting"
}

# store_plan <target> <planfile> — the same, in a new view (left in VIEW)
store_plan() {
  store_view "$1"
  store_derive "$1" "$2"
}

# store_index <index> <patch>... — make the index have what each of the patches
# changes, in turn, as store_along left it; prints the tree
store_index() {
  local idx="$1" p dir; shift
  for p in "$@"; do
    dir="$VIEW/along/$p"
    if [ -d "$dir" ]; then
      (cd "$dir" && find . -type f | sed 's#^\./##' | sort) > "$idx.have"
      paste <(sed "s#^#$dir/#" "$idx.have" | g hash-object -w --no-filters --stdin-paths) "$idx.have" | while IFS=$'\t' read -r h f; do
        printf '%s %s\t%s\n' "${mode[$f]:-100644}" "$h" "$f"
      done
    fi
    awk -F'\t' -v p="$p" '$1 == p { printf "0 0000000000000000000000000000000000000000\t%s\n", $2 }' "$VIEW/along.removed"
  done | GIT_INDEX_FILE="$idx" g update-index --index-info
  GIT_INDEX_FILE="$idx" g write-tree
}

plan_count() { awk -F'\t' -v s="$2" '$2 == s' "$1" | wc -l | tr -d ' '; }
plan_names() { awk -F'\t' -v s="$2" '$2 == s { print $1 }' "$1" | tr '\n' ' '; }

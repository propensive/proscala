#!/usr/bin/env bash
# Probe one test suite under CC with a single-shot compile of its test sources against a
# freshly-captured CC classpath (the only trustworthy compile signal — see rep/DECISIONS.md).
#
#   rep/probe-suite.sh <module> [scalac]        (default: rep/toolchain.sh)
#
# Prints "<module> GREEN" or "<module> RED" (first errors to rep/_probe/<module>.log). The module
# is Soundness's, in the checkout named by SOUNDNESS_HOME, or else in `soundness` beside this
# repository; its sources are compiled from the root of that checkout.
set -uo pipefail
cd "$(dirname "$0")/.."
root=$PWD
soundness=${SOUNDNESS_HOME:-$root/../soundness}
mod="$1"
scalac="${2:-rep/toolchain.sh}"
[[ "$scalac" == */* && "$scalac" != /* ]] && scalac="$root/$scalac"
dir="$root/rep/_probe/$mod"
mkdir -p "$dir"

if [[ ! -f "$dir/cp.txt" ]]; then
  rep/capture-classpath.sh "_probe/$mod" "$mod" >/dev/null 2>&1 || { echo "$mod CAPTURE-FAILURE"; exit 2; }
fi

out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
(cd "$soundness" && python3 - "$mod" "$dir" "$out") <<'PY'
import sys, glob
mod, dir, out = sys.argv[1:4]
opts = open(f'{dir}/opts.txt').read().splitlines()
cp = open(f'{dir}/cp.txt').read().strip()
srcs = sorted(glob.glob(f'lib/{mod}/src/test/**/*.scala', recursive=True))
args = opts + ['-classpath', cp, '-d', out] + srcs
open(f'{dir}/args.txt','w').write('\n'.join('"%s"'%a.replace('"','\\"') for a in args)+'\n')
PY

if (cd "$soundness" && "$scalac" "@$dir/args.txt") > "$dir/compile.log" 2>&1; then
  echo "$mod GREEN"
else
  echo "$mod RED"
  grep -aE "^-- |Error" "$dir/compile.log" | head -6 | sed 's/^/    /'
fi

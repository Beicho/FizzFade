#!/usr/bin/env bash
set -euo pipefail
project_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
# Three passes over the same tests: 21.6.0 (H2/I2, c3, k3, X, A0), 21.8.0 (G2/H2, c3, k3, X, A0),
# and 22.x (M2/N2, i3, p3, Z, D0). Each pass compiles its own fixture set.
python3 - "$project_dir" <<'PY'
from pathlib import Path
import sys
project = Path(sys.argv[1])
names = ['HostBridge', 'MixManager', 'MixSession', 'MixConfig', 'MediaEligibility', 'PcmProbe', 'AudioSignals', 'NativePcm', 'BeatGrid', 'BeatMatch', 'IntroAnalyzer', 'TempoRecovery']
sources = [project/'app/src/main/java/io/github/qishui/automix'/f'{name}.java' for name in names]
sources += [project/'tests/HostIntegrationTest.java', project/'tests/NativePcmTest.java']
legacy = sorted((project/'tests/fixtures').rglob('*.java'))
f218 = sorted((project/'tests/fixtures-21.8.0').rglob('*.java'))
f22x = sorted((project/'tests/fixtures-22.x').rglob('*.java'))

variants = {
    'host-tests': legacy,
    'host-tests-21.8.0': [p for p in legacy if p.relative_to(project/'tests/fixtures') not in {q.relative_to(project/'tests/fixtures-21.8.0') for q in f218}] + f218,
    'host-tests-22.x': [p for p in legacy if p.relative_to(project/'tests/fixtures') not in {q.relative_to(project/'tests/fixtures-22.x') for q in f22x}] + f22x,
}
for variant, fixtures in variants.items():
    build = project/'build'/variant
    build.mkdir(parents=True, exist_ok=True)
    (build/'sources.txt').write_text('\n'.join('"' + str(path) + '"' for path in fixtures + sources))
PY
for variant in host-tests host-tests-21.8.0 host-tests-22.x; do
    build="$project_dir/build/$variant"
    "${JAVA_HOME:?Set JAVA_HOME}/bin/javac" --release 8 -encoding UTF-8 -d "$build" @"$build/sources.txt"
    "$JAVA_HOME/bin/java" -XX:ActiveProcessorCount=2 -cp "$build" io.github.qishui.automix.HostIntegrationTest
done

"$JAVA_HOME/bin/java" -XX:ActiveProcessorCount=2 -cp "$project_dir/build/host-tests" io.github.qishui.automix.NativePcmTest

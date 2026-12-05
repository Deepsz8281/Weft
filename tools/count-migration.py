"""Count the paired, compile-checked Java examples used in the Fabric -> Weft migration guide."""

from collections import Counter
from pathlib import Path
import re


ROOT = Path(__file__).resolve().parents[1] / "docs/migration"


def count(side):
    totals = Counter()
    for path in sorted((ROOT / side).glob("*.java")):
        case = None
        for line in path.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            start = re.fullmatch(r"// measure: ([a-z]+)", line)
            if start:
                assert case is None, (path, line)
                case = start[1]
            elif line == "// end measure":
                assert case is not None, path
                case = None
            elif case and line and not line.startswith("//"):
                totals[case] += 1
        assert case is None, path
    return totals


if __name__ == "__main__":
    fabric, weft = count("fabric"), count("weft")
    assert fabric and fabric.keys() == weft.keys()
    for case in fabric:
        print(f"{case}: {fabric[case]} -> {weft[case]}")
    before, after = fabric.total(), weft.total()
    print(f"total: {before} -> {after} ({(before - after) / before:.1%} fewer)")

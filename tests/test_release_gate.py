"""The release gate: a version ships only if the emulator run tested this exact app code and passed."""
import importlib.util
from pathlib import Path

spec = importlib.util.spec_from_file_location("release_gate", Path(__file__).resolve().parent.parent / "tools/release_gate.py")
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)

GOOD_STABILITY = """[home] events finished=True running=True problems=0
[classic] events finished=True running=True problems=0
handled launch/update errors: 1
crash.txt: empty
"""
TREES = "android=abc ryzer=def"
GOOD_PERF = "PERF blades=2.4 classic=3.9 pocketwave=2.1 snaprow=2.0 classicduo=2.2 arcade=2.3 twinlens=3.8"


def test_passes_when_everything_is_fine():
    assert gate.problems(GOOD_PERF, GOOD_STABILITY, TREES, TREES) == []


def test_slow_blades_fails():
    assert any("slower" in p for p in gate.problems(GOOD_PERF.replace("blades=2.4", "blades=5.0"), GOOD_STABILITY, TREES, TREES))


def test_one_slow_home_is_named():
    found = gate.problems("PERF blades=2 classic=3 pocketwave=5 snaprow=2 classicduo=2 arcade=2 twinlens=2", GOOD_STABILITY, TREES, TREES)
    assert len(found) == 1 and "pocketwave" in found[0]


def test_an_untimed_home_fails():
    found = gate.problems(GOOD_PERF.replace(" arcade=2.3", ""), GOOD_STABILITY, TREES, TREES)
    assert len(found) == 1 and "arcade" in found[0]


def test_skipped_perf_fails():
    assert gate.problems("PERF skipped: a screen is open over Home", GOOD_STABILITY, TREES, TREES)


def test_crash_fails():
    bad = GOOD_STABILITY.replace("crash.txt: empty", "crash.txt: \njava.lang.IllegalStateException")
    assert any("crash" in p for p in gate.problems(GOOD_PERF, bad, TREES, TREES))


def test_monkey_problem_fails():
    bad = GOOD_STABILITY.replace("[classic] events finished=True running=True problems=0",
                                 "[classic] events finished=True running=False problems=2")
    assert len(gate.problems(GOOD_PERF, bad, TREES, TREES)) >= 2


def test_untested_code_fails():
    assert any("tested" in p for p in gate.problems(GOOD_PERF, GOOD_STABILITY, TREES, "android=xyz ryzer=def"))

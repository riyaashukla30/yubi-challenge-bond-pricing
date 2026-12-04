#!/bin/sh
# Cross-checks 3000 random bonds against QuantLib. Needs JDK 21 and Python 3. Run from the repo root.
set -e
out=$(mktemp -d)
javac -d "$out" src/main/java/com/riya/bond/core/*.java verification/Probe.java
java -cp "$out" Probe > "$out/ours.csv"
pip install -q -r verification/requirements.txt
python3 verification/compare_quantlib.py "$out/ours.csv"

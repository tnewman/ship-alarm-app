#!/usr/bin/env python3
"""Build all three sounds."""
import subprocess
import sys
from pathlib import Path

for script in ("thunk.py", "ring.py", "alarm.py"):
    subprocess.run([sys.executable, str(Path(__file__).resolve().parent / script)], check=True)

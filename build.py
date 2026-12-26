"""CLI entrypoint delegating to source-build.py."""
from __future__ import annotations

import runpy
from pathlib import Path

runpy.run_path(str(Path(__file__).resolve().with_name("source-build.py")), run_name="__main__")

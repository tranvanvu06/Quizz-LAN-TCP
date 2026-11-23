#!/usr/bin/env python3
"""Compatibility entry point: v1 wire tests have been replaced by the v2 reactor suite."""
import runpy
from pathlib import Path
runpy.run_path(str(Path(__file__).with_name('verify-stage2.py')),run_name='__main__')

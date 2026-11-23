#!/usr/bin/env python3
"""Run the copied-data GUI rehearsal only after restore, V002 and explicit DEMO provisioning.
Never creates/resets schemas; requires an existing private QuizzCopy_* rehearsal directory.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
from datetime import datetime
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parent.parent

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--directory',required=True,type=Path)
    args=parser.parse_args();directory=args.directory.resolve()
    metadata=json.loads((directory/'rehearsal.json').read_text())
    catalog=metadata['catalog'];config=Path(metadata['copyConfig']).resolve()
    if not re.fullmatch(r'QuizzCopy_[A-Za-z0-9_]+',catalog) or config.parent!=directory:
        raise SystemExit('COPY metadata/config scope mismatch.')
    values={}
    for line in config.read_text().splitlines():
        if '=' in line:
            key,value=line.split('=',1);values[key.strip()]=value.strip()
    endpoint=urlparse(values.get('db.url','').removeprefix('jdbc:'))
    if endpoint.hostname!='127.0.0.1' or endpoint.path!='/'+catalog:
        raise SystemExit('COPY endpoint guard refused; no Java process was started.')
    if not os.environ.get('DISPLAY'):raise SystemExit('A real desktop DISPLAY is required.')
    if not (directory/'demo-scope.json').exists() or not (directory/'copy-demo-accounts.json').exists():
        raise SystemExit('Verified scope and private COMMITTED account file are required.')
    env=os.environ.copy()
    for key in ['QUIZZ_DB_URL','QUIZZ_DB_USER','QUIZZ_DB_PASSWORD','QUIZZ_TEST_DB_URL','QUIZZ_TEST_DB_USER','QUIZZ_TEST_DB_PASSWORD',
                'QUIZZ_GUI_TEST','QUIZZ_WORKSPACE_READONLY_TEST','JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS']:
        env.pop(key,None)
    env.update(QUIZZ_CONFIG=str(config),QUIZZ_COPY_GUI_TEST='true',QUIZZ_COPY_DIRECTORY=str(directory))
    logfile=directory/('copy-gui-maven-'+datetime.now().strftime('%Y%m%d-%H%M%S-%f')+'.log')
    with logfile.open('w') as output:
        logfile.chmod(0o600)
        result=subprocess.run(['mvn','-o','test','-Dtest=copy.CopyGuiRehearsalTest,copy.CopyScopeSafetyTest','-Dsurefire.failIfNoSpecifiedTests=false'],cwd=ROOT,env=env,stdout=output,stderr=subprocess.STDOUT)
    print(f'COPY GUI rehearsal exit={result.returncode}; private log={logfile}')
    raise SystemExit(result.returncode)

if __name__=='__main__':main()

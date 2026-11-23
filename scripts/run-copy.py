#!/usr/bin/env python3
"""Open a normal Quizz GUI against an existing verified QuizzCopy_* configuration.
Does not create databases, migrate, seed or provision accounts.
"""
import argparse
from datetime import datetime
import json
import os
from pathlib import Path
import re
import subprocess
from urllib.parse import urlparse

ROOT=Path(__file__).resolve().parent.parent

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--directory',required=True,type=Path)
    parser.add_argument('--app',required=True,choices=['server','client'])
    args=parser.parse_args();directory=args.directory.resolve()
    metadata=json.loads((directory/'rehearsal.json').read_text())
    catalog=metadata['catalog'];config=Path(metadata['copyConfig']).resolve()
    if not re.fullmatch(r'QuizzCopy_[A-Za-z0-9_]+',catalog) or config.parent!=directory:
        raise SystemExit('COPY configuration scope refused.')
    values={}
    for line in config.read_text().splitlines():
        if '=' in line:
            key,value=line.split('=',1);values[key.strip()]=value.strip()
    endpoint=urlparse(values.get('db.url','').removeprefix('jdbc:'))
    if endpoint.hostname!='127.0.0.1' or endpoint.path!='/'+catalog or endpoint.port!=metadata['port']:
        raise SystemExit('COPY endpoint refused.')
    env=os.environ.copy()
    for key in list(env):
        if key.startswith(('QUIZZ_DB_','QUIZZ_TEST_DB_')) or key in [
            'QUIZZ_CONFIG','QUIZZ_GUI_TEST','QUIZZ_COPY_GUI_TEST','QUIZZ_COPY_DIRECTORY',
            'QUIZZ_WORKSPACE_READONLY_TEST','QUIZZ_DEMO_GUI_TEST','JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS']:
            env.pop(key,None)
    if not env.get('DISPLAY'):raise SystemExit('A desktop DISPLAY is required.')
    module='QuizzServer' if args.app=='server' else 'QuizzClient'
    jar=ROOT/module/'bin'/(module+'.jar')
    if not jar.is_file():raise SystemExit('Build both modules before opening the GUI.')
    if args.app=='server':env['QUIZZ_CONFIG']=str(config)
    data=directory/'manual-client-data';data.mkdir(mode=0o700,exist_ok=True);data.chmod(0o700)
    log=directory/(args.app+'-manual-'+datetime.now().strftime('%Y%m%d-%H%M%S-%f')+'.log')
    print(f'Opening {module}; COPY={catalog}, MySQL port={metadata["port"]}. Private log: {log}',flush=True)
    with log.open('x') as output:
        log.chmod(0o600)
        try:
            result=subprocess.run(['java','-Dquizz.client.dataDir='+str(data),'-jar',str(jar)],cwd=ROOT,env=env,stdout=output,stderr=subprocess.STDOUT)
        except KeyboardInterrupt:
            return
    if result.returncode:raise SystemExit(f'GUI exited with code {result.returncode}; inspect its private log locally.')

if __name__=='__main__':main()

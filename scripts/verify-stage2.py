#!/usr/bin/env python3
"""Run phase-2 tests against a NEW isolated mysqld using already-installed tools.

Never connects to the user's MySQL instance. Does not install software or reset data.
The temporary data directory and build logs remain available for inspection.
"""
import argparse
import os
import re
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import tempfile
import time

ROOT = Path(__file__).resolve().parent.parent


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gui', action='store_true', help='also open JavaFX windows on the current display')
    parser.add_argument('--online', action='store_true', help='allow Maven to resolve uncached dependencies')
    parser.add_argument('--demo', action='store_true', help='prepare a NEW temporary DEMO database and leave normal GUIs open until Enter/Ctrl+C')
    parser.add_argument('--directory',type=Path,help='existing private durable directory for new test artifacts')
    parser.add_argument('--phase',choices=['all','core','gui'],default='all',help='run core tests or just the GUI regression after core has passed')
    parser.add_argument('--bounded-memory',action='store_true',help='512 MiB Maven, 384 MiB test fork, 256 MiB child JVM heaps; sequential execution')
    parser.add_argument('--instance-admin',type=Path,help='reuse the existing local COPY instance at3310; private mysql client file; create only a NEW QuizzTest catalog')
    parser.add_argument('--gui-case',choices=['integration.ServerV2GuiTest','integration.SuspendedGuiStateTest'],default='integration.ServerV2GuiTest')
    args = parser.parse_args()
    if args.phase=='gui':args.gui=True
    if args.phase=='core':args.gui=False
    if args.demo: args.gui=True
    for executable in ['mysqld', 'mysql', 'mysqladmin', 'mvn']:
        if not shutil.which(executable):
            raise SystemExit(f'Required existing executable is unavailable: {executable}')
    if args.gui and not os.environ.get('DISPLAY'):
        raise SystemExit('--gui needs an existing DISPLAY. No virtual display software is installed by this script.')
    directory = Path(tempfile.mkdtemp(prefix='quizz-stage2-',dir=args.directory.resolve() if args.directory else None));directory.chmod(0o700)
    data = directory / 'data'
    unix_socket = str(directory / 'mysql.sock')
    with socket.socket() as reservation:
        reservation.bind(('127.0.0.1', 0))
        port = reservation.getsockname()[1]
    print(f'Isolated test artifacts: {directory}', flush=True)
    server=None
    shared_password=None
    if args.instance_admin:
        values={}
        for line in args.instance_admin.read_text().splitlines():
            if '=' in line:
                key,value=line.split('=',1);values[key.strip()]=value.strip()
        if values.get('user')!='root' or not values.get('socket') or not values.get('password'):
            raise SystemExit('A private COPY admin socket file is required; no server was started.')
        mysql=['mysql','--defaults-extra-file='+str(args.instance_admin.resolve()),'--batch']
        checked=subprocess.run(mysql+['--skip-column-names','-e','SELECT @@port;'],capture_output=True,text=True)
        if checked.returncode or checked.stdout.strip()!='3310':
            raise SystemExit('Existing instance guard refused: expected COPY port3310; production was not used.')
        port=3310;shared_password=values['password']
    else:
        initialized = subprocess.run([
            'mysqld', '--no-defaults', '--initialize-insecure', f'--datadir={data}',
            f'--log-error={directory / "initialize.log"}', '--mysqlx=OFF'
        ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        if initialized.returncode:
            raise SystemExit('Temporary MySQL initialization failed; inspect initialize.log in the artifacts directory.')
        server = subprocess.Popen([
            'mysqld', '--no-defaults', f'--datadir={data}', f'--socket={unix_socket}',
            '--bind-address=127.0.0.1', f'--port={port}', '--mysqlx=OFF', '--skip-log-bin',
            f'--pid-file={directory / "mysql.pid"}', f'--log-error={directory / "mysql.log"}'
        ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        mysql = ['mysql', '--no-defaults', '--protocol=SOCKET', f'--socket={unix_socket}', '-uroot', '--batch']
    try:
        for _ in range(100):
            if server is not None and server.poll() is not None:
                raise RuntimeError('Temporary MySQL exited; inspect mysql.log.')
            probe = subprocess.run(mysql + ['-e', 'SELECT 1'], capture_output=True)
            if probe.returncode == 0:
                break
            time.sleep(0.1)
        else:
            raise RuntimeError('Temporary MySQL startup timed out.')
        name = 'QuizzTest_stage2_' + secrets.token_hex(6)
        password = shared_password or secrets.token_hex(24)
        test_user='root' if shared_password else 'quizz_test'
        setup=f'CREATE DATABASE `{name}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;\n'
        if not shared_password:
            setup+=(f"CREATE USER 'quizz_test'@'127.0.0.1' IDENTIFIED BY '{password}';\n"
                    f"GRANT ALL PRIVILEGES ON `{name}`.* TO 'quizz_test'@'127.0.0.1';\n")
        provision = subprocess.run(mysql, input=setup, text=True, capture_output=True)
        if provision.returncode:
            raise RuntimeError('Cannot provision the isolated test schema/user.')
        env = os.environ.copy()
        env.pop("QUIZZ_DEMO_GUI_TEST", None)
        env.pop("QUIZZ_WORKSPACE_READONLY_TEST", None)
        env.pop("QUIZZ_COPY_GUI_TEST", None)
        env.pop("QUIZZ_COPY_DIRECTORY", None)
        env["QUIZZ_SUSPENDED_GUI_TEST"]="true" if args.phase=="gui" and args.gui_case=="integration.SuspendedGuiStateTest" else "false"
        env.pop("QUIZZ_PRODUCTION_ACCEPTANCE", None)
        env.pop("QUIZZ_PRODUCTION_DIRECTORY", None)
        for key in ['JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS']:env.pop(key,None)
        if args.bounded_memory:
            env['MAVEN_OPTS']='-Xmx512m'
            env['JDK_JAVA_OPTIONS']='-Xmx256m' 
        env.update(QUIZZ_TEST_DB_URL=f'jdbc:mysql://127.0.0.1:{port}/{name}?allowPublicKeyRetrieval=true&useSSL=false',
                   QUIZZ_TEST_DB_USER=test_user, QUIZZ_TEST_DB_PASSWORD=password,
                   QUIZZ_GUI_TEST='true' if args.gui else 'false')
        # The shared module is built in the same reactor; no local install step is needed.
        env.update(QUIZZ_DB_URL=env['QUIZZ_TEST_DB_URL'], QUIZZ_DB_USER=env['QUIZZ_TEST_DB_USER'], QUIZZ_DB_PASSWORD=password)
        env['QUIZZ_CONFIG']=str(directory / 'unused.properties')
        # Actual configuration file avoids depending on any Server/Client credential file in the workspace.
        config=directory / 'server.properties'
        config.write_text('db.url='+env['QUIZZ_TEST_DB_URL']+'\ndb.user='+test_user+'\ndb.password='+password+'\n')
        config.chmod(0o600);env['QUIZZ_CONFIG']=str(config)
        logfile=directory / 'reactor-build.log'
        command=['mvn']+([] if args.online else ['-o'])+(['package','-DskipTests'] if args.demo else ['verify'])
        if args.phase=='gui':command+=['-Dtest='+args.gui_case,'-Dsurefire.failIfNoSpecifiedTests=false']
        if args.bounded_memory:command+=['-DargLine=-Xmx384m','-DforkCount=1']
        with logfile.open('w') as output:
            logfile.chmod(0o600)
            result=subprocess.run(command,cwd=ROOT,env=env,stdout=output,stderr=subprocess.STDOUT)
        for line in logfile.read_text().splitlines():
            if any(marker in re.sub(r'\x1b\[[0-9;]*m','',line) for marker in ['Tests run:','BUILD SUCCESS','BUILD FAILURE','[ERROR]']):
                print(line,flush=True)
        if result.returncode:raise RuntimeError(f'Reactor failed; inspect {logfile}.')
        if args.demo:
            prepare_log=directory / 'demo-prepare.log'
            with prepare_log.open('w') as output:
                prepared=subprocess.run(['java','-cp',str(ROOT / 'QuizzServer/bin/QuizzServer.jar'),'tools.PrepareTestDemo',
                    '--schema',str(ROOT / 'QuizzServer/src/test/resources/schema.sql'),'--directory',str(directory)],cwd=ROOT,env=env,stdout=output,stderr=subprocess.STDOUT)
            if prepared.returncode:raise RuntimeError(f'Demo preparation failed; inspect {prepare_log}.')
            print(f'DEMO ready on a separate MySQL port {port}; QuizzDB was not used.',flush=True)
            print(f'Private Server config: {config}',flush=True)
            print(f'Private workspace access file: {directory / "workspace-access.txt"}',flush=True)
            print(f'Private DEMO account file: {directory / "demo-accounts.csv"}',flush=True)
            applications=[]
            try:
                for module in ['QuizzServer','QuizzClient']:
                    with (directory / f'{module}-demo.log').open('w') as output:
                        applications.append(subprocess.Popen(['java',f'-Dquizz.client.dataDir={directory / "client-data"}', '-jar',str(ROOT / module / 'bin' / (module+'.jar'))],cwd=ROOT,env=env,stdout=output,stderr=subprocess.STDOUT))
                print('Choose DHSG, enter your proctor display name and the private workspace PIN; open a DEMO exam on a FREE TCP port (e.g. 2001), then Start time. Press Enter or Ctrl+C here to stop this temporary demo.',flush=True)
                try:input()
                except (EOFError,KeyboardInterrupt):pass
            finally:
                for application in applications:application.terminate()
                for application in applications:
                    try:application.wait(timeout=5)
                    except subprocess.TimeoutExpired:application.kill();application.wait(timeout=5)
            return
        if args.gui:
            # Exercise the documented executable JAR and external configuration, not just test classpaths.
            config = directory / 'server.properties'
            config.write_text('db.url=' + env['QUIZZ_TEST_DB_URL'] + '\ndb.user=' + test_user + '\ndb.password=' + password + '\n')
            config.chmod(0o600)
            jar_env = env.copy()
            for key in ['QUIZZ_DB_URL', 'QUIZZ_DB_USER', 'QUIZZ_DB_PASSWORD']:
                jar_env.pop(key, None)
            jar_env['QUIZZ_CONFIG'] = str(config)
            jar_log = directory / 'server-jar-startup.log'
            with jar_log.open('w') as output:
                application = subprocess.Popen(['java', '-jar', str(ROOT / 'QuizzServer/bin/QuizzServer.jar')],
                                               cwd=ROOT, env=jar_env, stdout=output, stderr=subprocess.STDOUT)
                try:
                    time.sleep(3)
                    if application.poll() is not None:
                        raise RuntimeError('Packaged Server exited during startup.')
                finally:
                    application.terminate()
                    try:
                        application.wait(timeout=5)
                    except subprocess.TimeoutExpired:
                        application.kill()
                        application.wait(timeout=5)
            startup = jar_log.read_text()
            if re.search(r'Exception|Database operation failed', startup):
                raise RuntimeError('Packaged Server startup failed; inspect server-jar-startup.log.')
            print('Server executable JAR: GUI startup and external JDBC configuration passed.', flush=True)
        print('Verification completed; QuizzDB was not used. '+('Existing COPY instance remains running.' if shared_password else 'Isolated MySQL will now stop.'),flush=True)
    finally:
        if server is not None:
            subprocess.run(['mysqladmin', '--no-defaults', '--protocol=SOCKET', f'--socket={unix_socket}',
                            '-uroot', 'shutdown'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=10)
            try:
                server.wait(timeout=10)
            except subprocess.TimeoutExpired:
                server.terminate()
                server.wait(timeout=10)


if __name__ == '__main__':
    main()

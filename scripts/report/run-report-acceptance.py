#!/usr/bin/env python3
"""Fresh isolated MySQL only. No production configuration is read or reused.
Build from repository root first: mvn -DskipTests package
Run: python3 scripts/report/run-report-acceptance.py --output /absolute/private/new-directory
Outputs under evidence/ are shareable DEMO data. All other files remain private.
"""
from pathlib import Path
import argparse,json,os,secrets,shutil,socket,subprocess,time
p=argparse.ArgumentParser();p.add_argument('--output',required=True,type=Path);args=p.parse_args()
root=Path(__file__).resolve().parents[2];directory=args.output.expanduser().absolute()
if directory.exists() or directory==root or root in directory.parents:
 raise SystemExit('Use a NEW directory outside the source repository.')
for executable in ['mysqld','mysql','java','javac']:
 if not shutil.which(executable):raise SystemExit('Missing prerequisite: '+executable+'; no software is installed automatically.')
jar=root/'QuizzServer/bin/QuizzServer.jar'
if not jar.is_file():raise SystemExit('Build the Maven reactor first.')
directory.mkdir(parents=True,mode=0o700);directory.chmod(0o700);env=os.environ.copy()
for key in list(env):
 if key.startswith('QUIZZ_') or key in ['JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS']:env.pop(key,None)
def run(command,**kw):
 result=subprocess.run(command,capture_output=True,**kw)
 if result.returncode:raise RuntimeError('Command failed: '+Path(command[0]).name+'; private directory retained; no secrets printed.')
 return result
with socket.socket() as sock:sock.bind(('127.0.0.1',0));port=sock.getsockname()[1]
server=None
try:
 run(['mysqld','--no-defaults','--initialize-insecure',f'--datadir={directory/"data"}',f'--log-error={directory/"initialize.log"}','--mysqlx=OFF'])
 log=(directory/'mysql-process.log').open('wb')
 server=subprocess.Popen(['mysqld','--no-defaults',f'--datadir={directory/"data"}',f'--socket={directory/"mysql.sock"}','--bind-address=127.0.0.1',f'--port={port}','--mysqlx=OFF','--skip-log-bin','--innodb-buffer-pool-size=128M',f'--pid-file={directory/"mysql.pid"}',f'--log-error={directory/"mysql.log"}'],stdout=log,stderr=log)
 mysql=['mysql','--no-defaults','--protocol=SOCKET',f'--socket={directory/"mysql.sock"}','-uroot','--batch']
 for _ in range(150):
  if subprocess.run(mysql+['-e','SELECT 1'],capture_output=True).returncode==0:break
  if server.poll() is not None:raise RuntimeError('Private MySQL stopped before ready.')
  time.sleep(.2)
 else:raise RuntimeError('Private MySQL startup timed out.')
 catalog='QuizzTest_final_'+secrets.token_hex(4);password=secrets.token_hex(24)
 run(mysql,input=f"CREATE DATABASE `{catalog}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE USER 'quizz_report'@'127.0.0.1' IDENTIFIED BY '{password}'; GRANT ALL ON `{catalog}`.* TO 'quizz_report'@'127.0.0.1';",text=True)
 config=directory/'server.properties';config.write_text(f'db.url=jdbc:mysql://127.0.0.1:{port}/{catalog}?allowPublicKeyRetrieval=true&useSSL=false\ndb.user=quizz_report\ndb.password={password}\n');config.chmod(0o600);env['QUIZZ_CONFIG']=str(config)
 prepared=run(['java','-Xmx384m','-cp',str(jar),'tools.PrepareTestDemo','--schema',str(root/'QuizzServer/src/test/resources/schema.sql'),'--directory',str(directory)],env=env,cwd=root)
 (directory/'prepare.log').write_bytes(prepared.stdout+prepared.stderr)
 classes=directory/'classes';classes.mkdir();run(['javac','-cp',str(jar),'-d',str(classes),str(root/'scripts/report/ReportAcceptance.java')])
 evidence=directory/'evidence';evidence.mkdir()
 with (evidence/'acceptance.log').open('wb') as log:
  completed=subprocess.run(['java','-Xmx512m','-Dquizz.socket.maxReaders=24','-cp',str(classes)+os.pathsep+str(jar),'report.ReportAcceptance',str(directory),str(evidence)],cwd=root,env=env,stdout=log,stderr=log)
 if completed.returncode:raise RuntimeError('Acceptance incomplete/failed; inspect private evidence, never treat invocation as success.')
 print('Acceptance completed on a fresh isolated DEMO. Share only evidence/. Private files:',directory)
finally:
 if server is not None:
  server.terminate()
  try:server.wait(timeout=25)
  except subprocess.TimeoutExpired:raise RuntimeError('Own MySQL shutdown pending; inspect its PID, do not remove its data directory.')

#!/usr/bin/env python3
"""New private MySQL only; Server/Common tests. Does not build or mutate Client."""
from pathlib import Path
import os,subprocess,socket,tempfile,time,secrets,json
root=Path(__file__).resolve().parents[4]
d=Path(tempfile.mkdtemp(prefix='quizz-ui-isolated-'));d.chmod(0o700)
with socket.socket() as s:s.bind(('127.0.0.1',0));port=s.getsockname()[1]
log=(d/'mysql-process.log').open('w');server=None;mysql=['mysql','--no-defaults','--protocol=SOCKET',f'--socket={d}/mysql.sock','-uroot','--batch']
try:
 subprocess.run(['mysqld','--no-defaults','--initialize-insecure',f'--datadir={d}/data',f'--log-error={d}/initialize.log','--mysqlx=OFF'],stdout=log,stderr=log,check=True)
 server=subprocess.Popen(['mysqld','--no-defaults',f'--datadir={d}/data',f'--socket={d}/mysql.sock','--bind-address=127.0.0.1',f'--port={port}','--mysqlx=OFF','--skip-log-bin','--innodb-buffer-pool-size=64M',f'--pid-file={d}/mysql.pid',f'--log-error={d}/mysql.log'],stdout=log,stderr=log)
 for _ in range(150):
  if subprocess.run(mysql+['-e','SELECT 1'],capture_output=True).returncode==0:break
  if server.poll() is not None:raise RuntimeError('private MySQL startup failed')
  time.sleep(.1)
 else:raise RuntimeError('private MySQL timeout')
 name='QuizzTest_ui_'+secrets.token_hex(5);password=secrets.token_hex(24)
 sql=f"CREATE DATABASE `{name}` CHARACTER SET utf8mb4; CREATE USER 'ui_test'@'127.0.0.1' IDENTIFIED BY '{password}'; GRANT ALL ON `{name}`.* TO 'ui_test'@'127.0.0.1';"
 subprocess.run(mysql,input=sql,text=True,stdout=subprocess.DEVNULL,stderr=log,check=True)
 env={k:v for k,v in os.environ.items() if not k.startswith('QUIZZ_') and k not in ['JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS']};url=f'jdbc:mysql://127.0.0.1:{port}/{name}?allowPublicKeyRetrieval=true&useSSL=false'
 cfg=d/'server.properties';cfg.write_text(f'db.url={url}\ndb.user=ui_test\ndb.password={password}\n');cfg.chmod(0o600)
 env.update(QUIZZ_CONFIG=str(cfg),QUIZZ_DB_URL=url,QUIZZ_DB_USER='ui_test',QUIZZ_DB_PASSWORD=password,QUIZZ_TEST_DB_URL=url,QUIZZ_TEST_DB_USER='ui_test',QUIZZ_TEST_DB_PASSWORD=password,QUIZZ_GUI_TEST='true',MAVEN_OPTS='-Xmx512m')
 tests='integration.EngineIntegrationTest,integration.NetworkV2Test,integration.ProcessRecoveryTest,integration.ServerV2GuiTest'
 with (d/'tests.log').open('w') as out:r=subprocess.run(['mvn','-pl','QuizzServer','-am','test','-Dtest='+tests,'-Dsurefire.failIfNoSpecifiedTests=false','-DargLine=-Xmx384m'],cwd=root,env=env,stdout=out,stderr=out)
 print('Isolated regression exit:',r.returncode,'Artifacts:',d,flush=True)
 (root/'QuizzServer/ui-evidence/isolated-result.json').write_text(json.dumps({'exitCode':r.returncode,'directory':str(d),'port':port,'productionUsed':False,'tests':tests},indent=2))
 if r.returncode:raise RuntimeError('isolated tests failed; inspect private tests.log')
finally:
 if server is not None and server.poll() is None:
  result=subprocess.run(['mysqladmin','--no-defaults','--protocol=SOCKET',f'--socket={d}/mysql.sock','-uroot','shutdown'],stdout=subprocess.DEVNULL,stderr=log)
  if result.returncode:print('Private MySQL shutdown failed; PID:',server.pid,flush=True)
  else:server.wait(timeout=20);print('Private MySQL cleanly shut down.',flush=True)
 log.close()

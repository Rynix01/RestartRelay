from pathlib import Path as P
import subprocess as sp,sys,time,shutil
def start(d):
 P('qa/'+d+'.log').write_text('')
 return sp.Popen([sys.executable,'qa/run.py',d])
def cmd(d,line):
 with open('qa/'+d+'.cmds','a') as f:f.write(line+'\n')
def wait(d,s,n=1,t=110):
 for _ in range(t*2):
  if P('qa/'+d+'.log').read_text(errors='ignore').count(s)>=n:
   print(d,s,n,flush=True);return
  time.sleep(.5)
 raise Exception(d+' '+s)
for kind,d in [('Paper','b'),('Velocity','v')]:
 shutil.copy('dist/RestartRelay-'+kind+'.jar','qa/'+d+'/plugins/')
b=start('b');v=start('v')
try:
 wait('v','Listening on');wait('b','For help')
 with open('qa/bot.log','w') as out:
  bot=sp.Popen(['node','qa/bot.js'],stdout=out,stderr=out)
  wait('bot',' login ');time.sleep(4)
  cmd('v','rr start lobby')
  wait('bot','show_dialog',t=12)
  cmd('v','rr status');wait('v','pending=0 waiting=1 failed=0 backend=0',t=8)
  time.sleep(1)
  print(next(P('qa/b/plugins/RestartRelay/sessions').glob('*.json')).read_text(),flush=True)
  cmd('b','stop');b.wait(timeout=25)
  shutil.copy('qa/b.log','qa/b-before.log')
  time.sleep(14);b=start('b')
  wait('b','For help')
  wait('bot','clear_dialog',t=22)
  wait('bot','finish_configuration',2,t=12)
  time.sleep(4);cmd('v','rr status')
  wait('v','No active maintenance',t=6)
  cmd('v','rr start lobby');wait('bot','start_configuration',2,t=10)
  time.sleep(1);cmd('v','rr finish lobby')
  wait('bot','finish_configuration',3,t=12)
  time.sleep(3)
  wait('bot','open_window',3,t=4)
  print('PASS',flush=True)
finally:
 cmd('v','shutdown');cmd('b','stop')
 v.wait(timeout=25);b.wait(timeout=25)

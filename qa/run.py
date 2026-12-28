import subprocess as sp,sys,pathlib,time,os
os.chdir(pathlib.Path(__file__).parent)
d=sys.argv[1]
q=pathlib.Path(d+'.cmds')
q.write_text('')
with open(d+'.log','w') as f:
 p=sp.Popen(['java','-Xmx'+('2G' if d=='b' else '512M'),'-XX:ActiveProcessorCount=4','-Dterminal.jline=false','-Dterminal.ansi=false','-jar','server.jar' if d=='b' else 'velocity.jar']+(['nogui'] if d=='b' else []),cwd=d,stdin=sp.PIPE,stdout=f,stderr=sp.STDOUT,text=True)
 i=0
 while p.poll() is None:
  lines=q.read_text().splitlines()
  for line in lines[i:]:
   p.stdin.write(line+'\n');p.stdin.flush()
  i=len(lines)
  time.sleep(.25)

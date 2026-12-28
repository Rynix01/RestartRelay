"""python build.py velocity.jar path/to/backend/libraries"""
from pathlib import Path
import os, subprocess,sys,zipfile,tempfile
root=Path(__file__).resolve().parent
dist=root/'dist'
dist.mkdir(exist_ok=True)
for mod,cp in [('Paper',list(Path(sys.argv[2]).resolve().rglob('*.jar'))),('Velocity',[Path(sys.argv[1]).resolve()])]:
 src=root/mod.lower()
 with tempfile.TemporaryDirectory() as d:
  args=['--release','21','-encoding','UTF-8','-proc:none','-cp',os.pathsep.join(map(str,cp)),'-d',d,*map(str,src.glob('*.java'))]
  f=Path(d)/'args'
  f.write_text('\n'.join('"'+a.replace('\\','/')+'"' for a in args))
  subprocess.run(['javac','@'+str(f)],check=True)
  with zipfile.ZipFile(dist/f'RestartRelay-{mod}.jar','w',8) as z:
   for p in Path(d).rglob('*.class'): z.write(p,p.relative_to(d).as_posix())
   for p in src.iterdir():
    if p.suffix in ['.json','.yml','.properties']:z.write(p,p.name)

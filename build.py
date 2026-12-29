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
  files={p.relative_to(d).as_posix():p for p in Path(d).rglob('*.class')}
  files|={p.name:p for p in src.iterdir() if p.suffix in ['.json','.yml','.properties']}
  # Sorted entries with a fixed date: the same source and JDK give the same SHA-256.
  with zipfile.ZipFile(dist/f'RestartRelay-{mod}.jar','w') as z:
   for name in sorted(files):
    info=zipfile.ZipInfo(name,(2026,1,1,0,0,0));info.compress_type=8;info.create_system=3
    z.writestr(info,files[name].read_bytes())

"""Minimal offline loopback client for the RestartRelay protocol checks."""
import asyncio as a,json,uuid,zlib,struct,collections,functools
from pathlib import Path
@functools.cache
def spec(v):
 if v in {'26.1.1','26.1.2','26.2','26.3','26.4','26.4.1'}:d=json.loads(Path(__file__).with_name('protocols').joinpath(v+'.json').read_text())
 elif v=='1.21.11':
  d=json.loads(Path(__file__).with_name('protocols').joinpath('26.1.1.json').read_text());d['version']=774
  d['game']={'CLIENTBOUND':dict(CHUNK_BATCH_FINISHED=11,DISCONNECT=32,KEEP_ALIVE=43,LOGIN=48,OPEN_SCREEN=57,PING=59,PLAYER_POSITION=70,START_CONFIGURATION=116),'SERVERBOUND':dict(ACCEPT_TELEPORTATION=0,CHAT_COMMAND=6,CHUNK_BATCH_RECEIVED=10,CONFIGURATION_ACKNOWLEDGED=15,KEEP_ALIVE=27,PLAYER_LOADED=43,PONG=44)}
 else:raise ValueError('Unsupported test protocol')
 for ph in ['game','configuration','login']:d[ph]['in']={i:k for k,i in d[ph]['CLIENTBOUND'].items()}
 return d
def vi(i):
 if i<128:return bytes([i])
 return bytes([128|(i&127)])+vi(i>>7)
def st(s):return vi(len(s))+s.encode()
def read(b):
 x=0
 for i in range(5):
  x|=(b[i]&127)<<(7*i)
  if b[i]<128:return x,b[i+1:]
 raise ValueError
class Bot:
 def __init__(self,v,name,host='localhost',stall=False):
  self.d=spec(v);self.name=name;self.host=host;self.zip=False;self.phase='login';self.n=collections.Counter();self.err='';self.stall=stall;self.task=a.create_task(self.run())
 def send(self,k,b=b''):
  p=vi(k if isinstance(k,int) else self.d[self.phase]['SERVERBOUND'][k])+b
  if self.zip:p=b'\0'+p
  self.w.write(vi(len(p))+p)
 def close(self):
  if hasattr(self,'w'):self.w.close()
 async def run(self):
  try:
   r,self.w=await a.open_connection('127.0.0.1',35671)
   self.send(0,vi(self.d['version'])+st(self.host)+struct.pack('>H',35671)+b'\2')
   self.send('HELLO',st(self.name)+uuid.uuid4().bytes)
   while True:
    size=shift=0
    while True:
     t=(await r.readexactly(1))[0];size|=(t&127)<<shift
     if t<128:break
     shift+=7
    p=await r.readexactly(size)
    if self.zip:
     n,p=read(p)
     if n:p=zlib.decompress(p)
    i,p=read(p); k=self.d[self.phase]['in'].get(i,'?')
    self.n[k]+=1
    if k=='LOGIN_COMPRESSION':self.zip=True
    elif k=='SETUP_COMPRESSION':self.pending=True
    elif k=='APPLY_OPTIONS':self.send('OPTIONS_APPLIED');self.zip=getattr(self,'pending',False)
    elif k=='LOGIN_FINISHED':self.send('LOGIN_ACKNOWLEDGED');self.zip=self.zip or getattr(self,'pending',False);self.phase='configuration'
    elif k=='SELECT_KNOWN_PACKS':self.send(k,b'\0')
    elif k=='FINISH_CONFIGURATION':self.send(k);self.phase='game'
    elif k=='START_CONFIGURATION' and not self.stall:self.send('CONFIGURATION_ACKNOWLEDGED');self.phase='configuration'
    elif k=='KEEP_ALIVE':self.send(k,p)
    elif k=='PING':self.send('PONG',p)
    elif k=='CHUNK_BATCH_FINISHED':self.send('CHUNK_BATCH_RECEIVED',struct.pack('>f',2))
    elif k=='PLAYER_POSITION':
     tid,pos=read(p);self.send('ACCEPT_TELEPORTATION',vi(tid)+(pos[:24]+pos[48:56] if self.d['version']>=777 else b''));self.send('PLAYER_LOADED')
    elif k in ['DISCONNECT','LOGIN_DISCONNECT','KEY']:self.err=repr(p[:130]) if k!='KEY' else 'authentication required';break
  except Exception as e:self.err=repr(e)
  finally:self.close()
async def wait(bots,k,n=1,t=20):
 for j in range(t*10):
  if all(b.n[k]>=n for b in bots):return
  if any(b.err and b.n[k]<n for b in bots):break
  await a.sleep(.1)
 b=next(b for b in bots if b.n[k]<n)
 raise Exception((k,n,b.name,b.n.most_common(15),b.err))




async def probe(version):
 client=Bot(version,'RelayProbe')
 try:
  await wait([client],'PLAYER_POSITION',t=45)
  print('Joined. Run rr start lobby from the test proxy.',flush=True)
  await wait([client],'SHOW_DIALOG',t=90)
  print('Dialog received. Verify rr status and the player list, then restart the test backend.',flush=True)
  await wait([client],'PLAYER_POSITION',2,t=300)
  await a.sleep(2)
  assert not client.err and client.n['CLEAR_DIALOG']>=1
  print('PASS: same socket returned to play')
 finally:
  client.close()

if __name__=='__main__':
 import sys
 a.run(probe(sys.argv[1]))

import pathlib,shutil,secrets,zipfile,re,sys
P=pathlib.Path
proxy,server=map(P,sys.argv[1:])
assert proxy.is_file() and server.is_file()
if P('qa/b').exists() or P('qa/v').exists():raise FileExistsError("Use a clean test directory")
with zipfile.ZipFile(proxy) as z: cfg=z.read('default-velocity.toml').decode()
assert '0.0.0.0:25565' in cfg and '30066' in cfg
cfg=cfg.replace('0.0.0.0:25565','127.0.0.1:35671').replace('online-mode = true','online-mode = false').replace('force-key-authentication = true','force-key-authentication = false').replace('"NONE"','"MODERN"').replace('30066','35672')
for d in ['qa/b/plugins','qa/v/plugins','qa/b/config']:P(d).mkdir(parents=True)
shutil.copy(proxy,'qa/v/velocity.jar')
shutil.copy(server,'qa/b/server.jar')
P('qa/v/velocity.toml').write_text(re.sub(r'factions = .*?\[advanced\]', 'try = ["lobby"]\n[forced-hosts]\n[advanced]',cfg,flags=re.S))
key=secrets.token_hex(24)
P('qa/v/forwarding.secret').write_text(key)
P('qa/b/config/paper-global.yml').write_text(f"""proxies:
  velocity:
    enabled: true
    online-mode: false
    secret: '{key}'
""")
P('qa/b/server.properties').write_text('server-ip=127.0.0.1\nserver-port=35672\nonline-mode=false\nenforce-secure-profile=false\nview-distance=3\nsimulation-distance=3\nlevel-type=minecraft:flat\nspawn-protection=0\n')

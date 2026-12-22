import subprocess as sp, tomllib, pathlib, os, hashlib, concurrent.futures
p=pathlib.Path(__file__).resolve().parents[1]/'sdk'
p.mkdir(exist_ok=True);os.chdir(p)
host='aarch64-unknown-linux-gnu'
mirrors=['https://static.rust-lang.org','https://rsproxy.cn','https://mirrors.huaweicloud.com/rustup']
manifest=tomllib.loads(sp.check_output(['curl','-fsSL','--retry','2',mirrors[0]+'/dist/channel-rust-1.85.0.toml'],text=True))
def install(pair):
 name,target=pair; desc=manifest['pkg'][name]['target'][target]; rel=desc['xz_url'].split('/dist/')[1];path=pathlib.Path(rel.split('/')[-1]);
 for mirror in mirrors:
  if not (path.exists() and hashlib.sha256(path.read_bytes()).hexdigest()==desc['xz_hash']):
   if sp.call(['curl','-fsSL','--max-time','155','--connect-timeout','9',mirror+'/dist/'+rel,'-o',str(path)])!=0:continue
  if hashlib.sha256(path.read_bytes()).hexdigest()==desc['xz_hash']:
   import tarfile
   print('verified',path,flush=True)
   with tarfile.open(path,'r:xz') as archive: archive.extractall(filter='data')
   return p/str(path)[:-7]
 raise RuntimeError(str(path))
with concurrent.futures.ThreadPoolExecutor(5) as pool:
 for root in pool.map(install,[('rustc',host)]+[('rust-std',t) for t in [host,'aarch64-linux-android','armv7-linux-androideabi','x86_64-linux-android','i686-linux-android']]):
  sp.check_call(['bash','install.sh','--prefix='+str(p/'local'),'--disable-ldconfig'],cwd=root)

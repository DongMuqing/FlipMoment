"""Extract build tools inside this project using Ubuntu 24.04 apt metadata."""
import concurrent.futures
import hashlib
import os
import pathlib
import subprocess

packages = '''aapt android-libaapt android-libandroidfw android-libbacktrace android-libbase
android-libcutils android-liblog android-libutils android-libziparchive libprotobuf32t64
libandroid-23-java libapksig-java apksigner zipalign libzopfli1 dalvik-exchange
libandroid-json-java'''.split()

def get_package(name):
    info = subprocess.check_output(['apt-cache','show',name],text=True).split('\n\n')[0]
    fields = dict(line.split(': ',1) for line in info.splitlines() if ': ' in line)
    path = pathlib.Path(name+'.deb')
    def verified():
        return path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest()==fields['SHA256']
    if verified(): return path
    for host in ['mirrors.tuna.tsinghua.edu.cn','ports.ubuntu.com','mirrors.ustc.edu.cn']:
        url = 'https://'+host+'/ubuntu-ports/'+fields['Filename']
        if subprocess.call(['curl','-fsSL','--connect-timeout','10','--max-time','120',url,'-o',path])==0 and verified(): return path
    raise RuntimeError('Cannot verify '+name)

if __name__=='__main__':
    root=pathlib.Path(__file__).resolve().parents[1]/'tools'
    root.mkdir(exist_ok=True)
    os.chdir(root)
    with concurrent.futures.ThreadPoolExecutor(5) as pool:
        for package in pool.map(get_package,packages):
            subprocess.check_call(['dpkg-deb','-x',package,'.'])
            print(package,flush=True)

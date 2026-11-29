import subprocess, time, sys, shlex, os
B="./ciadpi"
os.makedirs("/tmp/t",exist_ok=True)
open("/tmp/t/hosts.txt","w").write("youtube.com\ngooglevideo.com\n")
def check(args, port=19081):
    p=subprocess.Popen([B,"--ip","127.0.0.1","--port",str(port)]+args,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    time.sleep(0.35)
    alive=p.poll() is None
    out=b""
    if alive: p.kill()
    out=p.stdout.read().decode(errors="replace").strip().splitlines()
    return alive, (out[-1] if out else "")
bad=0
cands=[l.rstrip("\n") for l in open("candidates.txt")]
for c in cands:
    a=c.split()
    for label,args in [("all",a),("lists",["--hosts","/tmp/t/hosts.txt"]+a+["--auto=none"] if a else a),
                       ("auto",["--auto=torst","-T","3"]+a if a else a),
                       ("block+",["-U"]+a),("fake-udp",a+["--udp-fake","3"])]:
        ok,msg=check(args)
        if not ok: bad+=1; print("FAIL",label,repr(c),msg)
print("checked",len(cands)*5,"fail",bad)

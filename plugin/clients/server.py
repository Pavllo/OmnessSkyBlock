#!/usr/bin/env python3
"""Local Paper helper: start | cmd <text> | stop | kill. Only the process it started itself."""
import os,sys,subprocess,time,signal
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))+'/'+os.environ.get('OSB_RUN','run')
P=R+'/server.pid';F=R+'/in.fifo';L=R+'/console.log'
PAPER=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))+'/run/paper.jar'
a=sys.argv[1]
def alive():
    # A killed server can stay behind as a zombie, and its number may belong to another program after a restart of the computer.
    try: s=subprocess.run(['ps','-o','stat=','-o','command=','-p',str(int(open(P).read()))],capture_output=True,text=True).stdout.strip(); return 'paper.jar' in s and s[0]!='Z'
    except Exception: return False
def wait(text,start,t):
    e=time.time()+t
    while time.time()<e:
        s=open(L,errors='replace').read()[start:]
        if text in s: return True
        if not alive(): return False
        time.sleep(.2)
    return False
if a=='start':
    if alive(): sys.exit('already running')
    if not os.path.exists(F): os.mkfifo(F)
    open(L,'w').close()
    env=dict(os.environ)
    java=env['JAVA_HOME']+'/bin/java'
    # the shell keeps the fifo open for writing so the server never sees end of input
    p=subprocess.Popen([java,'-Xms1G','-Xmx2G','-Dterminal.ansi=false','-Dnet.kyori.ansi.colorLevel=none']+sys.argv[2:]+['-jar',PAPER,'--nogui'],cwd=R,stdin=os.open(F,os.O_RDWR),stdout=open(L,'a'),stderr=subprocess.STDOUT,start_new_session=True,env=env)
    open(P,'w').write(str(p.pid))
    print('started' if wait('Done (',0,100) else 'NOT STARTED')
elif a=='cmd':
    n=len(open(L,errors='replace').read())
    with open(F,'w') as f: f.write(' '.join(sys.argv[2:])+'\n')
    time.sleep(1.2); print(open(L,errors='replace').read()[n:])
elif a=='stop' and not alive(): print('already stopped')
elif a=='stop':
    with open(F,'w') as f: f.write('stop\n')
    for i in range(300):
        if not alive(): break
        time.sleep(.2)
        try: os.waitpid(int(open(P).read()),os.WNOHANG)
        except Exception: pass
    print('stopped' if not alive() else 'still running')
elif a=='kill':
    os.kill(int(open(P).read()),signal.SIGKILL); time.sleep(.5); print('killed')

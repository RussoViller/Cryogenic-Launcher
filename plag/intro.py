import os,random,math,subprocess,numpy as np
from PIL import Image,ImageDraw,ImageFont,ImageFilter
R='CryogenicLauncher/src/main/res/'; OUT=R+'raw/plag_intro.mp4'
if os.path.exists(OUT): raise SystemExit(0)  # video enviado em plag/ tem prioridade
os.makedirs(R+'raw',exist_ok=True)
W,H,FPS,N,HIT,SR=1280,720,30,195,3.7,44100
DJ='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold'
big=ImageFont.truetype(DJ+'.ttf',92); small=ImageFont.truetype(DJ+'.ttf',28); huge=ImageFont.truetype(DJ+'Oblique.ttf',350)
rng=np.random.default_rng(3); random.seed(5)
yy,xx=np.mgrid[0:H,0:W].astype(np.float32); X,Y=xx-W/2,yy-H/2
spot=np.exp(-((X/420)**2+(Y/230)**2)**1.3); ang=np.arctan2(Y,X)
def fundo(t,k):
    rays=(.5+.5*np.sin(ang*11+t*.9))**4*.6+(.5+.5*np.sin(ang*19-t*.6))**5*.4
    return spot*(40+60*rays)*k
title='PLAG LAUNCHER'; adv=[big.getlength(c)+6 for c in title]; x0=(W-sum(adv))/2
def titulo(t):
    im=Image.new('L',(W,H)); x=x0
    for i,c in enumerate(title):
        done=t>.5+i*.14; ch=c if done or c==' ' else random.choice('ABCDEFGHKLMNPRSTXZ01#')
        g=Image.new('L',(130,140)); ImageDraw.Draw(g).text((65,70),ch,font=big,fill=255,anchor='mm')
        if not done: g=g.rotate(random.choice((0,90,180,270))).transpose(random.choice((0,1)))
        im.paste(255,(int(x+adv[i]/2-65),H//2-90),g); x+=adv[i]
    d=ImageDraw.Draw(im); a=int(255*min(1,max(0,(t-2.3)/.4)))
    d.text((W/2,H/2+42),'S  T  U  D  I  O  S',font=small,fill=a,anchor='mm')
    if t<2.3 and random.random()<.35:  # falha cyberpunk
        y=random.randint(H//2-80,H//2); band=im.crop((0,y,W,y+14)); im.paste(0,(0,y,W,y+14)); im.paste(band,(random.randint(-40,40),y))
    return im
def text_mask(off=0,w=0):
    m=Image.new('L',(800,560)); ImageDraw.Draw(m).text((400+off,280+off),'V2',font=huge,fill=255,anchor='mm',stroke_width=w,stroke_fill=255); return m
sp=Image.new('RGBA',(800,560))
def put(v,m): sp.paste((v,v,v,255),(0,0),m)
for i in range(22,0,-2): put(35+i*3,text_mask(i*.8,7))
put(215,text_mask(0,11)); put(10,text_mask(0,6))
g=np.interp(np.arange(560),[0,150,285,300,420,560],[255,255,215,120,245,245]).astype(np.uint8)
sp.paste(Image.fromarray(np.repeat(g[:,None],800,1)).convert('RGBA'),(0,0),text_mask())
face=text_mask()
def zoom(img,s,cx=W/2,cy=H/2):
    return img.transform((W,H),Image.AFFINE,(1/s,0,img.width/2-cx/s,0,1/s,img.height/2-cy/s),Image.BILINEAR)
def glow(a,k):
    im=Image.fromarray(a.clip(0,255).astype(np.uint8)).resize((320,180))
    return a+sum(np.asarray(im.filter(ImageFilter.GaussianBlur(r)).resize((W,H),Image.BILINEAR),np.float32)*w for r,w in ((2,.5),(10,.6)))*k
sparks=[(random.uniform(0,6.283),random.uniform(350,1300),random.uniform(.5,1.5),random.choice((255,220,160))) for _ in range(220)]
# som: sopro, estalo, ronco e ecos
T=int(6.5*SR); au=np.zeros(T); L=T-int(HIT*SR); tt=np.arange(L)/SR
def band(lo,hi,n):
    F=np.fft.rfft(rng.standard_normal(n)); f=np.fft.rfftfreq(n,1/SR)+1e-3
    y=np.fft.irfft(F/(1+(f/hi)**4)/(1+(lo/f)**4),n); return y/np.abs(y).std()/3
turb=lambda hz: np.clip(1+1.6*band(.5,hz,L),.15,2.2)
x=band(28,190,L)*turb(11)*np.exp(-tt*1.25)*1.5+band(120,1100,L)*turb(23)*np.exp(-tt*3.4)
for t0,gain in ((0,1.0),(.011,.7),(.027,.5)):
    i=int(t0*SR); m=int(.05*SR); x[i:i+m]+=band(900,9000,m)*np.exp(-np.arange(m)/(.009*SR))*gain*1.8
x=np.tanh(x*1.25)
for t0,gain in ((.23,.22),(.41,.13),(.68,.07)):
    i=int(t0*SR); x[i:]+=x[:L-i].copy()*gain
st=T-L; au[st:]+=x/np.abs(x).max()*.85*np.clip((tt[-1]-tt)/.4,0,1)
w=int(.6*SR); rise=(np.arange(w)/w)**3; au[st-w:st]+=band(600,5000,w)*rise*rise*.3
for i in range(len(title)):
    p=int((.5+i*.14)*SR); m=int(.035*SR); au[p:p+m]+=band(1500,6000,m)*np.exp(-np.arange(m)/(m/5))*.12
(au*min(1,.97/np.abs(au).max())).astype(np.float32).tofile('/tmp/intro.raw')
enc=subprocess.Popen(['ffmpeg','-v','error','-y','-f','rawvideo','-pix_fmt','gray','-s',f'{W}x{H}','-r','30','-i','-','-f','f32le','-ar',str(SR),'-ac','1','-i','/tmp/intro.raw','-c:v','libx264','-crf','21','-pix_fmt','yuv420p','-profile:v','main','-c:a','aac','-b:a','192k','-t','6.5','-movflags','+faststart',OUT],stdin=subprocess.PIPE)
prev=None; out=HIT-.35
for n in range(N):
    t=n/FPS
    if t<HIT:
        im=titulo(t); a=np.asarray(im,np.float32)
        if t>out:
            p=(t-out)/.35
            a=sum(np.asarray(zoom(im,1+p*p*(1.6+i*.12)),np.float32) for i in range(6))/6*(1-p**1.5)
        if prev is not None: a=np.maximum(a,prev*.45)  # rastro de movimento
        prev=a; c=glow(a,.3)+fundo(t,min(1,t/.5))*(1-a/255)
    else:
        u=t-HIT; q=u-.2
        sc=lambda z: 1+3.2*max(0,1-z/.28)**3+.035*max(0,z-.28)
        s0,s1=sc(u),sc(max(0,u-.05)); k=8 if abs(s1-s0)>.02 else 1
        acc=sum(np.asarray(zoom(sp,s0+(s1-s0)*i/max(1,k-1)),np.float32) for i in range(k))/k
        al=acc[...,3]/255
        fx=Image.new('L',(W,H)); d=ImageDraw.Draw(fx)
        if 0<q<.8:
            r=100+1100*(1-(1-q/.8)**3); d.ellipse([W/2-r,H/2-r*.55,W/2+r,H/2+r*.55],outline=int(240*(1-q/.8)**1.5),width=int(3+14*(1-q/.8)))
        for an,vel,life,col in sparks:
            if 0<q<life:
                pos=lambda z:(W/2+math.cos(an)*(80+vel*(1-math.exp(-2.4*z))/1.9),H/2+math.sin(an)*(55+vel*(1-math.exp(-2.4*z))/2.4)+110*z*z)
                d.line([pos(max(0,q-.07)),pos(q)],fill=int(col*(1-q/life)),width=1+int(3*(1-q/life)))
        c=(glow(np.asarray(fx,np.float32),.6)+fundo(t,min(1,.25+u/.3)*(1+.5*math.exp(-4*u))))*(1-al)+acc[...,0]*al
        for start in (.75,1.85):
            z=(u-start)/.55
            if 0<z<1: c+=np.exp(-(((xx+yy*.55)-(300+z*1000))/30)**2)*np.asarray(zoom(face,s0),np.float32)*.9
        if q>0: c+=np.exp(-(Y/2.5)**2)*np.exp(-(X/520)**2)*190*math.exp(-2.2*q)+215*math.exp(-14*q)
    if t>6.15: c=c*max(0,(6.5-t)/.35)
    enc.stdin.write(c.clip(0,255).astype(np.uint8).tobytes())
enc.stdin.close(); assert enc.wait()==0

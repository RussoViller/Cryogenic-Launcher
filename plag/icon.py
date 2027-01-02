import glob,math,random
from PIL import Image,ImageDraw,ImageChops
R='CryogenicLauncher/src/main/res/'; N=R+'drawable-nodpi/'
K=4; S=1024*K; BG='#17161C'; SH='#0E0D12'
low=[(471,670),(635,578),(636,1042),(473,952)]; up=[(487,447),(619,371),(828,490),(828,731),(660,824),(656,562)]
V=[(30,40),(60,40),(81,104),(102,40),(132,40),(98,134),(64,134)]
TWO=[(146,40),(216,40),(216,98),(170,98),(170,112),(216,112),(216,134),(146,134),(146,76),(192,76),(192,62),(146,62)]

def art():
    im=Image.new('RGBA',(3000,3000)); d=ImageDraw.Draw(im)
    P=lambda pts:[((x-300)*2.4,(y-250)*2.4) for x,y in pts]
    def shear(u,v,z=.98): return (668+u*z, 872+v*z-.55*u*z)
    tag=[shear(0,0),shear(232,0),shear(232,174),shear(0,174)]
    for face,side,col in ((up,'#8F89AE','#F8F7FC'),(low,'#6F698C','#CFCAE2'),(tag,'#B8700E','#FFB627')):
        f=P(face)
        for i in range(0,46,2): d.polygon([(x+i*.87,y+i*.5) for x,y in f],fill=side)
        d.polygon(f,fill=col); d.line(f+f[:2],fill=col,width=10,joint='curve')
    for g in (V,TWO): d.polygon(P([shear(u-6,v) for u,v in g]),fill=BG)
    return im.crop(im.getbbox())

im=Image.new('RGB',(S,S),BG); d=ImageDraw.Draw(im)
def dot(x,y,r,c): d.ellipse([(x-r)*K,(y-r)*K,(x+r)*K,(y+r)*K],fill=c)

# fogos em estilo de desenho: riscos curvos que afinam no centro e caem
random.seed(4)
def trail(cx,cy,ang,L,start,wid,col,fall):
    left=[];right=[];pts=[]
    for i in range(25):
        t=i/24; f=start+(1-start)*t
        x=cx+math.cos(ang)*L*f; y=cy+math.sin(ang)*L*f+fall*f**2.4
        pts.append((x,y,wid*t**1.15))
    for i,(x,y,w) in enumerate(pts):
        x0,y0,_=pts[max(0,i-1)]; x1,y1,_=pts[min(24,i+1)]
        n=math.hypot(x1-x0,y1-y0) or 1; nx,ny=-(y1-y0)/n,(x1-x0)/n
        left.append(((x+nx*w/2)*K,(y+ny*w/2)*K)); right.append(((x-nx*w/2)*K,(y-ny*w/2)*K))
    d.polygon(left+right[::-1],fill=col); dot(pts[-1][0],pts[-1][1],wid/2,col)
def burst(cx,cy,r,c1,c2):
    for n,ln,start,wid,col in ((15,1.0,.36,.062,c1),(11,.62,.24,.05,c2)):
        off=random.random()
        for i in range(n):
            an=(i+off+random.uniform(-.14,.14))*2*math.pi/n
            L=r*ln*random.uniform(.84,1.08)
            trail(cx,cy,an,L,start,r*wid,col,r*.24)
            if ln==1.0 and random.random()<.55:
                q=random.uniform(1.13,1.24)
                dot(cx+math.cos(an)*L*q,cy+math.sin(an)*L*q+r*.3,r*random.uniform(.016,.028),c2)
    dot(cx,cy,r*.045,c2)
def star(x,y,r,c):
    d.polygon([((x+math.cos(i*math.pi/4)*(r if i%2==0 else r*.22))*K,(y+math.sin(i*math.pi/4)*(r if i%2==0 else r*.22))*K) for i in range(8)],fill=c)
burst(222,248,172,'#9D6BFF','#D3BEFF')
burst(806,226,150,'#FFB627','#FFE09A')
burst(178,718,118,'#FF5C6C','#FFACB4')
burst(872,728,118,'#4FCBE3','#BDEFF8')
# fogos menores preenchendo os vaos
for x,y,r,c1,c2 in ((508,98,74,'#FF7BD5','#FFC4EC'),(924,500,80,'#6BE58A','#C6F7D3'),(100,482,80,'#FFB627','#FFE09A'),
                    (302,908,64,'#9D6BFF','#D3BEFF'),(716,908,68,'#FF5C6C','#FFACB4'),(352,112,46,'#4FCBE3','#BDEFF8'),(668,92,44,'#F8F7FC','#D9D6E8')):
    burst(x,y,r,c1,c2)
for x,y,r,c in ((490,928,22,'#BDEFF8'),(912,352,20,'#FFB627'),(112,340,18,'#D3BEFF'),(900,628,16,'#F8F7FC'),(128,612,16,'#FFACB4')):
    star(x,y,r,c)

a=art(); h=630*K; a=a.resize((int(a.width*h/a.height),h),Image.LANCZOS)
x,y=(S-a.width)//2-8*K,(S-h)//2-6*K
m=Image.new('L',(S,S)); m.paste(a.getchannel('A'),(x,y))
sh=Image.new('L',(S,S))
for i in range(0,62*K,3*K//2): sh=ImageChops.lighter(sh,ImageChops.offset(m,i,i))
im.paste(SH,(0,0),sh); im.paste(a,(x,y),a)
im=im.resize((1024,1024),Image.LANCZOS)

# a area visivel do icone adaptativo e o miolo de 288 dos 432 px
fg=Image.new('RGB',(432,432),BG); fg.paste(im.resize((300,300),Image.LANCZOS),(66,66)); fg.save(N+'ic_launcher_foreground.png')
Image.new('RGB',(432,432),BG).save(N+'ic_launcher_backdrop.png')
for f in glob.glob(R+'mipmap-*dpi/ic_launcher*.webp'):
    s=Image.open(f).width
    out=im.resize((s,s),Image.LANCZOS).convert('RGBA')
    al=Image.new('L',(s*4,s*4)); ad=ImageDraw.Draw(al); box=[0,0,s*4-1,s*4-1]
    if 'round' in f: ad.ellipse(box,fill=255)
    else: ad.rounded_rectangle(box,s*.96,fill=255)
    out.putalpha(al.resize((s,s),Image.LANCZOS)); out.save(f,quality=95)

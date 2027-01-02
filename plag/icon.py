import glob,math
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
def dash(a,b,w,c):
    d.line([(a[0]*K,a[1]*K),(b[0]*K,b[1]*K)],fill=c,width=int(w*K))
    dot(*a,w/2,c); dot(*b,w/2,c)
# fogos chapados, sem brilho
def burst(cx,cy,r,c1,c2,n=12):
    for i in range(n):
        a=i*2*math.pi/n-math.pi/2; b=a+math.pi/n
        p=lambda q,an: (cx+math.cos(an)*r*q, cy+math.sin(an)*r*q)
        dash(p(.42,a),p(.74,a),r*.085,c1); dot(*p(.98,a),r*.062,c1)
        dash(p(.22,b),p(.42,b),r*.062,c2)
    dot(cx,cy,r*.085,c2)
def star(x,y,r,c):
    d.polygon([((x+math.cos(i*math.pi/4)*(r if i%2==0 else r*.26))*K,(y+math.sin(i*math.pi/4)*(r if i%2==0 else r*.26))*K) for i in range(8)],fill=c)
burst(222,262,158,'#9D6BFF','#C9AEFF')
burst(812,232,136,'#FFB627','#FFD879')
burst(190,728,112,'#FF5C6C','#FF9AA4',10)
burst(842,738,120,'#4FCBE3','#A9EAF5',10)
for x,y,r,c in ((535,108,30,'#F8F7FC'),(905,492,26,'#FFB627'),(122,500,22,'#C9AEFF'),(480,918,22,'#A9EAF5'),(362,130,14,'#FF9AA4'),(700,895,14,'#F8F7FC')):
    star(x,y,r,c)

a=art(); h=630*K; a=a.resize((int(a.width*h/a.height),h),Image.LANCZOS)
x,y=(S-a.width)//2-8*K,(S-h)//2-6*K
m=Image.new('L',(S,S)); m.paste(a.getchannel('A'),(x,y))
sh=Image.new('L',(S,S))
for i in range(0,62*K,3*K//2): sh=ImageChops.lighter(sh,ImageChops.offset(m,i,i))
im.paste(SH,(0,0),sh); im.paste(a,(x,y),a)
im=im.resize((1024,1024),Image.LANCZOS)
im.save('/tmp/plag_icon.png')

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

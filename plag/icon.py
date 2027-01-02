import glob,random,math
from PIL import Image,ImageDraw,ImageFilter,ImageChops
R='CryogenicLauncher/src/main/res/'; N=R+'drawable-nodpi/'
S=1254; random.seed(8)
fw=Image.new('RGB',(S,S)); d=ImageDraw.Draw(fw)
halo=Image.new('RGB',(S,S)); h=ImageDraw.Draw(halo)
def mix(c,t): return tuple(int(v+(255-v)*min(1,max(0,t))) for v in c)
def dot(dr,x,y,q,c): dr.ellipse([x-q,y-q,x+q,y+q],fill=c)

# fogos em riscos
for cx,cy,rad,col in ((402,373,278,(175,30,255)),(925,376,235,(255,140,0)),(313,748,200,(255,20,25)),(986,825,195,(180,180,235))):
    dot(h,cx,cy,75,tuple(v//2 for v in col))
    for i in range(36):
        a=i*math.pi/18+random.uniform(-.06,.06); main=i%2==0
        L=rad*(random.uniform(.82,1.04) if main else random.uniform(.4,.72))
        for k in range(2,int(L/4)):
            f=k*4/L; r=L*f
            x=cx+r*math.cos(a)+random.uniform(-1.5,1.5); y=cy+r*math.sin(a)+24*f*f+random.uniform(-1.5,1.5)
            q=(1+4.2*f*(1-f))*random.uniform(.6,1.2) if main else random.uniform(.6,1.6)
            dot(d,x,y,q,mix(col,.8-f+random.random()*.25))
    for _ in range(90):
        a=random.uniform(0,6.283); r=random.uniform(.5,1.15)*rad
        dot(d,cx+r*math.cos(a),cy+r*math.sin(a),random.uniform(.8,2.4),col)
    dot(d,cx,cy,13,(255,255,255))

# estrelas de quatro pontas
for x,y,L,col in ((658,258,70,(190,60,255)),(452,618,45,(190,60,255)),(1105,596,62,(255,160,20)),(777,910,80,(255,160,20)),(174,965,66,(190,60,255)),(420,1006,48,(190,60,255)),(302,1000,30,(255,40,40)),(740,1034,50,(255,40,40)),(1032,1058,55,(255,160,20)),(258,1046,22,(255,40,40))):
    d.polygon([(x-L,y),(x,y-4),(x+L,y),(x,y+4)],fill=col)
    d.polygon([(x,y-L*1.3),(x+4,y),(x,y+L*1.3),(x-4,y)],fill=col)
    dot(h,x,y,20,col); dot(d,x,y,7,(255,255,255))

im=fw
for layer,r in ((fw,5),(fw,22),(halo,30)): im=ImageChops.add(im,layer.filter(ImageFilter.GaussianBlur(r)))

def piece(pts,top,bottom,edge,tint=None):
    m=Image.new('L',(S,S)); ImageDraw.Draw(m).polygon(pts,fill=255)
    o=m.copy(); ImageDraw.Draw(o).line(pts+pts[:2],fill=255,width=edge*2,joint='curve')
    im.paste((0,0,0),(0,0),o)
    y0=min(p[1] for p in pts); y1=max(p[1] for p in pts)
    g=Image.new('RGB',(S,S)); gd=ImageDraw.Draw(g)
    for y in range(y0,y1+1):
        t=((y-y0)/(y1-y0))**1.3
        gd.line([(0,y),(S,y)],fill=tuple(int(a+(b-a)*t) for a,b in zip(top,bottom)))
    if tint:
        blob=Image.new('L',(S,S)); ImageDraw.Draw(blob).ellipse([380,850,580,1060],fill=170)
        g.paste(tint,(0,0),blob.filter(ImageFilter.GaussianBlur(40)))
    im.paste(g,(0,0),m)

W=(255,255,255)
V=[(263,592),(346,574),(421,712),(435,553),(513,539),(499,647),(466,668),(464,789),(394,805)]
TWO=[(797,623),(803,590),(824,566),(856,553),(900,551),(942,560),(968,582),(977,612),(973,648),(957,676),(924,700),(878,717),(967,730),(959,786),(778,762),(784,724),(806,698),(858,664),(900,638),(912,620),(906,603),(888,598),(868,606),(858,632)]
piece(V,W,(128,126,128),8)
piece([(471,670),(635,578),(636,1042),(473,952)],W,(176,172,206),14,(214,180,255))
piece([(487,447),(619,371),(828,490),(828,731),(660,824),(656,562)],W,(180,176,212),14)
piece(TWO,W,(134,130,128),8)

fg=Image.new('RGB',(432,432)); fg.paste(im.resize((372,372),Image.LANCZOS),(30,30)); fg.save(N+'ic_launcher_foreground.png')
Image.new('RGB',(432,432)).save(N+'ic_launcher_backdrop.png')
for f in glob.glob(R+'mipmap-*dpi/ic_launcher*.webp'):
    s=Image.open(f).width
    out=im.resize((s,s),Image.LANCZOS).convert('RGBA')
    a=Image.new('L',(s*4,s*4)); ad=ImageDraw.Draw(a); box=[0,0,s*4-1,s*4-1]
    if 'round' in f: ad.ellipse(box,fill=255)
    else: ad.rounded_rectangle(box,s*.8,fill=255)
    out.putalpha(a.resize((s,s),Image.LANCZOS)); out.save(f,quality=95)

import re,glob,random,math
from PIL import Image,ImageDraw,ImageFont,ImageFilter,ImageChops
M='CryogenicLauncher/src/main/'; R=M+'res/'; N=R+'drawable-nodpi/'; J=M+'java/com/russoviller/cryogenic/'
def read(f): return open(f,encoding='utf-8').read()
def write(f,s): open(f,'w',encoding='utf-8').write(s)
def patch(f,rx,new,must=True):
    s,n=re.subn(rx,lambda m:new(m) if callable(new) else new,read(f),flags=re.S)
    assert n or not must,(f,rx)
    write(f,s)

# textos: frio -> cyberpunk
for f in glob.glob(J+'**/*.kt',recursive=True):
    s=read(f)
    n=re.sub(r'"CRYO(?=[ "])','"CYBER',s)
    n=re.sub(r'"CRYOGENIC(?=[ "])','"PLAG',n).replace('COLD START','CYBER BOOT')
    if n!=s: write(f,n)
words=(('Sinta o frio de uma nova experiência','Entre no futuro neon'),('entre no gelo','conecte-se à rede'),('Criogênico','Cyberpunk'),('criogênico','cyberpunk'),('CRYOGENIC','PLAG'),('CRYO','CYBER'),('Cryo','Cyber'),('Gelo','Neon'),('gelo','neon'),('Frio','Cyber'),('frio','cyber'),('Frozen','Neon'),('frozen','neon'))
def cyber(t):
    for a,b in words: t=re.sub(r'(?<![\w])'+a+r'(?![\w])',b,t)
    return t
for f in glob.glob(R+'values*/*.xml'):
    patch(f,r'(<string\b[^>]*>)(.*?)(</string>)',lambda m:m[1]+cyber(m[2])+m[3],False)

# contador de temperatura vira porcentagem
W=J+'ui/screens/splash/WelcomeScreen.kt'
patch(W,r'val d = 24f - 297\.15f \* drop\(cut\.value\); String\.format\(.*?\.replace\([^)]*\)','String.format(Locale.US, "%.0f", 100f * drop(cut.value))',False)
patch(W,r'BootText\("\\u00B0C"','BootText("%"',False)

# flocos de neve viram chips
patch(J+'ui/components/CryoDock.kt',r'internal fun cryoSnowflakePath\(radius: Float\): Path = Path\(\)\.apply \{.*?\n\}\n','''internal fun cryoSnowflakePath(radius: Float): Path = Path().apply {
    fun square(k: Float) { val s = k * radius; moveTo(-s, -s); lineTo(s, -s); lineTo(s, s); lineTo(-s, s); close() }
    square(0.40f); square(0.18f)
    for (k in listOf(-0.22f, 0f, 0.22f)) {
        val d = k * radius; val a = 0.40f * radius; val b = 0.74f * radius
        moveTo(d, -a); lineTo(d, -b); moveTo(d, a); lineTo(d, b); moveTo(-a, d); lineTo(-b, d); moveTo(a, d); lineTo(b, d)
    }
}
''')
patch(J+'ui/screens/game/CryoTurbine.kt',r'private fun DrawScope\.flake\(ice0: Color\) \{.*?\n\}\n','''private fun DrawScope.flake(ice0: Color) {
    val r = size.minDimension / 2f; val c = center; val th = r * 0.0115f; val ice = lerp(ice0, Color.White, 0.30f)
    for (pass in 0..1) {
        val cc = if (pass == 0) ice.copy(alpha = 0.20f) else lerp(ice, Color.White, 0.55f); val w = if (pass == 0) th * 3.2f else th
        for (q in listOf(0.185f, 0.09f)) {
            val box = Path().apply { for (i in 0 until 4) { val p = at(c, r * q, i * 90f - 45f); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
            drawPath(box, cc, style = Stroke(w, join = StrokeJoin.Round))
        }
        for (i in 0 until 4) for (d in listOf(-0.07f, 0f, 0.07f)) { val a = i * 90f; val from = at(at(c, r * 0.132f, a), r * d, a + 90f); drawLine(cc, from, at(from, r * 0.11f, a), w, StrokeCap.Round) }
    }
}
''')
write(R+'drawable/ic_cryo_snowflake.xml','''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="M7,7h10v10h-10z M9,9v6h6v-6z M9,2h2v4h-2z M13,2h2v4h-2z M9,18h2v4h-2z M13,18h2v4h-2z M2,9h4v2h-4z M2,13h4v2h-4z M18,9h4v2h-4z M18,13h4v2h-4z" />
</vector>
''')

# cores cyberpunk
patch(J+'ui/components/CryoGlass.kt',r'private val CryogenicSpec = CryoSpec\(.*?\n\)\n','''private val CryogenicSpec = CryoSpec(
    ice = Color(0xFF00F0FF),
    iceSoft = Color(0xFF00B3D6),
    aurora = Color(0xFFFF2BD6),
    frost = Color(0xFFF2FDFF),
    deep = Color(0xFF0A0416),
    navy = Color(0xFF1A0A33)
)
''')
C='1|FF00F0FF:1,FF2D7BFF:1,FF8A2BFF:1,FFFF2BD6:1,FFFCEE0A:1'
patch(J+'setting/AllSettings.kt',r'stringSetting\("cryoCustomGradient", "[^"]*"\)','stringSetting("cryoCustomGradient", "'+C+'")')
patch(J+'ui/screens/content/settings/ThemeStudio.kt',r'"PlagPunk" to','"Cyberpunk" to "'+C+'",\n                        "PlagPunk" to')

# assinatura fixa e versionCode sempre maior, para instalar por cima
G='CryogenicLauncher/build.gradle.kts'
patch(G,r'versionCode = launcherVersionCode\b','versionCode = launcherVersionCode + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)')
patch(G,r'(versionNameSuffix = "-debug"\s*)if \(hasCryogenicKeystore\) signingConfig = signingConfigs\.getByName\("cryogenic"\)',lambda m:m[1]+'signingConfig = signingConfigs.getByName("debug").apply { storeFile = rootProject.file(".github/ci/debug.keystore"); storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android" }')

# icone novo: cyberpunk, com o V e o 2 prateados
S=1254; random.seed(2)
im=Image.new('RGB',(S,S),(8,3,18)); d=ImageDraw.Draw(im)
for y in (820,870,935,1015,1110,1225): d.line([(0,y),(S,y)],fill=(90,20,110),width=4)
for x in range(-900,S+900,170): d.line([(627+(x-627)*.22,820),(x,S)],fill=(90,20,110),width=4)
fw=Image.new('RGB',(S,S)); d=ImageDraw.Draw(fw)
for cx,cy,col in ((400,370,(190,60,255)),(920,370,(255,170,40)),(315,750,(255,40,60)),(985,825,(0,240,255))):
    for a in range(22):
        L=random.randint(190,270)
        for r in range(30,L,15):
            px=cx+r*math.cos(a*math.pi/11); py=cy+r*math.sin(a*math.pi/11)+r*r/900; q=2+4*r/L
            d.ellipse([px-q,py-q,px+q,py+q],fill=col)
im=ImageChops.add(im,ImageChops.add(fw,fw.filter(ImageFilter.GaussianBlur(16))))
def shape(draw,off=0,w=0):
    m=Image.new('L',(S,S)); draw(ImageDraw.Draw(m),off,w); return m
def neon(draw,top,bottom):
    im.paste((0,240,255),(0,0),shape(draw,-16,8)); im.paste((255,43,214),(0,0),shape(draw,16,8)); im.paste((5,2,12),(0,0),shape(draw,0,13))
    g=Image.new('RGB',(S,S)); gd=ImageDraw.Draw(g)
    for y in range(S):
        t=min(max((y-380)/620,0),1); gd.line([(0,y),(S,y)],fill=tuple(int(a+(b-a)*t) for a,b in zip(top,bottom)))
    im.paste(g,(0,0),shape(draw))
for pts in ([(474,670),(636,579),(636,1040),(474,949)],[(483,453),(622,374),(828,492),(828,731),(660,825),(660,563)]):
    neon(lambda dr,o,w,p=pts: dr.polygon([(x+o,y) for x,y in p],fill=255,outline=255,width=1) or (w and dr.line([(x+o,y) for x,y in p+p[:2]],fill=255,width=w*2,joint='curve')),(255,255,255),(185,175,235))
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-BoldOblique.ttf',400)
for ch,x in (('V',370),('2',880)):
    neon(lambda dr,o,w,ch=ch,x=x: dr.text((x+o,690),ch,font=font,fill=255,anchor='mm',stroke_width=w,stroke_fill=255),(255,255,255),(120,125,145))
fg=Image.new('RGB',(432,432),(8,3,18)); fg.paste(im.resize((368,368),Image.LANCZOS),(32,32)); fg.save(N+'ic_launcher_foreground.png')
Image.new('RGB',(432,432),(8,3,18)).save(N+'ic_launcher_backdrop.png')
for f in glob.glob(R+'mipmap-*dpi/ic_launcher*.webp'):
    s=Image.open(f).width
    out=im.resize((s,s),Image.LANCZOS).convert('RGBA')
    a=Image.new('L',(s*4,s*4)); ad=ImageDraw.Draw(a); box=[0,0,s*4-1,s*4-1]
    if 'round' in f: ad.ellipse(box,fill=255)
    else: ad.rounded_rectangle(box,s*.8,fill=255)
    out.putalpha(a.resize((s,s),Image.LANCZOS)); out.save(f,quality=95)
# sem icone monocromatico: o Android passa a mostrar o colorido
for f in glob.glob(R+'mipmap-anydpi*/ic_launcher*.xml'):
    patch(f,r'\s*<monochrome [^>]*/>','',False)

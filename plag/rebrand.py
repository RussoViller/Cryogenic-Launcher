import re,glob,random,math
from PIL import Image,ImageDraw,ImageFont,ImageFilter
M='CryogenicLauncher/src/main/'; R=M+'res/'; N=R+'drawable-nodpi/'
J=M+'java/com/russoviller/cryogenic/'
def read(f): return open(f,encoding='utf-8').read()
def write(f,s): open(f,'w',encoding='utf-8').write(s)
def sub(f,a,b,c=0):
    s=read(f); n=re.sub(a,b,s,count=c,flags=re.M)
    if n!=s: write(f,n)

# marca (os avisos de autoria ficam como estao)
P='CryogenicLauncher/gradle.properties'
sub(P,r'^(launcher_app_name\s*=).*',r'\1Plag Launcher')
sub(P,r'^(launcher_name\s*=).*',r'\1PlagLauncher')
def brand(t):
    if re.search('created by|criado por|RussoViller',t): return t
    for a,b in (('Cryogenic Launcher','Plag Launcher'),('CryoMods','PlagMods'),('Cryo-Mode','Plag-Mode'),('Cryogenic','Plag')): t=t.replace(a,b)
    return t
for f in glob.glob(R+'values*/*.xml'):
    sub(f,r'(<(string|item)\b[^>]*>)(.*?)(</\2>)',lambda m:m[1]+brand(m[3])+m[4])
for f in glob.glob(M+'java/**/*.kt',recursive=True):
    s=read(f)
    n=''.join(l if re.search(r'^\s*(\*|//|/\*)|created by|DIR|[Ff]older|[Pp]ath|File\(|RussoViller',l) else l.replace('Cryogenic Launcher','Plag Launcher') for l in s.splitlines(True))
    if n!=s: write(f,n)

# alinhar os nomes dos recursos de tema com as referências rebrandadas
# O brand() altera o valor de postSplashScreenTheme para AppTheme.Plag;
# as declarações e o Manifest precisam apontar para o mesmo recurso.
for f in (R+'values/themes.xml', R+'values-night/themes.xml'):
    sub(f, r'AppTheme\.Cryogenic', 'AppTheme.Plag')
sub(M+'AndroidManifest.xml', r'AppTheme\.Cryogenic', 'AppTheme.Plag')

# sem a aba Otimizacao
D=J+'ui/screens/content/DownloadScreen.kt'
sub(D,r'^.*CategoryItem\(backScreenViewModel\.downloadOptimizationScreen.*\n','')

# temas
G='1|FFFF8A00:1,FF7B4DFF:1,FFB4FF39:1'
A=J+'setting/AllSettings.kt'
sub(A,r'("launcherColorTheme",\s*)ColorThemeType\.CRYOGENIC',r'\1ColorThemeType.CUSTOM')
sub(A,r'stringSetting\("cryoCustomGradient", ""\)','stringSetting("cryoCustomGradient", "'+G+'")')
themes={'PlagPunk':G,
 'Neon':'1|FF00F0FF:1,FFFF2BD6:1,FFB4FF39:1',
 'Minecraft':'1|FF7CB342:1,FFC08A5A:1,FF3DD6D0:1',
 'Ano Novo':'1|FFFFD54A:1,FFFF4FD8:1',
 'Plag Fogos':'1|FFB026FF:1,FFFF2BD6:1,FFFF2D2D:1,FFFF7A18:1,FFFFC83D:1',
 'Plag Toxic V2':'1|FF0019FF:1,FF0066E0:1,FF00A6A0:1,FF12D860:1,FF22FF00:1',
 'Plag Prata':'1|FFFFFFFF:1,FFE6E0FF:1,FFC9BFFF:1,FFA99BE0:1,FF8B6FD0:1'}
pairs=',\n'.join('                        "%s" to "%s"'%p for p in themes.items())
code='''                    Text(text = "Temas do Plag", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = Color.White)
                    listOf(
@@
                    ).forEach { (name, gradient) ->
                        CryoTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                AllSettings.cryoCustomGradient.save(gradient)
                                AllSettings.launcherColorTheme.save(ColorThemeType.CUSTOM)
                                AllSettings.launcherCustomColor.save(gradient.substringAfter('|').substringBefore(':').toLong(16).toInt())
                                AllSettings.plagButtonCorner.save(when (name) { "Minecraft" -> 0; "Ano Novo" -> 10; else -> 6 })
                                AllSettings.cryoNeonEnabled.save(name != "Minecraft")
                                AllSettings.cryoGlowEnabled.save(name != "Minecraft")
                                AllSettings.cryoGradientAnimated.save(name != "Minecraft")
                                AllSettings.plagPunkFrame.save(name == "PlagPunk"); if (name == "PlagPunk") AllSettings.cryoNeonEnabled.save(false)
                                selected = ColorThemeType.CUSTOM
                            }
                        ) { Text(text = name) }
                    }
'''.replace('@@',pairs)
T=J+'ui/screens/content/settings/ThemeStudio.kt'
if 'Temas do Plag' not in read(T):
    sub(T,r'^(\s*ColorThemeType\.entries\.forEach \{ type ->\n)',lambda m:code+m[1],1)

# icone: usa a foto de plag/ se existir
S=1254
left=[(474,670),(637,579),(637,1040),(474,949)]
top=[(483,453),(622,374),(828,492),(828,731),(660,825),(660,563)]
photos=sorted(f for f in glob.glob('plag/*') if f.lower().endswith(('.jpg','.jpeg','.png')))
random.seed(2)
if photos:
    src=Image.open(photos[-1]).convert('RGB').resize((S,S))
    ImageDraw.Draw(src).polygon([(425,925),(625,905),(630,935),(780,940),(770,1125),(500,1115)],fill=(0,0,0))
else:
    src=Image.new('RGB',(S,S)); d=ImageDraw.Draw(src)
    for x,y,col in ((400,370,(190,60,255)),(925,375,(255,170,40)),(312,748,(255,45,50)),(985,825,(225,225,255))):
        for a in range(20):
            for r in range(25,250,14):
                px=x+r*math.cos(a*math.pi/10); py=y+r*math.sin(a*math.pi/10)
                d.ellipse([px-4,py-4,px+4,py+4],fill=col)
    d.polygon(top,fill=(245,242,255))
m=Image.new('L',(S,S)); ImageDraw.Draw(m).polygon(left,fill=255)
gr=Image.new('RGB',(S,S))
for y in range(579,1041):
    t=(y-579)/461
    ImageDraw.Draw(gr).line([(470,y),(640,y)],fill=(int(250-70*t),int(248-85*t),255))
src.paste(gr,(0,0),m)
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-BoldOblique.ttf',300)
def mask(off=0,w=0):
    m=Image.new('L',(S,S))
    ImageDraw.Draw(m).text((627+off,995+off),'V2',font=font,fill=255,anchor='mm',stroke_width=w,stroke_fill=255)
    return m
src.paste((0,230,255),(0,0),mask(0,26).filter(ImageFilter.GaussianBlur(22)))
for i in range(22,0,-2): src.paste((25,0,90),(0,0),mask(i,12))
src.paste((255,255,255),(0,0),mask(0,14)); src.paste((15,5,45),(0,0),mask(0,7))
g=Image.new('RGB',(S,S)); gd=ImageDraw.Draw(g)
cs=[(0,240,255),(40,90,255),(190,40,255),(255,50,170)]
for y in range(870,1131):
    t=min(max((y-890)/210,0),.999)*3; i=int(t); f=t-i
    gd.line([(0,y),(S,y)],fill=tuple(int(a+(b-a)*f) for a,b in zip(cs[i],cs[i+1])))
shine=Image.new('L',(S,S)); ImageDraw.Draw(shine).ellipse([300,760,950,975],fill=90)
g.paste((255,255,255),(0,0),shine); src.paste(g,(0,0),mask())
canvas=Image.new('RGB',(432,432)); canvas.paste(src.resize((340,340),Image.LANCZOS),(46,46))
canvas.save(N+'ic_launcher_foreground.png')
Image.new('RGB',(432,432)).save(N+'ic_launcher_backdrop.png')
mono=Image.new('RGBA',(S,S)); md=ImageDraw.Draw(mono)
for p in (left,top): md.polygon(p,fill='white')
c=Image.new('RGBA',(432,432)); c.alpha_composite(mono.resize((340,340)),(46,46)); c.save(N+'ic_launcher_monochrome.png')
for f in glob.glob(R+'mipmap-*dpi/ic_launcher*.webp'):
    s=Image.open(f).width
    im=src.resize((s,s),Image.LANCZOS).convert('RGBA')
    a=Image.new('L',(s*4,s*4)); ad=ImageDraw.Draw(a); box=[0,0,s*4-1,s*4-1]
    if 'round' in f: ad.ellipse(box,fill=255)
    else: ad.rounded_rectangle(box,s*.8,fill=255)
    im.putalpha(a.resize((s,s),Image.LANCZOS)); im.save(f,quality=95)

# fundo estilo Minecraft
random.seed(7); W,H=480,240
b=Image.new('RGB',(W,H)); d=ImageDraw.Draw(b)
for y in range(0,H,4):
    t=y/H; d.rectangle([0,y,W,y+3],fill=(int(8+60*t),int(4+8*t),int(25+80*t)))
for _ in range(220): d.point((random.randrange(W),random.randrange(150)),fill=(200,200,255))
d.rectangle([400,20,423,43],fill=(240,240,215))
for x,y,col in ((70,55,(190,60,255)),(170,35,(255,180,40)),(300,60,(255,50,60)),(355,100,(235,235,255))):
    for a in range(16):
        for r in range(6,34,4):
            px=x+int(r*math.cos(a*math.pi/8)); py=y+int(r*math.sin(a*math.pi/8)+r*r/140)
            d.rectangle([px,py,px+1,py+1],fill=col)
def land(base,amp,top_c,side,ph):
    for x in range(0,W,8):
        h=int((base+amp*math.sin(x/47+ph)+amp/2*math.sin(x/19+ph))//8*8)
        d.rectangle([x,h,x+7,H],fill=side); d.rectangle([x,h,x+7,h+3],fill=top_c)
land(165,18,(45,30,95),(30,18,65),1); land(198,12,(50,190,90),(75,45,35),4)
for x in (40,120,392,448):
    d.rectangle([x,168,x+7,202],fill=(60,35,25)); d.rectangle([x-12,148,x+19,170],fill=(30,115,75)); d.rectangle([x-4,136,x+11,148],fill=(40,140,90))
b=b.resize((1920,960),Image.NEAREST); b.save(N+'img_cryo_wallpaper.webp',quality=92)
b.crop((0,0,960,960)).resize((640,640),Image.NEAREST).save(N+'img_cryo_card_wallpapers.webp',quality=92)

if 'Plag Launcher V2 is an unofficial' not in read('NOTICE'):
    write('NOTICE',read('NOTICE')+'\nPlag Launcher V2 is an unofficial modified version of Cryogenic Launcher, changed on 2027-01-01.\n')

assert 'Temas do Plag' in read(T), 'temas'
assert 'downloadOptimizationScreen, {' not in read(D), 'otimizacao'
assert 'ColorThemeType.CUSTOM' in read(A), 'tema padrao'
assert 'Plag Launcher' in read(P), 'nome'

# CI: validação do alinhamento dos recursos AppTheme.Plag.

# botoes estilo Plag + neon ligado por padrao
sub(A,r'(boolSetting\("cryo(?:NeonEnabled|GlowEnabled|GradientAnimated)",\s*)false',r'\1true')
sub(A,r'(intSetting\("launcherCustomColor",\s*)Color\.Blue\.toArgb\(\)',r'\g<1>0xFFFF8A00.toInt()')
sub(A,r'^(\s*)(val cryoNeonEnabled = )',r'\1val plagButtonCorner = intSetting("plagButtonCorner", 6, 0..24)\n\1\2')
B=J+'ui/components/CryoButtons.kt'
sub(B,r'private val CryoButtonShape = RoundedCornerShape\(14\.dp\)','private val CryoButtonShape get() = RoundedCornerShape(com.russoviller.cryogenic.setting.AllSettings.plagButtonCorner.state.dp)')
assert 'plagButtonCorner' in read(A) and 'plagButtonCorner' in read(B), 'botoes'

sub(A,r'("cryoNeonEnabled",\s*)true',r'\1false')
sub(A,r'^(\s*)(val plagButtonCorner = )',r'\1val plagPunkFrame = boolSetting("plagPunkFrame", true)\n\1\2')
sub(B,r'private val CryoButtonShape get\(\) = ','private val CryoButtonShape: androidx.compose.ui.graphics.Shape get() = if (com.russoviller.cryogenic.setting.AllSettings.plagPunkFrame.state) PlagPunkCut else ')
sub(B,r'^(\s*)\.clip\(buttonShape\)\n',r'\g<0>\1.plagPunkFrame(buttonShape)\n',1)
C=J+'ui/components/CryoGlass.kt'
sub(C,r'(fun Modifier\.cryoGlass\(\n\s*shape: Shape = )cryoGlassShape\(\)',r'\1if (com.russoviller.cryogenic.setting.AllSettings.plagPunkFrame.state) PlagPunkCut else cryoGlassShape()')
sub(C,r'(fun Modifier\.cryoGlass\([\s\S]*?window: Boolean = false\n)\): Modifier \{\n',r'\1): Modifier = plagPunkFrame(shape).cryoGlassBase(shape, alpha, glow, selected, cornerRadius, opaque, window)\n\n@Composable\nprivate fun Modifier.cryoGlassBase(\n    shape: Shape, alpha: Float, glow: Boolean, selected: Boolean, cornerRadius: Dp, opaque: Boolean, window: Boolean\n): Modifier {\n')
assert 'plagPunkFrame' in read(B) and 'cryoGlassBase' in read(C) and 'val plagPunkFrame' in read(A), 'punk'

# menu no topo, cartao do player e fundo proprio
import glob
from PIL import Image
f=sorted(glob.glob('plag/fundo/*'))
if f: Image.open(f[-1]).convert('RGB').save(N+'img_cryo_wallpaper.webp',quality=92)
sub(J+'ui/components/CryoSidebar.kt',r'(onRight: Boolean = false\n\) \{\n)(    val body)',r'\1    return PlagTopBar(entries)\n\2')
P=J+'ui/screens/main/MainScreen.kt'
s=open(P,encoding='utf-8').read()
a='if (!sidebarRight && !inCompanionScreen) sidebarBlock()'; b='if (sidebarRight && !inCompanionScreen) sidebarBlock()'
assert a in s and b in s
s=s.replace(a,'if (!inCompanionScreen) com.russoviller.cryogenic.ui.components.PlagPlayerCard()').replace(b,'')
i=s.rfind('\n',0,s.rfind('Row(',0,s.index('.onSizeChanged { rowWidth')))+1
d=0
for j in range(s.index(') {\n',i)+2,len(s)):
    d+=(s[j]=='{')-(s[j]=='}')
    if d==0: break
s=s[:i]+'    Column(Modifier.fillMaxSize()) {\n    if (!inCompanionScreen) sidebarBlock()\n'+s[i:j+1]+'\n    }'+s[j+1:]
open(P,'w',encoding='utf-8').write(s)

# botoes originais no cabecalho, cartao maior sem riscos
def rep(f,a,b):
    s=open(f,encoding='utf-8').read(); assert a in s,(f,a)
    open(f,'w',encoding='utf-8').write(s.replace(a,b,1))
U=J+'ui/components/'
S=U+'CryoSidebar.kt'
rep(S,'return PlagTopBar(entries)\n','if (DesktopMode.active) return PlagTopBar(entries)\n    androidx.compose.runtime.SideEffect { plagNav = entries }\n    return\n')
imports=''.join('import androidx.compose.foundation.'+x+'\n' for x in ('horizontalScroll','rememberScrollState','layout.width','layout.padding','layout.Arrangement'))
s=open(S,encoding='utf-8').read().replace('\nimport ','\n'+imports+'import ',1)
s+='''
internal var plagNav by androidx.compose.runtime.mutableStateOf<List<CryoNavEntry>>(emptyList())

@Composable
fun PlagNavRow(modifier: Modifier = Modifier) {
    val slab = remember { IceSlab() }
    slab.Animate()
    val colors = CryoTheme.spec.gradient ?: listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice, CryoGlassColors.Aurora)
    Row(
        modifier.padding(horizontal = 6.dp).horizontalScroll(rememberScrollState())
            .then(if (plagNav.any { it.selected }) Modifier.alone(SlabPainter(slab, colors, CryoGlassColors.Ice, CryoGlassColors.Deep, cryoLiquid)) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        plagNav.forEach { NavPlate(it, slab, Modifier.width(118.dp)) }
    }
}
'''
open(S,'w',encoding='utf-8').write(s)
sub(J+'ui/screens/main/PhoneTopBar.kt',r'Spacer\(Modifier\.weight\(1f\)\)\s*Interface2Button\(\)','com.russoviller.cryogenic.ui.components.PlagNavRow(Modifier.weight(1f))')
H=U+'PlagHome.kt'
rep(H,'width(150.dp)','width(200.dp)')
rep(H,'plagPunkFrame(PlagPunkCut).clip','plagPunkFrame(PlagPunkCut, stripes = false).clip')
rep(H,'    Box(\n','    val steve = remember { runCatching { context.assets.open("skin/steve.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }\n    Box(\n')
rep(H,'padding(12.dp)) { if (skin != null) drawPlayer(skin, cape) }','padding(4.dp)) { (skin ?: steve)?.let { drawPlayer(it, cape) } }')
F=U+'PlagPunkFrame.kt'
rep(F,'plagPunkFrame(shape: Shape)','plagPunkFrame(shape: Shape, stripes: Boolean = true)')
rep(F,'if (size.height > 72.dp.toPx())','if (stripes && size.height > 72.dp.toPx())')

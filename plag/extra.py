import re,glob,os,shutil
from PIL import Image,ImageDraw
M='CryogenicLauncher/src/main/'; R=M+'res/'; N=R+'drawable-nodpi/'

# icone: a foto enviada, sem redesenhar
photos=sorted(f for f in glob.glob('plag/*') if f.lower().endswith(('.jpg','.jpeg','.png')))
if photos:
    src=Image.open(photos[-1]).convert('RGB').resize((1254,1254))
    c=Image.new('RGB',(432,432)); c.paste(src.resize((340,340),Image.LANCZOS),(46,46))
    c.save(N+'ic_launcher_foreground.png')
    for f in glob.glob(R+'mipmap-*dpi/ic_launcher*.webp'):
        s=Image.open(f).width
        im=src.resize((s,s),Image.LANCZOS).convert('RGBA')
        a=Image.new('L',(s*4,s*4)); d=ImageDraw.Draw(a); box=[0,0,s*4-1,s*4-1]
        if 'round' in f: d.ellipse(box,fill=255)
        else: d.rounded_rectangle(box,s*.8,fill=255)
        im.putalpha(a.resize((s,s),Image.LANCZOS)); im.save(f,quality=95)

# intro: video de plag/ vira res/raw/plag_intro.mp4
videos=sorted(glob.glob('plag/*.mp4'))
if videos:
    os.makedirs(R+'raw',exist_ok=True); shutil.copy(videos[-1],R+'raw/plag_intro.mp4')

# a intro passa a ser a tela que abre o app
P=M+'AndroidManifest.xml'; s=open(P,encoding='utf-8').read()
if 'PlagIntroActivity' not in s:
    s,n=re.subn(r'\s*<intent-filter>(?:(?!</intent-filter>).)*?category\.LAUNCHER.*?</intent-filter>','',s,count=1,flags=re.S)
    assert n==1,'launcher nao encontrado'
    s=s.replace('</application>','''    <activity
            android:name="com.russoviller.cryogenic.ui.activities.PlagIntroActivity"
            android:exported="true"
            android:screenOrientation="sensorLandscape"
            android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"
            android:theme="@android:style/Theme.Black.NoTitleBar.Fullscreen">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>''')
    open(P,'w',encoding='utf-8').write(s)

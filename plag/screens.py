import re
J='CryogenicLauncher/src/main/java/com/russoviller/cryogenic/ui/screens/splash/'
def patch(f,old,new):
    s=open(J+f,encoding='utf-8').read()
    assert old in s,(f,old)
    open(J+f,'w',encoding='utf-8').write(s.replace(old,new))

# boas-vindas originais do Cryogenic, com a marca do Plag
W='WelcomeScreen.kt'
patch(W,'BootText("CRYOGENIC", 60.sp','BootText("PLAG LAUNCHER V2", 40.sp')
patch(W,'BootText("LAUNCHER", 17.sp, Color.White, spacing = 13.sp)','BootText("By: Cryogenic Launcher", 15.sp, Color.White, spacing = 2.sp)')
patch(W,'BootText("CRYOGENIC", 11.sp','BootText("PLAG LAUNCHER V2", 11.sp')
patch('UnpackScreen.kt','{ SetupExperience(items, onAgreeClick) }','{ PlagSetup(items, onAgreeClick) }')

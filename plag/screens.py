import re
J='CryogenicLauncher/src/main/java/com/russoviller/cryogenic/ui/screens/splash/'
def patch(f,old,new,count=0,regex=False):
    s=open(J+f,encoding='utf-8').read()
    s,n=re.subn(old if regex else re.escape(old),lambda m:new,s,count=count,flags=re.S)
    assert n,(f,old)
    open(J+f,'w',encoding='utf-8').write(s)

W='WelcomeScreen.kt'
patch(W,'BootText("CRYOGENIC", 60.sp','BootText("PLAG LAUNCHER V2", 40.sp')
patch(W,'BootText("LAUNCHER", 17.sp, Color.White, spacing = 13.sp)','BootText("By: Cryogenic Launcher", 15.sp, Color.White, spacing = 2.sp)')
patch(W,'CRYO CORE // COLD START','PLAG CORE // COLD START')
patch(W,'BootText("CRYOGENIC", 11.sp','BootText("PLAG LAUNCHER V2", 11.sp')

# abertura estilo Cryogenic e, em seguida, as boas-vindas do Plag
patch(W,r'\n        WelcomeExperience\(\n            modifier = modifier,.*?\n    \}\n\}\n','''
        var entrada by remember { mutableStateOf(true) }
        LaunchedEffect(isVisible) {
            if (isVisible) {
                kotlinx.coroutines.delay(5800)
                entrada = false
            }
        }
        if (entrada) {
            WelcomeExperience(modifier = modifier, isVisible = isVisible, canStart = true, hasTerms = false, onFinished = { entrada = false }) { _ -> }
        } else {
            PlagWelcome(canStart = !agreementRequired || agreementChecked, onStart = onFinished) { termsModifier ->
                WelcomeTerms(
                    availableAgreement = availableAgreement,
                    agreementChecked = agreementChecked,
                    onAgreementCheckedChange = { agreementChecked = it },
                    onAgreementRequiredChange = { agreementRequired = it },
                    modifier = termsModifier
                )
            }
        }
    }
}
''',count=1,regex=True)

patch('UnpackScreen.kt','{ SetupExperience(items, onAgreeClick) }','{ PlagSetup(items, onAgreeClick) }')

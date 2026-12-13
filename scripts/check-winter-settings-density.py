from pathlib import Path
import math,re
root=Path(__file__).resolve().parents[1]
ui=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
s=(ui/'NebulaWinter.java').read_text(encoding='utf-8')
p=(ui/'NebulaSettingsFragment.java').read_text(encoding='utf-8')
r=(ui/'NebulaRow.java').read_text(encoding='utf-8')
w=(ui/'NebulaWallpaperPreview.java').read_text(encoding='utf-8')
assert 'FrameLayout sample=new NebulaWallpaperPreview(c)' in s
assert 'Theme.getCachedWallpaperNonBlocking()' in w and 'Theme.key_chat_wallpaper' in w
assert 'NebulaGlass.reduced()' in s and 'isPowerSaveMode()' in s
for name in ['NebulaLoginStyle.java','NebulaConnectFragment.java','NebulaSettingsFragment.java']:
 assert 'new NebulaWinter.Trim(' in (ui/name).read_text(encoding='utf-8'),name
assert 'setMinimumHeight(AndroidUtilities.dp(subtitle.getVisibility() == VISIBLE ? 66 : 60))' in r
assert 'COMPLEX_UNIT_SP, 17' in r
assert p.count('.title("NebulaLink")')==1
coords=re.search(r'float x=w\*\(\.16f\+\.68f\*i/9f\).*?float y=2\.5f\+\(i%3\)\*1\.25f\+h\*\(\.38f\*u\+\.43f\*u\*u\);',s,re.S)
assert coords and 'if (LocaleController.isRTL) x=w-x;' in coords[0]
cases=0
for width in (72,128,280,392):
 for height in (36,48,60,74):
  for i in range(10):
   for rtl in (False,True):
    last=-1
    for frame in range(20):
     u=frame/20
     x=width*(.16+.68*i/9)+2.4*math.sin(u*4+i)
     if rtl: x=width-x
     y=2.5+(i%3)*1.25+height*(.38*u+.43*u*u)
     assert .10*width < x < .90*width and last < y < height
     if frame==0: assert 2<y<6
     last=y
    cases+=1
print(f'{cases} drop paths stay inside controls and start near top; RTL, layout, wallpaper source and motion guards checked')
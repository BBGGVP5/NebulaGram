#!/usr/bin/env python3
"""Verify compact Nebula settings links and excluded legacy destinations."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ui = ROOT / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
links = (ui / 'NebulaSettingsLinks.java').read_text(encoding='utf-8')
section = (ui / 'NebulaSectionFragment.java').read_text(encoding='utf-8')

assert '.appendQueryParameter("s", Integer.toString(section))' in links
assert '.appendQueryParameter("r", Integer.toString(index))' in links
assert 'uri.getQueryParameter("s")' in links and 'uri.getQueryParameter("section")' in links
assert 'uri.getQueryParameter("focus")' in links and 'uri.getQueryParameter("key")' in links
routing = (ui / 'NebulaSettingsSearch.java').read_text(encoding='utf-8')
assert 'NebulaSettingsSearch.openSection(host, section, focus, row)' in links
assert '.focusRowIndex(row)' in routing and 'focusRowIndex(content, new int[]{0}, focusIndex)' in section
assert 'section >= 0 && section <= NebulaSectionFragment.SECTION_GLASS' in routing
assert 'SECTION_GLASS = 12' in section
assert 'buildChats(context); buildMessages(context); buildProfile(context)' not in section
assert 'buildTabs(context); buildFolders(context)' not in section
assert 'section == -15' not in routing
assert 'link.appendQueryParameter("focus", title)' not in links
import re
for fragment, target in {
        'AudioSettings': -30, 'LocalAudioSettings': -30, 'Speech': -30, 'BrowserSettings': -24,
        'IconPacks': -25, 'InlineResults': -62, 'SavedTags': -78, 'SwipeSettings': -82,
        'Memory': -81, 'AiRoles': -83, 'AiServices': -80, 'AiHistorySettings': -84
}.items():
    source = (ui / ('Nebula' + fragment + 'Fragment.java')).read_text(encoding='utf-8')
    routes = re.findall(r'NebulaSettingsLayout\.wrap\([^;]+?,\s*(-?\d+)\);', source)
    assert routes and set(routes) == {str(target)}, (fragment, target, routes)
    assert f'section == {target})' in routing, (fragment, target)
assert 'Reserved settings search history ID' in routing
for screen in ['NebulaSettingsFragment.java', 'NebulaSettingsHubFragment.java', 'NebulaSettingsSearch.java']:
    assert '"Конфиденциальность", "Privacy"' not in (ui / screen).read_text(encoding='utf-8')
ios = ROOT / 'platform/ios/overlay/submodules/SettingsUI/Sources/NebulaSettingsController.swift'
assert 'Конфиденциальность' not in ios.read_text(encoding='utf-8')

print('Compact setting links, legacy-link compatibility and row focus passed')


# Execute the actual NebulaRow listener ownership methods through an Android View fixture.
import subprocess
row = (ui / 'NebulaRow.java').read_text(encoding='utf-8')
methods = row[row.index('    private View.OnLongClickListener featureLongClick'):row.index('    public NebulaRow(@NonNull Context context)')]
assert 'row.bindSettingsLinkLongClick' in links
work = ROOT / 'build/row-long-press-check'
work.mkdir(parents=True, exist_ok=True)
source = 'class View {interface OnLongClickListener {boolean onLongClick(View v);} OnLongClickListener listener; public void setOnLongClickListener(OnLongClickListener value){listener=value;} boolean performLongClick(){return listener!=null&&listener.onLongClick(this);}} class Row extends View {' + methods + '} public class RowLongPressCheck {public static void main(String[] args){int[] calls={0,0}; Row row=new Row(); View.OnLongClickListener edit=v->{calls[0]++;return true;}; View.OnLongClickListener copy=v->{calls[1]++;return true;}; row.setOnLongClickListener(edit); for(int i=0;i<4;i++){row.bindSettingsLinkLongClick(copy);row.performLongClick();} if(calls[0]!=4||calls[1]!=0)throw new AssertionError("Binding stole feature long press"); row.setOnLongClickListener(null);row.performLongClick();if(calls[1]!=1)throw new AssertionError("Fallback not restored"); row.setOnLongClickListener(edit);row.performLongClick();if(calls[0]!=5)throw new AssertionError("Late feature listener ignored"); Row plain=new Row();plain.bindSettingsLinkLongClick(copy);plain.performLongClick();if(calls[1]!=2)throw new AssertionError("Plain row link missing"); plain.bindSettingsLinkLongClick(null);if(plain.performLongClick())throw new AssertionError("Removed fallback active");System.out.println("Custom long presses survive repeated link binding; plain-row links still work");}}'
(work / 'RowLongPressCheck.java').write_text(source, encoding='utf-8')
subprocess.run(['javac','-encoding','UTF-8','-d',str(work),str(work/'RowLongPressCheck.java')],check=True)
subprocess.run(['java','-cp',str(work),'RowLongPressCheck'],check=True)

"""Guard the requested settings hierarchy and full-page tools/task presentation."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
ui=root/'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
home=(ui/'NebulaSettingsFragment.java').read_text(encoding='utf-8')
body=home[home.index('private void buildSections('):home.index('private NebulaRow hub(')]
# Keep the existing groups; NebulaLink is a first, direct settings row, not a second brand block.
assert '"NebulaGram"' not in body and 'new NebulaIconArt(' not in body
assert body.count('.title("NebulaLink")') == 1
assert body.index('.title("NebulaLink")') < body.index('main.add(hub(')
assert 'presentFragment(new NebulaMenuFragment())' in body
assert '.settingsLandingSize()' in home[home.index('private NebulaRow hub('):]
assert 'tunnel.status' not in home and 'refreshLinkStatus' not in home
assert 'new NebulaSettingsShortcuts' in body and 'searchHeader.addView(searchBox' in home
assert 'clearSearch(invoked)' in home and 'SECTION_CHATS' in body and 'SECTION_TABS' in body
headers = ['"Подключение и аккаунт"', '"Интерфейс"', '"Медиа и помощники"', '"О NebulaGram"', 'artwork(R.drawable.nebula_set_about)']
positions = [body.index(text) for text in headers]
assert positions == sorted(positions) and body.count('NebulaCard.header(') == 4
assert 'row.subtitle(NebulaText.text(detailRu, detailEn), false)' in home
assert 'sections.addView(about,' in body
assert 'NebulaFeedFragment' not in body and 'Лента каналов' not in body
assert 'NebulaSupportFragment' not in body and 'NebulaMessageToolsFragment' not in body
assert '"Чаты", "Chats"' in body and 'Браузер и блокировка рекламы' not in body
hub=(ui/'NebulaSettingsHubFragment.java').read_text(encoding='utf-8')
assert hub.count('.settingsLandingSize()') == 2 and '.compact()' not in hub
for target in ['NebulaAiSettingsFragment','NebulaTranslationFragment','NebulaMessageToolsFragment','NebulaTasksFragment']:
    assert target in hub,target
section=(ui/'NebulaSectionFragment.java').read_text(encoding='utf-8')
for method in ('link', 'preference', 'toggle', 'feature', 'tabToggle'):
    body = section.split('private NebulaRow ' + method + '(', 1)[1].split('\n    }', 1)[0]
    assert '.settingsLandingSize().trailing(' in body, method
about=section[section.index('private void buildAbout('):section.index('private String versions(')]
general=section[section.index('private void buildGeneral('):section.index('private void buildAbout(')]
assert '.title("NebulaLink")' in general and 'new NebulaMenuFragment()' in general
assert 'new Entry(-65, "NebulaLink"' in (ui/'NebulaSettingsSearch.java').read_text(encoding='utf-8')
assert 'NebulaSupportFragment' in about and 'NebulaCommunityCard' in about and 'NebulaUpdateSettingsSheet.show(this)' in about
assert 'NebulaBrowserSettingsFragment' in general and 'NebulaAccountsFragment' in general and 'NebulaBotsFragment' in general and 'NebulaScheduledStoriesFragment' in general
for file in ['NebulaTasksFragment.java','NebulaTaskEditorFragment.java','NebulaMessageToolsFragment.java']:
    assert 'new NebulaSettingsHero' in (ui/file).read_text(encoding='utf-8'),file
tools=(ui/'NebulaMessageToolsFragment.java').read_text(encoding='utf-8')
assert 'if (popup) grid.addEmoji' in tools and 'else card.add(new NebulaRow' in tools
assert 'NebulaFormUi.group(column, t("Действия"' in tools
editor=(ui/'NebulaAiServiceEditorFragment.java').read_text(encoding='utf-8')
assert 'NebulaFormUi.cardField' in editor and 'NebulaButton.STYLE_TEXT' in editor
link=(ui/'NebulaMenuFragment.java').read_text(encoding='utf-8')
assert 'new NebulaSettingsHero' not in link
assert 'if (SCREEN_HOME.equals(screenId)) {\n            buildHome(context, sections);' in link
home=link[link.index('private void buildHome('):link.index('private void openTarget(')]
assert home.count('new NebulaConnectionCard(')==1 and home.count('card.add(new NebulaRow(')==3
assert 'new NebulaServersFragment()' in home and 'new NebulaSubscriptionsFragment()' in home
assert 'openTarget(SCREEN_ADVANCED)' in home and 'more.addSubItem(PASTE,' in home
assert 'menuActions.put(id, row)' in home and 'menuActions.get(id)' in link
row=(ui/'NebulaRow.java').read_text(encoding='utf-8')
icons=row[row.index('public NebulaRow icon('):row.index('public NebulaRow artwork(')]
assert 'NebulaSettingsIcons.resource(resource)' in icons and 'animatedEmoji(' not in icons
assert not (ui/'NebulaSettingsEmoji.java').exists() and not (ui/'NebulaProfileEmoji.java').exists()
profile=(ui/'NebulaProfileArt.java').read_text(encoding='utf-8')
assert 'drawActionEmoji' not in profile
assert not (ui/'NebulaShieldDrawable.java').exists()
native=(root/'patches/android/0183-settings-emoji-replay-profile-controls.patch').read_text(encoding='utf-8')
assert 'replayPage(resumedView)' in native and 'fragmentView instanceof app.nebulagram.ui.NebulaSettingsLayout' in native
assert 'ProfileActionsView.java' not in native
print('Settings organization: interface/features/security/NebulaGram groups, support/community/updates in About, grouped chat/AI/tools/tasks, browser under General, emoji introductions and compact message sheet retained')

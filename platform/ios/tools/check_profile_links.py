"""Early source guard for link gestures on the patched native profile item."""
import re
from pathlib import Path


ITEM = Path(
    'submodules/TelegramUI/Components/PeerInfo/PeerInfoScreen/Sources/'
    'ListItems/PeerInfoScreenLabeledValueItem.swift'
)


def check(tree: Path) -> None:
    source = (tree / ITEM).read_text(encoding='utf-8')
    obsolete = re.search(r'\blinkItemAtPoint\s*\(', source)
    if obsolete:
        line = source.count('\n', 0, obsolete.start()) + 1
        raise ValueError(f'{ITEM}:{line}: obsolete profile link resolver still referenced')

    gesture = source.split('self.containerNode.shouldBegin', 1)[-1].split(
        'self.containerNode.activated', 1
    )[0]
    if not re.search(
        r'if self\.linkHitAtPoint\(point\) != nil \{\s*return false\s*\}', gesture
    ):
        raise ValueError('Profile context gesture must defer to links under the touch')
    for required in (
        'private func linkHitAtPoint(',
        'strongSelf.linkHitAtPoint(point)',
        'self.linkHitAtPoint(location)',
        'self.linkHitAtPoint(point)',
        'resolve(in: self.textNode,',
        'resolve(in: self.additionalTextNode,',
    ):
        if required not in source:
            raise ValueError(f'Missing profile link wiring: {required}')

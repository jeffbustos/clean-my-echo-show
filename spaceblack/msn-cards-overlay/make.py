"""Generate the MSN landscape story-card layout from the app's own layout.

    python3 make.py <apktool-decoded app> <output res directory>

Reads res/layout/sapphire_native_feed_card_content.xml from the decoded app and writes
res/layout-land/ with the thumbnail beside the headline instead of above it. The output is
derived from Microsoft's layout, so it stays in build/ and is never committed.
"""
import sys
import xml.etree.ElementTree as E
from pathlib import Path

decoded, out = Path(sys.argv[1]), Path(sys.argv[2])
target = 'com.microsoft.amp.apps.bingnews'
name = 'sapphire_native_feed_card_content.xml'
root = E.parse(decoded / 'res/layout' / name).getroot()

A = '{http://schemas.android.com/apk/res/android}'
C = '{http://schemas.android.com/apk/res-auto}'
D = '{http://schemas.android.com/apk/prv/res/' + target + '}'
E.register_namespace('android', A[1:-1])
E.register_namespace('app', D[1:-1])

idbase = '@id/sa_hp_native_list_item_'
nodes = {n.get(A + 'id'): n for n in root.iter()}

# A 200 x 112 dp thumbnail on the left, filled by its image.
card = nodes[idbase + 'image_container']
image = nodes[idbase + 'image']
card.set(A + 'layout_width', '200dp')
card.set(A + 'layout_height', '112dp')
for k in ('layout_constraintBottom_toTopOf', 'layout_constraintEnd_toEndOf'):
    del card.attrib[C + k]
image.set(A + 'layout_height', 'match_parent')
image.attrib.pop(A + 'minHeight')

# Headline and abstract to the right of the thumbnail.
for key in ['title', 'abstract']:
    n = nodes[idbase + key]
    n.set(A + 'layout_width', '0dp')
    n.set(A + 'layout_marginStart', '16dp')
    n.attrib.pop(C + 'layout_constraintStart_toStartOf')
    n.set(C + 'layout_constraintStart_toEndOf', idbase + 'image_container')
    n.set(C + 'layout_constraintEnd_toEndOf', 'parent')
title = nodes[idbase + 'title']
title.attrib.pop(C + 'layout_constraintBottom_toTopOf')
title.set(C + 'layout_constraintTop_toTopOf', 'parent')
abstract = nodes[idbase + 'abstract']
abstract.attrib.pop(C + 'layout_constraintBottom_toTopOf')
abstract.set(C + 'layout_constraintTop_toBottomOf', idbase + 'title')

# Source line under the thumbnail.
provider = nodes[idbase + 'provider_group']
provider.set(C + 'layout_constraintTop_toBottomOf', idbase + 'image_container')
root.set(A + 'minHeight', '146dp')

# An overlay must name the target's resources explicitly: @x/y becomes @*target:x/y,
# and app: attributes use the target's private namespace.
for n in root.iter():
    for k, v in list(n.attrib.items()):
        if v.startswith('@') and not v.startswith('@android:'):
            v = '@*' + target + ':' + v[1:]
        nk = k.replace(C, D)
        del n.attrib[k]
        n.set(nk, v)

(out / 'layout-land').mkdir(parents=True, exist_ok=True)
E.ElementTree(root).write(out / 'layout-land' / name, encoding='utf-8', xml_declaration=True)

"""Patch only ActivityRecord in the matching checkers services.jar disassembly."""
import sys
from pathlib import Path
p=Path(sys.argv[1])
s=p.read_text()
record='Lcom/android/server/wm/ActivityRecord;'
helper='Lcom/android/server/wm/EchoAppLayout;'
field=f'{record}->mEchoAppLayout:I'

def replace_once(old,new):
    global s
    if s.count(old)!=1: raise ValueError('Unexpected ROM at '+old[:100])
    s=s.replace(old,new)

def prepend(method,locals_,body):
    anchor=f'.method {method}\n    .locals {locals_}\n'
    replace_once(anchor,anchor+'\n'+body+'\n')

replace_once('# instance fields','# instance fields\n.field private final mEchoAppLayout:I')
old='    iget v0, v0, Landroid/content/pm/ActivityInfo;->screenOrientation:I\n\n    invoke-virtual {v7, v0}'
replace_once(old,f'''    invoke-static {{v0}}, {helper}->mode(Landroid/content/pm/ActivityInfo;)I
    move-result v1
    iput v1, v7, {field}
    iget v0, v0, Landroid/content/pm/ActivityInfo;->screenOrientation:I
    if-eqz v1, :echo_manifest_done
    const/4 v0, 0x0
    :echo_manifest_done
    invoke-virtual {{v7, v0}}''')
prepend('setRequestedOrientation(I)V',2,f'''    iget v0, p0, {field}
    if-eqz v0, :echo_orientation_done
    const/4 p1, 0x0
    :echo_orientation_done''')
# Skip fixed aspect and fixed orientation size compat only for fullscreen target activities.
for method,local,ret in [('private applyAspectRatio(Landroid/graphics/Rect;Landroid/graphics/Rect;Landroid/graphics/Rect;)V',8,'return-void'),('shouldUseSizeCompatMode()Z',2,'const/4 v0, 0x0\n    return v0')]:
    prepend(method,local,f'''    iget v0, p0, {field}
    if-eqz v0, :echo_stock
    invoke-virtual {{p0}}, {record}->inMultiWindowMode()Z
    move-result v0
    if-nez v0, :echo_stock
    {ret}
    :echo_stock''')

anchor='    .line 6571\n    :cond_3\n    :goto_0\n'
replace_once(anchor,anchor+f'''    iget v1, p0, {field}
    const/16 v0, 160
    if-lt v1, v0, :echo_check_player
    invoke-virtual {{p0}}, {record}->inMultiWindowMode()Z
    move-result v0
    if-nez v0, :echo_config_done
    invoke-virtual {{p0}}, {record}->getResolvedOverrideConfiguration()Landroid/content/res/Configuration;
    move-result-object v0
    invoke-static {{v0, p1, v1}}, {helper}->newsResources(Landroid/content/res/Configuration;Landroid/content/res/Configuration;I)V
    goto :echo_config_done
    :echo_check_player
    const/4 v0, 0x3
    if-ne v0, v1, :echo_check_tablet
    invoke-virtual {{p0}}, {record}->inMultiWindowMode()Z
    move-result v1
    if-nez v1, :echo_config_done
    invoke-virtual {{p0}}, {record}->getResolvedOverrideConfiguration()Landroid/content/res/Configuration;
    move-result-object v0
    invoke-static {{v0, p1}}, {helper}->playerResources(Landroid/content/res/Configuration;Landroid/content/res/Configuration;)V
    goto :echo_config_done
    :echo_check_tablet
    const/4 v0, 0x2
    if-ne v0, v1, :echo_config_done
    invoke-virtual {{p0}}, {record}->inMultiWindowMode()Z
    move-result v1
    if-nez v1, :echo_config_done
    invoke-virtual {{p0}}, {record}->getResolvedOverrideConfiguration()Landroid/content/res/Configuration;
    move-result-object v0
    invoke-static {{v0, p1}}, {helper}->resources(Landroid/content/res/Configuration;Landroid/content/res/Configuration;)V
    :echo_config_done
''')
p.write_text(s)

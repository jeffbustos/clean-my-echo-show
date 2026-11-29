#!/usr/bin/env python3
"""Adds the two SbNav hooks to SystemUI's decoded NavigationBarView.smali (apktool output). Fails loudly if the
expected code isn't there, so a different SystemUI build is never patched blindly."""
import sys
path = sys.argv[1]
s = open(path).read()

# 1. End of onAttachedToWindow: SystemUI registers its touch-area listener with `this` overwritten in p0. Keep p0,
#    register theirs from v1, then attach SbNav (registered second, so its touch area wins).
old_attach = """    iget-object p0, p0, Lcom/android/systemui/statusbar/phone/NavigationBarView;->mOnComputeInternalInsetsListener:Landroid/view/ViewTreeObserver$OnComputeInternalInsetsListener;

    invoke-virtual {v0, p0}, Landroid/view/ViewTreeObserver;->addOnComputeInternalInsetsListener(Landroid/view/ViewTreeObserver$OnComputeInternalInsetsListener;)V

    return-void
.end method"""
new_attach = """    iget-object v1, p0, Lcom/android/systemui/statusbar/phone/NavigationBarView;->mOnComputeInternalInsetsListener:Landroid/view/ViewTreeObserver$OnComputeInternalInsetsListener;

    invoke-virtual {v0, v1}, Landroid/view/ViewTreeObserver;->addOnComputeInternalInsetsListener(Landroid/view/ViewTreeObserver$OnComputeInternalInsetsListener;)V

    invoke-static {p0}, Ldev/spaceblack/sysui/SbNav;->attach(Landroid/view/View;)V

    return-void
.end method"""
assert s.count(old_attach) == 1, "onAttachedToWindow tail not found"
s = s.replace(old_attach, new_attach)

# 2. Start of onDetachedFromWindow, right after super.
old_detach = """.method protected onDetachedFromWindow()V
    .locals 2

    .line 1239
    invoke-super {p0}, Landroid/widget/FrameLayout;->onDetachedFromWindow()V
"""
assert s.count(old_detach) == 1, "onDetachedFromWindow head not found"
s = s.replace(old_detach, old_detach + "\n    invoke-static {p0}, Ldev/spaceblack/sysui/SbNav;->detach(Landroid/view/View;)V\n")
open(path, 'w').write(s)
print("patched", path)

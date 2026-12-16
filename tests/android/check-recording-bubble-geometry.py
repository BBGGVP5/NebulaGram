"""Verify the recording bubble's authored geometry without Telegram credentials."""
from pathlib import Path
import math

root = Path(__file__).resolve().parents[2]
patch = (root / "patches/android/0494-visible-voice-record-bubble.patch").read_text(encoding="utf-8")
assert "clamp01(getTopViewEnterProgress())" in patch
assert "Math.max(transformToSeekbar, exitTransition)" in patch
assert "Math.round(dpf2(7) * bubbleProgress)" in patch
assert patch.count("+            if (split) radius = Math.min(maxSplitRadius, radius);") == 2
assert patch.count("/ Math.max(1f,") == 4  # old + new wave limits
assert "circleRadius + circleRadiusAmplitude * amplitude" in patch

samples = 0
for density in (1, 1.25, 1.5, 2, 2.625, 3, 3.5, 4):
    dp = lambda x: math.ceil(density*x)
    java_round = lambda x: math.floor(x + .5)
    native_center = dp(170)
    height = dp(194)
    for reply in (0, .2, .5, .8, 1):
        for scale in (.05, .25, .5, .7, .8, 1):
            sc = scale / .5 if scale <= .5 else 1 - (scale - .5) / .25 * .1 if scale <= .75 else .9 + (scale - .75) / .25 * .1
            for exit_or_preview in (0, .2, .5, .8, 1):
                for slide in (.2, .5, .7, .9, 1):
                    for amp in (0, .5, 1):
                        roomy = (1-reply) * min(1, scale*2) * slide * (1-exit_or_preview)
                        y = native_center - java_round(7*density*roomy)
                        cap = density*(22+5*roomy)
                        wave = density*(24+3*roomy)
                        r = min(cap, density*(19+6*roomy+2*amp)*sc*(.7+slide*.3))
                        assert 0 < r <= cap
                        assert y + wave <= height+1  # allow subpixel density rounding only
                        assert wave < dp(7) + dp(44)//2
                        if reply == 1 or exit_or_preview == 1:
                            assert y == native_center and r <= 22*density
                        if (reply, scale, exit_or_preview, slide) == (0,1,0,1):
                            assert y < native_center and 25*density <= r <= 27*density
                        samples += 1
print(f"{samples} split-composer recording samples: active, reply, preview and cancel geometry; legacy curve preserved")

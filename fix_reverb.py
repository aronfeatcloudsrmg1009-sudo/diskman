import re

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

content = content.replace("android.media.audiofx.PresetReverb.PRESET_STONEROOM", "android.media.audiofx.PresetReverb.PRESET_LARGEROOM")

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
    f.write(content)


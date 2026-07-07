with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

import re
old_launchpad = """    fun playLaunchpadSound(index: Int) {
        // Ensure synth is playing if we want to hear output
        synthEngine.isPlaying = true
        synthEngine.isSynthSoundEnabled = true // ensure synth track isn't muted
        synthEngine.triggerPad(index)
    }"""

new_launchpad = """    fun playLaunchpadSound(index: Int) {
        DrumSynthesizer.playSample(index)
    }"""

if old_launchpad in content:
    content = content.replace(old_launchpad, new_launchpad)
else:
    print("Not found old launchpad")

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
    f.write(content)


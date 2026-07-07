with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

import re

if 'repository.checkAndPreseedDatabase()' in content:
    content = content.replace('repository.checkAndPreseedDatabase()', 'DrumSynthesizer.init(application)\n            repository.checkAndPreseedDatabase()')
    with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
        f.write(content)
        print("Patched.")

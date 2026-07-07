import re

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

new_method = """    fun silentScanDeviceAudio(context: Context) {
        viewModelScope.launch {
            val scannedSongs = scanDeviceAudioFiles(context)
            if (scannedSongs.isNotEmpty()) {
                repository.insertSongs(scannedSongs)
            }
        }
    }

    fun scanDeviceAudio"""

content = content.replace("    fun scanDeviceAudio", new_method)

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
    f.write(content)

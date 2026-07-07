import re

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    content = f.read()

old_block = """        Box(
            modifier = Modifier.weight(1f).padding(36.dp).aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            InteractiveVinylDisc(
                song = song,
                isPlaying = isPlaying,
                progress = progress,
                accentColor = accentColor,
                onSeek = onSeek
            )
            
            // Stylized Tonearm
            Tonearm(
                isPlaying = isPlaying, 
                progress = progress, 
                isLeft = isLeft,
                modifier = Modifier.fillMaxSize()
            )
            if (activeMenu != null) {
                DjMenuOverlay(
                    activeMenu = activeMenu,
                    isDeckA = isLeft,
                    viewModel = viewModel,
                    onClose = onCloseMenu
                )
            }
        }"""

new_block = """        Box(
            modifier = Modifier.weight(1f).aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(36.dp),
                contentAlignment = Alignment.Center
            ) {
                InteractiveVinylDisc(
                    song = song,
                    isPlaying = isPlaying,
                    progress = progress,
                    accentColor = accentColor,
                    onSeek = onSeek
                )
                
                // Stylized Tonearm
                Tonearm(
                    isPlaying = isPlaying, 
                    progress = progress, 
                    isLeft = isLeft,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (activeMenu != null) {
                DjMenuOverlay(
                    activeMenu = activeMenu,
                    isDeckA = isLeft,
                    viewModel = viewModel,
                    onClose = onCloseMenu
                )
            }
        }"""

content = content.replace(old_block, new_block)

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.write(content)


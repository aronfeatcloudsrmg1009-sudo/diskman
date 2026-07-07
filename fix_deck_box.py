import re

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    content = f.read()

old_box = """        Box(
            modifier = Modifier.weight(1f).aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(36.dp),
                contentAlignment = Alignment.Center
            ) {"""

new_box = """        Box(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.aspectRatio(1f).padding(36.dp),
                contentAlignment = Alignment.Center
            ) {"""

content = content.replace(old_box, new_box)

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.write(content)

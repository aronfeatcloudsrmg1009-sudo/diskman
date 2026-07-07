import re

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'r') as f:
    content = f.read()

# Remove the incorrectly placed imports
content = content.replace("import androidx.compose.foundation.gestures.detectTapGestures\nimport androidx.compose.ui.input.pointer.pointerInput\n\n@Composable\nfun DjMenuOverlay(", "@Composable\nfun DjMenuOverlay(")

# Add them to the top of the file
if "import androidx.compose.foundation.gestures.detectTapGestures" not in content[:1000]:
    content = content.replace("import androidx.compose.foundation.clickable", "import androidx.compose.foundation.clickable\nimport androidx.compose.foundation.gestures.detectTapGestures\nimport androidx.compose.ui.input.pointer.pointerInput")

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'w') as f:
    f.write(content)

import re

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    text = f.read()

# I need to match:
# modifier = Modifier.fillMaxSize()
# [optional ) \n]
#             if (activeMenu != null) {
#                 DjMenuOverlay(
#                     activeMenu = activeMenu,
#                     isDeckA = isLeft,
#                     viewModel = viewModel,
#                     onClose = onCloseMenu
#                 )
#             }

pattern = r"modifier\s*=\s*Modifier\.fillMaxSize\(\)(?:\s*\))?\s*if\s*\(activeMenu\s*!=\s*null\)\s*\{\s*DjMenuOverlay\(\s*activeMenu\s*=\s*activeMenu,\s*isDeckA\s*=\s*isLeft,\s*viewModel\s*=\s*viewModel,\s*onClose\s*=\s*onCloseMenu\s*\)\s*\}"

def repl(m):
    return "modifier = Modifier.fillMaxSize()"

cleaned = re.sub(pattern, repl, text)

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.write(cleaned)


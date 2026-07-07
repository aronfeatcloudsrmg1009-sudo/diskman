with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    lines = f.readlines()

new_lines = []
for i, line in enumerate(lines):
    new_lines.append(line)
    if i == 451 and "Modifier.fillMaxSize()" in line: # This is line 452 (0-indexed 451)
        new_lines.append("            )\n")
        new_lines.append("            if (activeMenu != null) {\n")
        new_lines.append("                DjMenuOverlay(\n")
        new_lines.append("                    activeMenu = activeMenu,\n")
        new_lines.append("                    isDeckA = isLeft,\n")
        new_lines.append("                    viewModel = viewModel,\n")
        new_lines.append("                    onClose = onCloseMenu\n")
        new_lines.append("                )\n")
        new_lines.append("            }\n")

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.writelines(new_lines)

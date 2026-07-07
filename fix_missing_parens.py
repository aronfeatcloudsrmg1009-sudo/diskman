with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    lines = f.readlines()

for i in range(len(lines)):
    if "modifier = Modifier.fillMaxSize()" in lines[i] and not lines[i].strip().endswith(")") and not lines[i].strip().endswith(" {"):
        # We need to see if it should have ) { or just )
        if lines[i].strip() == "Box(modifier = Modifier.fillMaxSize()":
            lines[i] = "    Box(modifier = Modifier.fillMaxSize()) {\n"
        elif lines[i].strip() == "Canvas(modifier = Modifier.fillMaxSize()":
            lines[i] = "                Canvas(modifier = Modifier.fillMaxSize()) {\n"
        elif lines[i].strip() == "Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()":
            lines[i] = "        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {\n"
        elif lines[i].strip() == "Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.15f), CircleShape)":
            lines[i] = "            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.15f), CircleShape))\n"
    if "Canvas(modifier = Modifier.fillMaxSize().rotate(plateRotation)) {" in lines[i]:
        # Wait, if this one is already correct, why did it fail?
        pass

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.writelines(lines)

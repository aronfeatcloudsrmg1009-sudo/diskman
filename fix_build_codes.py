with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

content = content.replace("Build.VERSION.CODES.TIRAMISU", "Build.VERSION_CODES.TIRAMISU")

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)

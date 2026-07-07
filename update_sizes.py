import re

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'r') as f:
    content = f.read()

# Make the overlay fill the whole width but wrap height, or just take more space
content = content.replace('.fillMaxSize(0.9f)', '.fillMaxWidth(0.95f).wrapContentHeight()')
content = content.replace('fontSize = 10.sp', 'fontSize = 14.sp')
content = content.replace('fontSize = 9.sp', 'fontSize = 14.sp')
content = content.replace('.height(40.dp)', '.height(56.dp)')
content = content.replace('fontSize = 12.sp', 'fontSize = 16.sp')

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'w') as f:
    f.write(content)


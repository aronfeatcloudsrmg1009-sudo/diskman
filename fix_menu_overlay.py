import re

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'r') as f:
    content = f.read()

# Make sure overlay takes full space inside the box!
old_overlay = """@Composable
fun DjMenuOverlay(
    activeMenu: String,
    isDeckA: Boolean,
    viewModel: DiskManViewModel,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } } // Intercept clicks
            .background(Color.Black.copy(alpha = 0.5f)), // Dim background
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight()
                .background(Color(0xFF111111), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                .padding(24.dp)
        ) {"""

new_overlay = """@Composable
fun DjMenuOverlay(
    activeMenu: String,
    isDeckA: Boolean,
    viewModel: DiskManViewModel,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } } // Intercept clicks
            .background(Color.Black.copy(alpha = 0.7f)), // Dim background
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .background(Color(0xFF111111), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {"""

content = content.replace(old_overlay, new_overlay)

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'w') as f:
    f.write(content)

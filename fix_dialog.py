import re

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'r') as f:
    content = f.read()

import_dialog = "import androidx.compose.ui.window.Dialog\n"
if "import androidx.compose.ui.window.Dialog" not in content:
    content = content.replace("import androidx.compose.ui.unit.sp", "import androidx.compose.ui.unit.sp\n" + import_dialog)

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
            .background(Color.Black.copy(alpha = 0.8f))
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f).wrapContentHeight()
                .background(Color(0xFF111111), RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFF333333), RoundedCornerShape(8.dp))
                .clickable(enabled = false) {}
                .padding(16.dp)
        ) {"""

new_overlay = """@Composable
fun DjMenuOverlay(
    activeMenu: String,
    isDeckA: Boolean,
    viewModel: DiskManViewModel,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .background(Color(0xFF111111), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                .padding(24.dp)
        ) {"""

content = content.replace(old_overlay, new_overlay)

# Close tag for Dialog
content = content.replace("""                }
            }
        }
    }
}

@Composable
fun FxMenu""", """                }
            }
        }
    }
}

@Composable
fun FxMenu""")

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'w') as f:
    f.write(content)


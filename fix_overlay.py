import re

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'r') as f:
    content = f.read()

old_overlay = """@Composable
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

new_overlay = """import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

@Composable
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

content = content.replace(old_overlay, new_overlay)

# Remove the closing bracket of Dialog
old_end = """                }
            }
        }
    }
}

@Composable
fun FxMenu("""

new_end = """                }
            }
        }
    }
}

@Composable
fun FxMenu("""

# Actually let's just do a string replacement of the exact end.
# In original it was:
#                 }
#             }
#         }
#     }
# }
# 
# @Composable

# Wait, the structure was:
#     Dialog {
#         Box {
#             Column {
#                 Row {}
#                 Spacer
#                 when {}
#             }
#         }
#     }
# }
# 
# We replaced Dialog { Box { with Box { Box { so the number of brackets is exactly the same!
# Let's double check if we need to remove Dialog import.
content = content.replace("import androidx.compose.ui.window.Dialog\n", "")

with open('app/src/main/java/com/example/ui/components/DjMenus.kt', 'w') as f:
    f.write(content)

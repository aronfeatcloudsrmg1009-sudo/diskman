import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

# Make sure we have ActivityResultContracts imported
import_result = "import androidx.activity.compose.rememberLauncherForActivityResult\nimport androidx.activity.result.contract.ActivityResultContracts\nimport android.os.Build\nimport androidx.core.content.ContextCompat\nimport android.content.pm.PackageManager"
if "import androidx.activity.result.contract.ActivityResultContracts" not in content:
    content = content.replace("import android.os.Bundle", import_result + "\nimport android.os.Bundle")

old_start = """    val context = LocalContext.current
    
    val contextForRotation = context"""

new_start = """    val context = LocalContext.current
    
    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION.CODES.TIRAMISU) {
        "android.permission.READ_MEDIA_AUDIO"
    } else {
        "android.permission.READ_EXTERNAL_STORAGE"
    }
    val hasPermission = ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.silentScanDeviceAudio(context)
        }
    }

    LaunchedEffect(Unit) {
        if (hasPermission) {
            viewModel.silentScanDeviceAudio(context)
        }
    }

    val contextForRotation = context"""

content = content.replace(old_start, new_start)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)

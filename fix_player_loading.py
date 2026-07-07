import re

with open('app/src/main/java/com/example/MainActivity.kt', 'r') as f:
    content = f.read()

old_loading = """        } else if (!isImmersiveMode) {
            // Buffer loading states
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White)
            }
        }"""

new_loading = """        } else if (!isImmersiveMode) {
            val context = LocalContext.current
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
                    viewModel.scanDeviceAudio(context)
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (!hasPermission) {
                    Button(
                        onClick = { permissionLauncher.launch(permissionToRequest) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("DAR ACCESO A ARCHIVOS", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }"""

content = content.replace(old_loading, new_loading)

with open('app/src/main/java/com/example/MainActivity.kt', 'w') as f:
    f.write(content)


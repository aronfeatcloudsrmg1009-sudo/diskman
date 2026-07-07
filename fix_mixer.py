import re

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    content = f.read()

old_mixer = """        Spacer(modifier = Modifier.height(12.dp))
        
        // Headphone Cues
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CueButton(color = accentA)
            CueButton(color = accentB)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // SYNC Button
        Button(
            onClick = onSync,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E1E)),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth().height(40.dp)
        ) {
            Text("SYNC", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }"""

new_mixer = """        Spacer(modifier = Modifier.height(12.dp))
        
        // SYNC Button
        Button(
            onClick = onSync,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E1E)),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth().height(24.dp),
            contentPadding = PaddingValues(0.dp)
        ) {
            Text("SYNC", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }"""

content = content.replace(old_mixer, new_mixer)

old_vol = """                    .rotate(270f) // visually upright
                    .width(140.dp), // controls the physical height when rotated"""
                    
new_vol = """                    .rotate(270f) // visually upright
                    .width(180.dp), // controls the physical height when rotated"""

content = content.replace(old_vol, new_vol)

old_pitch = """                        rotationZ = -90f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                    }.width(150.dp) // The width becomes height after rotation"""

new_pitch = """                        rotationZ = -90f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                    }.width(200.dp) // The width becomes height after rotation"""

content = content.replace(old_pitch, new_pitch)

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.write(content)


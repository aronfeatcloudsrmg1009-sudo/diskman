import re

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'r') as f:
    content = f.read()

# Fix VolFader
old_vol = """    Column(
        modifier = Modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .weight(1f)
                .background(Color(0xFF1A1A1A), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Track markings
            Column(modifier = Modifier.fillMaxHeight().padding(vertical = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                repeat(7) {
                    Box(modifier = Modifier.width(16.dp).height(2.dp).background(Color(0xFF333333)))
                }
            }
            // Vertical slider
            // Android compose basic slider is horizontal, we use it rotating 270 deg
            Slider(
                value = valA,
                onValueChange = onVolChange,
                modifier = Modifier
                    .fillMaxHeight()
                    .rotate(270f) // visually upright
                    .width(180.dp), // controls the physical height when rotated
                colors = SliderDefaults.colors("""

new_vol = """    Column(
        modifier = Modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .width(40.dp)
                .weight(1f)
                .background(Color(0xFF1A1A1A), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            val h = maxHeight
            // Track markings
            Column(modifier = Modifier.fillMaxHeight().padding(vertical = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                repeat(7) {
                    Box(modifier = Modifier.width(16.dp).height(2.dp).background(Color(0xFF333333)))
                }
            }
            // Vertical slider
            Slider(
                value = valA,
                onValueChange = onVolChange,
                modifier = Modifier
                    .requiredWidth(h)
                    .graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    },
                colors = SliderDefaults.colors("""

content = content.replace(old_vol, new_vol)

# Fix PitchFader
old_pitch = """        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            Text("TEMPO", color = Color.Gray, fontSize = 6.sp, fontWeight = FontWeight.Bold)
            Box(modifier = Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                // To do vertical slider, we use a normal slider rotated
                Slider(
                    value = value,
                    onValueChange = onValueChange,
                    valueRange = 0.5f..1.5f,
                    modifier = Modifier.graphicsLayer {
                        rotationZ = -90f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                    }.width(200.dp) // The width becomes height after rotation
                )
            }
            Text(String.format("%.1f%%", (value - 1f) * 100f), color = Color.Gray, fontSize = 6.sp, fontWeight = FontWeight.Bold)
        }"""

new_pitch = """        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            Text("TEMPO", color = Color.Gray, fontSize = 6.sp, fontWeight = FontWeight.Bold)
            BoxWithConstraints(modifier = Modifier.weight(1f).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                val h = maxHeight
                Slider(
                    value = value,
                    onValueChange = onValueChange,
                    valueRange = 0.5f..1.5f,
                    modifier = Modifier
                        .requiredWidth(h)
                        .graphicsLayer {
                            rotationZ = -90f
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                        }
                )
            }
            Text(String.format("%.1f%%", (value - 1f) * 100f), color = Color.Gray, fontSize = 6.sp, fontWeight = FontWeight.Bold)
        }"""

content = content.replace(old_pitch, new_pitch)

with open('app/src/main/java/com/example/ui/components/DjConsoleSection.kt', 'w') as f:
    f.write(content)

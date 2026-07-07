with open('app/src/main/java/com/example/data/database/DatabaseInitializer.kt', 'r') as f:
    content = f.read()

import re

# Remove braun_minimal entirely
content = content.replace('''        SongEntity(
            id = "braun_minimal",
            title = "Braun Minimal",
            artist = "Dieter Rams",
            album = "Less is More",
            durationSec = 192,
            bpm = 124,
            musicalKey = "A major",
            emotion = "Relajación",
            energyLevel = 0.60,
            waveColorHex = "#FFFFFF", // Pristine White
            lyrics = "Form follows function.\\nGood design is as little design as possible.\\nClean clicking relays... precise clockwork gears.\\nBraun microhouse loops ticking with absolute clarity.\\nOmit the unnecessary.\\nPure symmetry."
        )''', '')

with open('app/src/main/java/com/example/data/database/DatabaseInitializer.kt', 'w') as f:
    f.write(content)

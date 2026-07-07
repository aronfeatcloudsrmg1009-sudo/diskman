with open('app/src/main/java/com/example/data/database/DatabaseInitializer.kt', 'r') as f:
    content = f.read()

content = content.replace('val defaultSongs = listOf(', 'val defaultSongs = emptyList<SongEntity>()')
content = content.replace('val defaultSongs = listOf(\n    )', 'val defaultSongs = emptyList<SongEntity>()')

with open('app/src/main/java/com/example/data/database/DatabaseInitializer.kt', 'w') as f:
    f.write(content)

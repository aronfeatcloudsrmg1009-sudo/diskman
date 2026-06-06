package com.example.data.database

object DatabaseInitializer {
    val defaultSongs = listOf(
        SongEntity(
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
            lyrics = "Form follows function.\nGood design is as little design as possible.\nClean clicking relays... precise clockwork gears.\nBraun microhouse loops ticking with absolute clarity.\nOmit the unnecessary.\nPure symmetry."
        )
    )
}

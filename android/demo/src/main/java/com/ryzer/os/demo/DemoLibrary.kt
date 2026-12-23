package com.ryzer.os.demo

import com.ryzer.os.room.*

/** 60 games that don't exist, in the cases of every system Ryzer knows. */
object DemoLibrary {
    private val recent = listOf("ps2" to "Moon Harbour", "snes" to "Fox Lantern", "3ds" to "Paper Kingdoms", "gba" to "Tiny Voyage", "psp" to "Drum March",
        "psx" to "Night Courier", "genesis" to "Iron Alley", "n64" to "Bramble Bay", "nds" to "Clockwork Post", "gc" to "Deep Signal",
        "arcade" to "Comet Rally", "switch" to "Low Tide", "nes" to "Star Mason", "dreamcast" to "Neon Tram", "wii" to "Garden Games")
    private val home = listOf("nes" to "Cave Runner", "snes" to "Crystal Parade", "n64" to "Sky Orchard", "genesis" to "Turbo Heron", "mastersystem" to "Stone Falcon",
        "snes" to "Seven Bells", "atari2600" to "Orbit", "nes" to "Ghost Ferry", "pce" to "Copper Moon", "n64" to "Kart Island",
        "genesis" to "Desert Echo", "dos" to "Castle of Ink", "snes" to "Winter Road", "mastersystem" to "Coral Fort", "nes" to "Robo Baker")
    private val discs = listOf("psx" to "Last Lighthouse", "ps2" to "Red Canyon", "saturn" to "Silk Dragon", "gc" to "Marble Hill", "dreamcast" to "Wave Hopper",
        "wii" to "Picnic Party", "wiiu" to "Cloud Painter", "segacd" to "Static City", "ps2" to "Quiet Giant", "psx" to "Card Shark Tales",
        "gc" to "Beetle League", "saturn" to "Burning Gears", "ps2" to "Blue Hour", "dreamcast" to "Pixel Pier", "wiiu" to "Tower of Tea")
    private val pocket = listOf("gb" to "Acorn Quest", "gbc" to "Mint Island", "gba" to "Sun Temple", "gamegear" to "Hill Sprint", "ngpc" to "Pocket Duel",
        "nds" to "Letter Lab", "3ds" to "Forest Mail", "psp" to "Block Tide", "psvita" to "Glass Desert", "switch" to "Honey Trail",
        "gba" to "Metal Sparrow", "nds" to "Bakery Rush", "gb" to "Falling Shapes", "psp" to "Velvet Storm", "3ds" to "Harbour Lights")

    private fun shelf(name: String, games: List<Pair<String, String>>, faceOut: Boolean) = ShelfItems(name, games.map { (s, n) -> Item(Cases.of(s), n) }, faceOut)
    val shelves = listOf(shelf("Recently played", recent, true), shelf("Home consoles", home, false), shelf("Discs", discs, false), shelf("Handhelds", pocket, false))
    val systems = (recent + home + discs + pocket).map { it.first }
}

package com.example.conway

import com.example.audio.AudioSpectrumFrame
import kotlin.random.Random

enum class ConwayMode(val labelResName: String) {
    BEAT_PULSE("Pulso Rítmico"),
    SPECTRUM_FOUNTAIN("Espectro Celular"),
    HARMONIC_KALEIDOSCOPE("Órbita Armónica"),
    CLASSIC_SANDBOX("Vida Libre")
}

enum class ConwayPattern(val displayName: String) {
    GLIDER("Planeador"),
    PULSAR("Púlsar"),
    R_PENTOMINO("R-Pentominó"),
    GOSPER_GUN("Cañón de Planeadores"),
    RANDOM_SOUP("Sopa Primordial")
}

data class ConwayRenderState(
    val cols: Int = ConwayEngine.COLS,
    val rows: Int = ConwayEngine.ROWS,
    val ages: IntArray = IntArray(ConwayEngine.COLS * ConwayEngine.ROWS),
    val trails: FloatArray = FloatArray(ConwayEngine.COLS * ConwayEngine.ROWS),
    val zones: ByteArray = ByteArray(ConwayEngine.COLS * ConwayEngine.ROWS),
    val generation: Long = 0L,
    val liveCount: Int = 0,
    val frameTick: Long = 0L
)

/**
 * High-speed toroidal Conway's Game of Life cellular automaton engine with
 * frequency-zone coloring, phosphor decay trails, and real-time audio reactivity.
 */
class ConwayEngine {
    companion object {
        const val COLS = 44
        const val ROWS = 30
        const val SIZE = COLS * ROWS
    }

    private var ages = IntArray(SIZE)
    private var nextAges = IntArray(SIZE)
    private var trails = FloatArray(SIZE)
    private var zones = ByteArray(SIZE) // 0 = bass/magenta, 1 = mid/cyan, 2 = treble/mint
    private var nextZones = ByteArray(SIZE)

    private var generation: Long = 0L
    private var liveCount: Int = 0
    private var frameTick: Long = 0L
    private var rng = Random(4242)
    private var lastBeatCooldown = 0

    init {
        seedPattern(ConwayPattern.PULSAR)
    }

    @Synchronized
    fun clear() {
        ages.fill(0)
        trails.fill(0f)
        zones.fill(1)
        generation = 0L
        liveCount = 0
        frameTick++
    }

    @Synchronized
    fun seedPattern(pattern: ConwayPattern) {
        when (pattern) {
            ConwayPattern.RANDOM_SOUP -> {
                for (i in 0 until SIZE) {
                    if (rng.nextFloat() < 0.28f) {
                        ages[i] = 1
                        trails[i] = 1f
                        zones[i] = rng.nextInt(3).toByte()
                    } else {
                        ages[i] = 0
                    }
                }
            }
            ConwayPattern.GLIDER -> {
                val cx = rng.nextInt(4, COLS - 6)
                val cy = rng.nextInt(4, ROWS - 6)
                placeCells(
                    cx, cy,
                    listOf(1 to 0, 2 to 1, 0 to 2, 1 to 2, 2 to 2),
                    zone = 1
                )
            }
            ConwayPattern.R_PENTOMINO -> {
                placeCells(
                    COLS / 2 - 1, ROWS / 2 - 1,
                    listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1, 1 to 2),
                    zone = 0
                )
            }
            ConwayPattern.PULSAR -> {
                val cx = COLS / 2 - 6
                val cy = ROWS / 2 - 6
                val offsets = listOf(
                    2 to 0, 3 to 0, 4 to 0, 8 to 0, 9 to 0, 10 to 0,
                    0 to 2, 5 to 2, 7 to 2, 12 to 2,
                    0 to 3, 5 to 3, 7 to 3, 12 to 3,
                    0 to 4, 5 to 4, 7 to 4, 12 to 4,
                    2 to 5, 3 to 5, 4 to 5, 8 to 5, 9 to 5, 10 to 5,
                    2 to 7, 3 to 7, 4 to 7, 8 to 7, 9 to 7, 10 to 7,
                    0 to 8, 5 to 8, 7 to 8, 12 to 8,
                    0 to 9, 5 to 9, 7 to 9, 12 to 9,
                    0 to 10, 5 to 10, 7 to 10, 12 to 10,
                    2 to 12, 3 to 12, 4 to 12, 8 to 12, 9 to 12, 10 to 12
                )
                placeCells(cx, cy, offsets, zone = 1)
            }
            ConwayPattern.GOSPER_GUN -> {
                ages.fill(0)
                val gun = listOf(
                    24 to 0,
                    22 to 1, 24 to 1,
                    12 to 2, 13 to 2, 20 to 2, 21 to 2, 34 to 2, 35 to 2,
                    11 to 3, 15 to 3, 20 to 3, 21 to 3, 34 to 3, 35 to 3,
                    0 to 4, 1 to 4, 10 to 4, 16 to 4, 20 to 4, 21 to 4,
                    0 to 5, 1 to 5, 10 to 5, 14 to 5, 16 to 5, 17 to 5, 22 to 5, 24 to 5,
                    10 to 6, 16 to 6, 24 to 6,
                    11 to 7, 15 to 7,
                    12 to 8, 13 to 8
                )
                placeCells(3, 5, gun, zone = 2)
            }
        }
        recountLive()
        frameTick++
    }

    @Synchronized
    fun paintCell(col: Int, row: Int, brushRadius: Int = 1, zone: Byte = 2) {
        for (dy in -brushRadius..brushRadius) {
            for (dx in -brushRadius..brushRadius) {
                if (dx * dx + dy * dy <= brushRadius * brushRadius + 1) {
                    val x = ((col + dx) % COLS + COLS) % COLS
                    val y = ((row + dy) % ROWS + ROWS) % ROWS
                    val idx = y * COLS + x
                    ages[idx] = 1
                    trails[idx] = 1f
                    zones[idx] = zone
                }
            }
        }
        recountLive()
        frameTick++
    }

    @Synchronized
    fun reactToAudio(
        mode: ConwayMode,
        spectrum: AudioSpectrumFrame,
        isPlaying: Boolean
    ) {
        if (!isPlaying || mode == ConwayMode.CLASSIC_SANDBOX) return

        if (lastBeatCooldown > 0) lastBeatCooldown--

        when (mode) {
            ConwayMode.BEAT_PULSE -> {
                if ((spectrum.isBeat || spectrum.beatIntensity > 0.85f) && lastBeatCooldown == 0) {
                    lastBeatCooldown = 2
                    val rx = rng.nextInt(4, COLS - 6)
                    val ry = rng.nextInt(4, ROWS - 6)
                    when (rng.nextInt(4)) {
                        0 -> placeCells(rx, ry, listOf(1 to 0, 2 to 1, 0 to 2, 1 to 2, 2 to 2), zone = 0)
                        1 -> placeCells(rx, ry, listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1, 1 to 2), zone = 0)
                        2 -> placeCells(rx, ry, listOf(0 to 0, 1 to 0, 0 to 1, 3 to 2, 2 to 3, 3 to 3), zone = 1)
                        else -> placeCells(rx, ry, listOf(1 to 0, 2 to 0, 3 to 0, 0 to 1, 1 to 1, 2 to 1), zone = 0)
                    }
                }
                if (spectrum.treble > 0.36f) {
                    val count = (spectrum.treble * 5).toInt().coerceIn(1, 5)
                    repeat(count) {
                        val x = rng.nextInt(COLS)
                        val y = rng.nextInt(ROWS)
                        val idx = y * COLS + x
                        ages[idx] = 1
                        trails[idx] = 1f
                        zones[idx] = 2
                    }
                }
                if (liveCount < 10 && spectrum.rms > 0.08f) {
                    seedPattern(ConwayPattern.R_PENTOMINO)
                }
            }

            ConwayMode.SPECTRUM_FOUNTAIN -> {
                val bands = spectrum.bands
                if (bands.isNotEmpty()) {
                    val baseRow = ROWS - 3
                    for (x in 2 until COLS - 2) {
                        val bandIdx = ((x - 2).toFloat() / (COLS - 4) * bands.size)
                            .toInt()
                            .coerceIn(0, bands.lastIndex)
                        val amp = bands[bandIdx]
                        if (amp > 0.24f) {
                            val height = (amp * 6f).toInt().coerceIn(1, 6)
                            val zone: Byte = when {
                                bandIdx < 6 -> 0
                                bandIdx < 15 -> 1
                                else -> 2
                            }
                            for (h in 0 until height) {
                                if (rng.nextFloat() < amp * 0.85f) {
                                    val y = (baseRow - h).coerceIn(0, ROWS - 1)
                                    val idx = y * COLS + x
                                    ages[idx] = 1
                                    trails[idx] = 1f
                                    zones[idx] = zone
                                }
                            }
                        }
                    }
                }
            }

            ConwayMode.HARMONIC_KALEIDOSCOPE -> {
                if (spectrum.isBeat || spectrum.rms > 0.28f) {
                    val halfX = COLS / 2
                    val halfY = ROWS / 2
                    val burst = if (spectrum.isBeat) 4 else 2
                    repeat(burst) {
                        val dx = rng.nextInt(1, halfX - 2)
                        val dy = rng.nextInt(1, halfY - 2)
                        val zone: Byte = when {
                            spectrum.bass > spectrum.treble -> 0
                            spectrum.treble > 0.35f -> 2
                            else -> 1
                        }
                        val pts = listOf(
                            (halfX + dx) to (halfY + dy),
                            (halfX - 1 - dx) to (halfY + dy),
                            (halfX + dx) to (halfY - 1 - dy),
                            (halfX - 1 - dx) to (halfY - 1 - dy)
                        )
                        for ((px, py) in pts) {
                            val idx = py * COLS + px
                            ages[idx] = 1
                            trails[idx] = 1f
                            zones[idx] = zone
                        }
                    }
                }
            }

            ConwayMode.CLASSIC_SANDBOX -> Unit
        }
        recountLive()
    }

    @Synchronized
    fun stepGeneration() {
        var newLive = 0
        for (y in 0 until ROWS) {
            val yUp = if (y == 0) ROWS - 1 else y - 1
            val yDn = if (y == ROWS - 1) 0 else y + 1
            val rowOffset = y * COLS
            val rowUp = yUp * COLS
            val rowDn = yDn * COLS

            for (x in 0 until COLS) {
                val xL = if (x == 0) COLS - 1 else x - 1
                val xR = if (x == COLS - 1) 0 else x + 1

                var neighbors = 0
                var z0 = 0
                var z1 = 0
                var z2 = 0

                fun check(idx: Int) {
                    if (ages[idx] > 0) {
                        neighbors++
                        when (zones[idx].toInt()) {
                            0 -> z0++
                            2 -> z2++
                            else -> z1++
                        }
                    }
                }

                check(rowUp + xL); check(rowUp + x); check(rowUp + xR)
                check(rowOffset + xL); check(rowOffset + xR)
                check(rowDn + xL); check(rowDn + x); check(rowDn + xR)

                val idx = rowOffset + x
                val currentAge = ages[idx]
                val aliveNext = if (currentAge > 0) {
                    neighbors == 2 || neighbors == 3
                } else {
                    neighbors == 3
                }

                if (aliveNext) {
                    nextAges[idx] = (currentAge + 1).coerceAtMost(50)
                    trails[idx] = 1f
                    nextZones[idx] = if (currentAge > 0) {
                        zones[idx]
                    } else {
                        when {
                            z0 >= z1 && z0 >= z2 -> 0
                            z2 >= z1 && z2 >= z0 -> 2
                            else -> 1
                        }
                    }
                    newLive++
                } else {
                    nextAges[idx] = 0
                    nextZones[idx] = zones[idx]
                    trails[idx] = (trails[idx] * 0.78f).let { if (it < 0.03f) 0f else it }
                }
            }
        }

        val tmpAges = ages
        ages = nextAges
        nextAges = tmpAges

        val tmpZones = zones
        zones = nextZones
        nextZones = tmpZones

        generation++
        liveCount = newLive
        frameTick++
    }

    @Synchronized
    fun decayTrailsOnly() {
        var changed = false
        for (i in 0 until SIZE) {
            if (ages[i] == 0 && trails[i] > 0f) {
                trails[i] = (trails[i] * 0.85f).let { if (it < 0.03f) 0f else it }
                changed = true
            }
        }
        if (changed) frameTick++
    }

    @Synchronized
    fun snapshot(): ConwayRenderState {
        return ConwayRenderState(
            cols = COLS,
            rows = ROWS,
            ages = ages.copyOf(),
            trails = trails.copyOf(),
            zones = zones.copyOf(),
            generation = generation,
            liveCount = liveCount,
            frameTick = frameTick
        )
    }

    private fun placeCells(originX: Int, originY: Int, offsets: List<Pair<Int, Int>>, zone: Byte) {
        for ((dx, dy) in offsets) {
            val x = ((originX + dx) % COLS + COLS) % COLS
            val y = ((originY + dy) % ROWS + ROWS) % ROWS
            val idx = y * COLS + x
            ages[idx] = 1
            trails[idx] = 1f
            zones[idx] = zone
        }
    }

    private fun recountLive() {
        var c = 0
        for (i in 0 until SIZE) {
            if (ages[i] > 0) c++
        }
        liveCount = c
    }
}

package com.regain.clone.ui.screens.onboarding

import com.regain.clone.util.TimeFormatters
import kotlin.math.roundToInt

/** Daily phone use choices, each with the middle of its range used for the sums. */
internal val usageChoices = listOf(
    "Under 3 hours" to 2f,
    "3–6 hours" to 4.5f,
    "6–9 hours" to 7.5f,
    "9–12 hours" to 10.5f,
    "12+ hours" to 12f,
)

/** A word on the picture: appears at [appearMs] and, if [turnsGreenMs] is set, changes colour then. */
internal data class Label(
    val text: String,
    val x: Float,
    val y: Float,
    val tone: Tone = Tone.INK,
    val appearMs: Long = 900L,
    val turnsGreenMs: Long? = null,
    val pill: Boolean = false,
    val struck: Boolean = false,
)

internal class Scene(
    /** Accented words are wrapped in asterisks. */
    val headline: String,
    val hopeful: Boolean,
    /** What the dots show, for screen readers. */
    val picture: String,
    val beats: List<Beat>,
    /** Dots with an order up to this value change one after another over [revealMs]. */
    val reveal: Int = 0,
    val revealAtMs: Long = 1300L,
    val revealMs: Int = 2000,
) {
    /** When Continue appears. Long sequences do not hold it back past three seconds. */
    val settledMs: Long get() = (beats.last().atMs + 1300L + if (reveal > 0) 900L else 0L).coerceAtMost(3000L)
}

private fun daysPerYear(hoursPerDay: Float) = (hoursPerDay * 365f / 24f).roundToInt()

/** Where the pills sit, and the point of the brain each one is tied to. */
private class Feeling(val word: String, val x: Float, val y: Float, val brainX: Float, val brainY: Float)

private val feelings = listOf(
    Feeling("Marks", 0.10f, 0.085f, 0.28f, 0.22f),
    Feeling("Focus", 0.50f, -0.015f, 0.50f, 0.14f),
    Feeling("Study time", 0.88f, 0.085f, 0.68f, 0.22f),
    Feeling("Sleep", 0.08f, 0.88f, 0.33f, 0.47f),
    Feeling("Energy", 0.84f, 0.93f, 0.52f, 0.45f),
)

private fun feelingLabels(green: Boolean) = feelings.mapIndexed { i, f ->
    Label(
        f.word, f.x, f.y, Tone.RED,
        appearMs = if (green) 300L else 900L + i * 260L,
        turnsGreenMs = if (green) 1500L + i * 260L else null,
        pill = true,
    )
}

/** Light leaking out of the brain past each pill, or being drawn back in. */
private fun feelingStreams(back: Boolean) = feelings.mapIndexed { i, f ->
    if (back) {
        Stream(f.x, f.y, f.brainX, f.brainY, Tone.GREEN, 1500L + i * 260L)
    } else {
        Stream(f.brainX, f.brainY, f.x, f.y, Tone.RED, 1000L + i * 260L)
    }
}

/** The whole story for someone on their phone [hours] a day. Slow enough to build off the main thread. */
internal fun scenesFor(hours: Float, capHours: Float): List<Scene> {
    val usual = TimeFormatters.formatDurationShort((hours * 60).roundToInt())
    val cap = TimeFormatters.formatDurationShort((capHours * 60).roundToInt())
    val lost = daysPerYear(hours)
    val regained = daysPerYear((hours - capHours).coerceAtLeast(0f))
    return buildList {
        add(
            Scene(
                "While you scroll,\nothers *move ahead*", false,
                "Four students. The others study and their grades rise to A, while yours slips from B to C.",
                listOf(
                    Beat(0, classmatesShape(later = false), listOf(Label("You", 0.62f, 0.765f, Tone.RED, 900L)), sweep = Sweep.RIGHT),
                    Beat(
                        1900, classmatesShape(later = true), listOf(Label("You", 0.62f, 0.765f, Tone.RED, 0L)),
                        flight = Flight.SPRING, sweep = Sweep.RIGHT, flightMs = 1300,
                        ripples = listOf(
                            Ripple(350, 0.14f, 0.26f, 0f, 9, Tone.GREEN),
                            Ripple(520, 0.38f, 0.26f, 0f, 9, Tone.GREEN),
                            Ripple(700, 0.62f, 0.34f, 0.35f, 6, Tone.RED),
                            Ripple(880, 0.86f, 0.26f, 0f, 9, Tone.GREEN),
                        ),
                    ),
                ),
            ),
        )
        add(
            Scene(
                "And what do you get\n*in return*?", false,
                "A box opens. It is empty, and a question mark floats out.",
                listOf(
                    Beat(0, boxShape(0f), sweep = Sweep.UP),
                    Beat(
                        1550, boxShape(1f), flight = Flight.SETTLE, sweep = Sweep.TOGETHER, flightMs = 1000,
                        ripples = listOf(Ripple(120, 0.52f, 0.54f, 0.5f, 14, Tone.ACCENT)),
                    ),
                ),
            ),
        )
        add(
            Scene(
                "About *$usual* a day becomes\n*$lost days* a year", false,
                "A year calendar with $lost of its days crossed out in red.",
                listOf(Beat(0, calendarShape(lost, Tone.RED))),
                reveal = lost, revealMs = 2200,
            ),
        )
        add(
            Scene(
                "You *fall behind*", false,
                "The shelf breaks under you. You drop to the floor while the others close the gap above.",
                listOf(
                    Beat(0, fallingShape(0), listOf(Label("You", 0.62f, 0.435f, Tone.RED, 700L)), flightMs = 1350),
                    Beat(
                        1650, fallingShape(1), flight = Flight.DROP, sweep = Sweep.TOGETHER, flightMs = 420,
                        ripples = listOf(Ripple(0, 0.62f, 0.36f, 0.4f, 8, Tone.EMBER, shake = 0.004f)),
                    ),
                    Beat(
                        2070, fallingShape(2), listOf(Label("You", FALL_X, 0.785f, Tone.RED, 500L)),
                        flight = Flight.BOUNCE, sweep = Sweep.TOGETHER, flightMs = 850,
                        ripples = listOf(Ripple(380, FALL_X, 0.94f, 1f, 22, Tone.EMBER, shake = 0.013f)),
                    ),
                    Beat(
                        3150, fallingShape(3), listOf(Label("You", FALL_X, 0.785f, Tone.RED, 0L)),
                        flight = Flight.SETTLE, sweep = Sweep.TOGETHER, flightMs = 1300,
                    ),
                ),
            ),
        )
        val cracksAt = 1700L + 3000L * HEAD_CRACKS / HEAD_REVEAL
        val close = 1.26f
        add(
            Scene(
                "Your *focus and energy*\ntake the hit", false,
                "A head in profile with a glowing brain. Red damage spreads through it, then it cracks.",
                listOf(
                    Beat(0, headShape(HeadState.HEALTHY), sparks = listOf(Sparks(16, Tone.GREEN)), flightMs = 1450),
                    Beat(
                        1450, headShape(HeadState.DAMAGING), zoom = close, lookX = BRAIN_X + 0.03f, lookY = BRAIN_Y + 0.045f,
                        sparks = listOf(Sparks(16, Tone.GREEN, SparkZone.UNREACHED, 1.3f), Sparks(10, Tone.EMBER, SparkZone.HARMED, 0.8f)),
                        ripples = listOf(
                            Ripple(cracksAt - 1450, 0.35f, 0.12f, 0.9f, 14, Tone.EMBER, shake = 0.008f),
                            Ripple(cracksAt - 1450 + 260, 0.63f, 0.14f, 0.7f, 14, Tone.EMBER, shake = 0.006f),
                        ),
                    ),
                    Beat(
                        5400, headShape(HeadState.DAMAGING), lookY = 0.5f,
                        sparks = listOf(Sparks(8, Tone.GREEN, SparkZone.UNREACHED, 0.8f), Sparks(10, Tone.EMBER, SparkZone.HARMED, 0.8f)),
                    ),
                ),
                reveal = HEAD_REVEAL, revealAtMs = 1700L, revealMs = 3000,
            ),
        )
        add(
            Scene(
                "Every scroll *blurs your focus*\nand *drains your energy*", false,
                "Light drains out of the cracked brain towards the words around it.",
                listOf(
                    Beat(
                        0, headShape(HeadState.DAMAGED), feelingLabels(green = false),
                        sparks = listOf(Sparks(7, Tone.GREEN, SparkZone.UNHARMED, 0.7f), Sparks(12, Tone.EMBER, SparkZone.HARMED, 0.8f)),
                        streams = feelingStreams(back = false),
                    ),
                ),
            ),
        )
        add(
            Scene(
                "Let's *protect*\n*your focus*", true,
                "A shield closes around a healthy head, and red sparks bounce off it.",
                listOf(
                    Beat(
                        0, shieldedHeadShape(), sweep = Sweep.INWARD, flightMs = 1600,
                        ripples = listOf(Ripple(1500, 0.5f, 0.45f, 0.8f, 0, Tone.GREEN)),
                        sparks = listOf(Sparks(12, Tone.GREEN)),
                        underSiege = true,
                    ),
                ),
            ),
        )
        val within = regained <= 0
        val before = Label(usual, 0.5f, capLine(maxOf(hours, if (within) capHours else hours)) - 0.055f, Tone.INK, 900L)
        add(
            Scene(
                if (within) "You're already\n*within your cap*" else "Let's bring your screen time\ndown to *$cap*", true,
                if (within) "Seven days of phone time, all under your cap." else "Seven tall bars of phone time shrink from $usual to $cap.",
                listOf(
                    Beat(0, barsShape(hours, null), listOf(before), sweep = Sweep.RIGHT),
                    Beat(
                        1750, barsShape(hours, capHours),
                        if (within) {
                            listOf(before.copy(appearMs = 0L))
                        } else {
                            listOf(before.copy(struck = true, appearMs = 0L), Label(cap, 0.5f, capLine(capHours) - 0.045f, Tone.GREEN, 700L))
                        },
                        flight = Flight.SETTLE, sweep = Sweep.RIGHT, flightMs = 1500,
                        ripples = listOf(Ripple(1050, 0.5f, 0.9f, 0.5f, 12, Tone.SHINE)),
                    ),
                ),
            ),
        )
        if (!within) {
            add(
                Scene(
                    "That's about\n*$regained days* back a year", true,
                    "A year calendar with $regained of its days lit up.",
                    listOf(
                        Beat(
                            0, calendarShape(regained, Tone.GREEN), sweep = Sweep.UP,
                            ripples = listOf(Ripple(3300, 0.5f, 0.5f, 0.7f, 0, Tone.GREEN)),
                        ),
                    ),
                    reveal = regained, revealMs = 1900,
                ),
            )
        }
        add(
            Scene(
                "Time to *rebuild your marks*\n*and study time*", true,
                "The brain heals from the stem upwards until it glows again, and a graduation cap lands on the head.",
                listOf(
                    Beat(
                        0, headShape(HeadState.HEALING), feelingLabels(green = true),
                        sparks = listOf(Sparks(18, Tone.SHINE, SparkZone.REACHED, 1.2f)),
                        streams = feelingStreams(back = true),
                        ripples = listOf(Ripple(1500, 0.43f, 0.50f, 0.9f, 0, Tone.GREEN)),
                    ),
                    Beat(
                        3500, headShape(HeadState.HEALTHY, cap = true), feelingLabels(green = true), zoom = 0.90f, lookY = 0.43f,
                        flight = Flight.BOUNCE, sweep = Sweep.TOGETHER, flightMs = 1000,
                        sparks = listOf(Sparks(20, Tone.GREEN)),
                        streams = feelingStreams(back = true).map { Stream(it.fromX, it.fromY, it.toX, it.toY, it.tone) },
                        ripples = listOf(Ripple(450, 0.45f, 0.05f, 0.9f, 24, Tone.SHINE)),
                    ),
                ),
                reveal = HEALING_STEPS, revealAtMs = 1500L, revealMs = 1700,
            ),
        )
        add(
            Scene(
                "Next, *lock the apps*\nthat pull you in", true,
                "Apps circle a padlock. It snaps shut, then splits so that every app has its own lock.",
                listOf(
                    Beat(0, lockShape(0), sweep = Sweep.INWARD),
                    Beat(
                        1650, lockShape(1), flight = Flight.SPRING, sweep = Sweep.TOGETHER, flightMs = 600,
                        ripples = listOf(Ripple(150, 0.5f, 0.45f, 1f, 16, Tone.SHINE, shake = 0.007f)),
                    ),
                    Beat(
                        2700, lockShape(2), sweep = Sweep.TOGETHER, flightMs = 1100,
                        ripples = listOf(Ripple(950, 0.5f, 0.5f, 0.6f, 0, Tone.GREEN)),
                    ),
                ),
            ),
        )
    }
}

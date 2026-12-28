package com.regain.clone

import com.regain.clone.ui.screens.onboarding.DotStage
import com.regain.clone.ui.screens.onboarding.MAX_DOTS
import com.regain.clone.ui.screens.onboarding.scenesFor
import com.regain.clone.ui.screens.onboarding.usageChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DotStoryTest {
    private val stories = usageChoices.flatMap { (_, hours) -> listOf(0.5f, 2.5f, 8f).map { cap -> scenesFor(hours, cap) } }

    @Test
    fun `pictures of one family list the same number of dots`() {
        stories.flatten().forEach { scene ->
            scene.beats.zipWithNext { a, b ->
                assertEquals(scene.headline, a.picture.family, b.picture.family)
                assertEquals(scene.headline, a.picture.size, b.picture.size)
            }
            scene.beats.forEach { assertTrue(scene.headline, it.picture.size < MAX_DOTS) }
        }
    }

    @Test
    fun `continue is never held back for more than three seconds`() {
        stories.flatten().forEach { scene ->
            assertTrue(scene.settledMs <= 3000L)
            val stage = DotStage()
            stage.play(scene)
            stage.advance(1L)
            stage.advance(3_010_000_000L)
            assertTrue(scene.headline, stage.settled)
        }
    }

    @Test
    fun `every frame of a hurried run through the story stays on the stage`() {
        val stage = DotStage()
        var now = 1L
        stories[7].forEach { scene ->
            stage.play(scene)
            repeat(50) {
                stage.advance(now)
                stage.compose(1000f, light = false)
                now += 33_000_000L
                assertTrue(stage.dots.count in 0..MAX_DOTS)
                for (i in 0 until stage.dots.count * 8) assertTrue(stage.dots.xy[i] in -4000f..5000f)
            }
        }
    }
}

package com.example

import com.example.engine.YtDlpProgressTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpProgressTrackerTest {

    @Test
    fun `negative progress lines never reset percentage to zero`() {
        val tracker = YtDlpProgressTracker(isAudioOnly = false)

        assertNull(tracker.onUpdate(-1f, "[youtube] Extracting URL"))
        assertNull(tracker.onUpdate(-1f, "[info] Downloading 1 format(s): 248+251"))

        val p1 = tracker.onUpdate(20f, "[download]  20.0% of   27.42MiB at    1.50MiB/s ETA 00:14")
        assertNotNullAndGreaterThan(p1, 1)

        // Subsequent non-percentage line passes -1f -> must NOT reset to 0%
        assertNull(tracker.onUpdate(-1f, "[download] Fragment 3 of 10"))
        assertEquals(p1!!, tracker.highestReportedPct)
    }

    @Test
    fun `subtitles hitting 100 percent never jump main progress to 100 or reset back to 0`() {
        val tracker = YtDlpProgressTracker(isAudioOnly = false)
        val observed = mutableListOf<Int>()

        fun feed(raw: Float, line: String) {
            tracker.onUpdate(raw, line)?.let { observed += it }
        }

        // Subtitle file downloads 0 -> 100%
        feed(-1f, "[download] Destination: /staging/job_3/video.en.srt")
        feed(0f, "[download]   0.0% of    4.51KiB at  100.00KiB/s ETA 00:00")
        feed(100f, "[download] 100.0% of    4.51KiB at    1.20MiB/s ETA 00:00")
        assertTrue("Auxiliary subtitle should not advance progress: $observed", observed.isEmpty())

        // Video stream starts at 0% -> 100%
        feed(-1f, "[download] Destination: /staging/job_3/video.f248.webm")
        feed(0f, "[download]   0.0% of   25.00MiB at    1.00MiB/s ETA 00:25")
        feed(50f, "[download]  50.0% of   25.00MiB at    2.00MiB/s ETA 00:06")
        feed(100f, "[download] 100.0% of   25.00MiB at    2.50MiB/s ETA 00:00")

        // Audio stream starts at 0% -> 100%
        feed(-1f, "[download] Destination: /staging/job_3/video.f251.webm")
        feed(0f, "[download]   0.0% of    3.50MiB at  500.00KiB/s ETA 00:07")
        feed(50f, "[download]  50.0% of    3.50MiB at    1.20MiB/s ETA 00:01")
        feed(100f, "[download] 100.0% of    3.50MiB at    1.50MiB/s ETA 00:00")

        // Merge & embed subtitles
        feed(-1f, "[Merger] Merging formats into \"/staging/job_3/video.webm\"")
        feed(-1f, "[EmbedSubtitle] Embedding subtitles in \"/staging/job_3/video.webm\"")

        assertTrue("Expected multiple progress points, got $observed", observed.size >= 4)
        for (i in 1 until observed.size) {
            assertTrue(
                "Progress must be strictly monotonic: ${observed[i - 1]} -> ${observed[i]}",
                observed[i] > observed[i - 1]
            )
        }
        assertTrue("Progress during download must stay below 100 until export completes", observed.last() in 95..98)
    }

    @Test
    fun `playlist items report smooth monotonic overall progress`() {
        val tracker = YtDlpProgressTracker(isAudioOnly = true)
        val observed = mutableListOf<Int>()

        fun feed(raw: Float, line: String) {
            tracker.onUpdate(raw, line)?.let { observed += it }
        }

        feed(-1f, "[download] Downloading item 1 of 2")
        feed(-1f, "[download] Destination: /staging/track1.m4a")
        feed(50f, "[download]  50.0% of 5.00MiB")
        feed(100f, "[download] 100.0% of 5.00MiB")

        feed(-1f, "[download] Downloading item 2 of 2")
        feed(-1f, "[download] Destination: /staging/track2.m4a")
        feed(0f, "[download]   0.0% of 5.00MiB")
        feed(50f, "[download]  50.0% of 5.00MiB")
        feed(100f, "[download] 100.0% of 5.00MiB")

        assertTrue(observed.size >= 3)
        for (i in 1 until observed.size) {
            assertTrue(observed[i] > observed[i - 1])
        }
        assertTrue(observed.first() in 20..35)
        assertTrue(observed.last() >= 95)
    }

    private fun assertNotNullAndGreaterThan(value: Int?, threshold: Int) {
        assertTrue("Expected non-null progress > $threshold, got $value", value != null && value > threshold)
    }
}

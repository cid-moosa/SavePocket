package com.example

import com.example.data.FfmpegAudioCodec
import com.example.data.FfmpegContainer
import com.example.data.FfmpegMode
import com.example.data.FfmpegOptions
import com.example.data.FfmpegQualityCrf
import com.example.data.FfmpegVideoCodec
import com.example.data.MediaCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegOptionsTest {

    @Test
    fun `valid codecs reject incompatible container combinations`() {
        assertEquals(
            listOf(FfmpegAudioCodec.MP3),
            FfmpegOptions.validAudioCodecsFor(FfmpegContainer.MP3, FfmpegMode.TRANSCODE)
        )
        assertTrue(FfmpegOptions.validVideoCodecsFor(FfmpegContainer.MP3, FfmpegMode.TRANSCODE).isEmpty())

        assertEquals(
            listOf(FfmpegAudioCodec.AAC),
            FfmpegOptions.validAudioCodecsFor(FfmpegContainer.M4A, FfmpegMode.TRANSCODE)
        )

        val webmVideo = FfmpegOptions.validVideoCodecsFor(FfmpegContainer.WEBM, FfmpegMode.TRANSCODE)
        assertFalse(FfmpegVideoCodec.H264 in webmVideo)
        assertFalse(FfmpegVideoCodec.H265 in webmVideo)
        assertFalse(FfmpegVideoCodec.COPY in webmVideo)
        assertEquals(listOf(FfmpegVideoCodec.VP9, FfmpegVideoCodec.AV1), webmVideo)

        val webmAudio = FfmpegOptions.validAudioCodecsFor(FfmpegContainer.WEBM, FfmpegMode.TRANSCODE)
        assertEquals(listOf(FfmpegAudioCodec.OPUS), webmAudio)

        for (videoContainer in listOf(FfmpegContainer.MP4, FfmpegContainer.MOV, FfmpegContainer.MKV, FfmpegContainer.WEBM)) {
            assertFalse(
                "COPY must not be valid in TRANSCODE for $videoContainer",
                FfmpegVideoCodec.COPY in FfmpegOptions.validVideoCodecsFor(videoContainer, FfmpegMode.TRANSCODE)
            )
            assertFalse(
                "Audio COPY must not be valid in TRANSCODE for $videoContainer",
                FfmpegAudioCodec.COPY in FfmpegOptions.validAudioCodecsFor(videoContainer, FfmpegMode.TRANSCODE)
            )
        }
    }

    @Test
    fun `coerceForContainer fixes invalid codec and mode combinations`() {
        val flacInMp3 = FfmpegOptions(
            mode = FfmpegMode.REMUX,
            outputContainer = FfmpegContainer.MP3,
            audioCodec = FfmpegAudioCodec.FLAC,
            fastStartMp4 = true
        ).coerceForContainer(FfmpegContainer.MP3)
        assertEquals(FfmpegMode.TRANSCODE, flacInMp3.mode)
        assertEquals(FfmpegAudioCodec.MP3, flacInMp3.audioCodec)
        assertFalse(flacInMp3.fastStartMp4)

        val h264InWebm = FfmpegOptions(
            mode = FfmpegMode.TRANSCODE,
            outputContainer = FfmpegContainer.WEBM,
            videoCodec = FfmpegVideoCodec.H264,
            audioCodec = FfmpegAudioCodec.MP3
        ).coerceForContainer(FfmpegContainer.WEBM)
        assertEquals(FfmpegVideoCodec.VP9, h264InWebm.videoCodec)
        assertEquals(FfmpegAudioCodec.OPUS, h264InWebm.audioCodec)

        val copyInTranscodeMp4 = FfmpegOptions(
            mode = FfmpegMode.TRANSCODE,
            outputContainer = FfmpegContainer.MP4,
            videoCodec = FfmpegVideoCodec.COPY,
            audioCodec = FfmpegAudioCodec.COPY
        ).coerceForContainer(FfmpegContainer.MP4)
        assertEquals(FfmpegVideoCodec.H264, copyInTranscodeMp4.videoCodec)
        assertEquals(FfmpegAudioCodec.AAC, copyInTranscodeMp4.audioCodec)
    }

    @Test
    fun `VP9 and AV1 CRF mode emit -b_v 0 and -row-mt 1`() {
        val vp9 = FfmpegOptions(
            mode = FfmpegMode.TRANSCODE,
            outputContainer = FfmpegContainer.WEBM,
            videoCodec = FfmpegVideoCodec.VP9,
            audioCodec = FfmpegAudioCodec.OPUS,
            qualityCrf = FfmpegQualityCrf.BALANCED
        )
        val vp9Args = vp9.buildFfmpegArgs("/tmp/in.mkv", "/tmp/out.webm")
        assertTrue(vp9Args.contains("libvpx-vp9"))
        assertEquals(listOf("-b:v", "0"), vp9Args.windowed(2).first { it[0] == "-b:v" })
        assertEquals(listOf("-row-mt", "1"), vp9Args.windowed(2).first { it[0] == "-row-mt" })

        val av1 = vp9.copy(videoCodec = FfmpegVideoCodec.AV1)
        val av1Preview = av1.buildFfmpegCommandPreview("clip.mp4", "clip_av1")
        assertTrue(av1Preview.contains("libaom-av1"))
        assertTrue(av1Preview.contains("-b:v 0"))
        assertTrue(av1Preview.contains("-row-mt 1"))
    }

    @Test
    fun `buildSimpleSummary says Auto-remove original and customFlags are tokenized`() {
        val options = FfmpegOptions(
            mode = FfmpegMode.TRANSCODE,
            outputContainer = FfmpegContainer.MP4,
            videoCodec = FfmpegVideoCodec.H264,
            audioCodec = FfmpegAudioCodec.AAC,
            removeSourceAfterConvert = true,
            customFlags = "-metadata title=\"My Video\" -threads 2"
        )
        val summary = options.buildSimpleSummary()
        assertTrue(summary.contains("Auto-remove original"))
        assertFalse(summary.contains("Auto-remove MKV"))

        val args = options.buildFfmpegArgs("my_clip.mp4", "my_clip_out.mp4")
        val metaIdx = args.indexOf("-metadata")
        assertTrue(metaIdx >= 0)
        assertEquals("title=My Video", args[metaIdx + 1])
        assertEquals("2", args[args.indexOf("-threads") + 1])
    }

    @Test
    fun `MediaCatalog size formatting uses Locale US`() {
        assertEquals(142.0, MediaCatalog.parseSizeMb("142 MB"), 0.001)
        assertEquals(1536.0, MediaCatalog.parseSizeMb("1.5 GB"), 0.001)
        assertEquals("1.5 GB", MediaCatalog.formatStorageMb(1536.0))
        assertEquals("68 MB", MediaCatalog.formatStorageMb(68.0))
    }
}

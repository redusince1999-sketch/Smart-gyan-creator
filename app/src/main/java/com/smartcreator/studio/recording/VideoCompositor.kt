package com.smartcreator.studio.recording

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sin

class VideoCompositor(
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val bitrateMbps: Int,
    private val preferHevc: Boolean,
    private val recordMic: Boolean,
    private val outputFile: File
) {
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var audioRecord: AudioRecord? = null

    private var renderThread: Thread? = null
    private var drainThread: Thread? = null
    private var audioThread: Thread? = null

    private var muxer: MediaMuxer? = null
    private var videoTrackIndex: Int = -1
    private var audioTrackIndex: Int = -1
    private var videoTrackAdded = false
    private var audioTrackAdded = false
    private var muxerStarted = false
    private var hasWrittenVideoSample = false

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var inputSurface: Surface? = null

    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val isMicMuted = AtomicBoolean(false)
    private val muxerLock = Any()

    fun start(): Boolean {
        return runCatching {
            outputFile.parentFile?.mkdirs()

            val evenW = if (width % 2 == 0) width.coerceIn(320, 1920) else (width - 1).coerceIn(320, 1920)
            val evenH = if (height % 2 == 0) height.coerceIn(320, 1920) else (height - 1).coerceIn(320, 1920)

            val mime = MediaFormat.MIMETYPE_VIDEO_AVC
            val vFormat = MediaFormat.createVideoFormat(mime, evenW, evenH).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, bitrateMbps.coerceIn(2, 24) * 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps.coerceIn(15, 60))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val vCodec = MediaCodec.createEncoderByType(mime)
            vCodec.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val codecSurface = vCodec.createInputSurface()
            vCodec.start()

            val mediaMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            videoEncoder = vCodec
            inputSurface = codecSurface
            muxer = mediaMuxer
            videoTrackIndex = -1
            audioTrackIndex = -1
            videoTrackAdded = false
            audioTrackAdded = false
            muxerStarted = false
            hasWrittenVideoSample = false
            isPaused.set(false)
            isRunning.set(true)

            if (recordMic) {
                setupAudioPipeline()
            } else {
                audioTrackAdded = true
            }

            startVideoDrainThread()
            startEglRenderLoop(codecSurface, evenW, evenH)
            true
        }.getOrElse {
            Log.e("VideoCompositor", "Failed to start MP4 pipeline", it)
            release()
            false
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused.set(paused)
    }

    fun setMicMuted(muted: Boolean) {
        isMicMuted.set(muted)
    }

    private fun initEgl(surface: Surface): Boolean {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return false

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
            EGL14.eglTerminate(display)
            return false
        }
        val config = configs[0] ?: return false

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (context == EGL14.EGL_NO_CONTEXT) {
            EGL14.eglTerminate(display)
            return false
        }

        val winAttribs = intArrayOf(EGL14.EGL_NONE)
        val eglSurf = EGL14.eglCreateWindowSurface(display, config, surface, winAttribs, 0)
        if (eglSurf == EGL14.EGL_NO_SURFACE) {
            EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
            return false
        }

        if (!EGL14.eglMakeCurrent(display, eglSurf, eglSurf, context)) {
            EGL14.eglDestroySurface(display, eglSurf)
            EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
            return false
        }

        eglDisplay = display
        eglContext = context
        eglSurface = eglSurf
        return true
    }

    private fun releaseEgl() {
        runCatching {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }

    private fun startEglRenderLoop(surface: Surface, w: Int, h: Int) {
        val frameIntervalMs = (1000L / fps.coerceIn(15, 30)).coerceAtLeast(33L)
        renderThread = Thread({
            try {
                if (!initEgl(surface)) {
                    Log.e("VideoCompositor", "EGL init failed")
                    return@Thread
                }
                GLES20.glViewport(0, 0, w, h)
                val startMs = SystemClock.elapsedRealtime()
                var pausedAccumMs = 0L
                var lastPauseStartMs = 0L

                while (isRunning.get()) {
                    if (isPaused.get()) {
                        if (lastPauseStartMs == 0L) lastPauseStartMs = SystemClock.elapsedRealtime()
                        try {
                            Thread.sleep(25L)
                        } catch (_: InterruptedException) {
                            break
                        }
                        continue
                    } else if (lastPauseStartMs != 0L) {
                        pausedAccumMs += (SystemClock.elapsedRealtime() - lastPauseStartMs).coerceAtLeast(0L)
                        lastPauseStartMs = 0L
                    }

                    val activeMs = (SystemClock.elapsedRealtime() - startMs - pausedAccumMs).coerceAtLeast(0L)
                    val pulse = 0.08f + 0.05f * sin(activeMs / 450.0).toFloat()
                    GLES20.glClearColor(0.05f + pulse, 0.07f + pulse * 0.6f, 0.11f, 1.0f)
                    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)

                    try {
                        Thread.sleep(frameIntervalMs)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            } catch (t: Throwable) {
                Log.e("VideoCompositor", "EGL render loop error", t)
            } finally {
                releaseEgl()
            }
        }, "StudioEglRenderThread").apply { start() }
    }

    private fun setupAudioPipeline() {
        runCatching {
            val sampleRate = 44100
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioEncoding = AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioEncoding)
            if (minBuf <= 0) {
                audioTrackAdded = true
                return
            }

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioEncoding,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                audioTrackAdded = true
                return
            }

            val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
            }

            val aCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            aCodec.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aCodec.start()

            recorder.startRecording()
            audioRecord = recorder
            audioEncoder = aCodec

            audioThread = Thread({
                val pcmBuffer = ByteArray(minBuf)
                val silentBuffer = ByteArray(minBuf)
                val info = MediaCodec.BufferInfo()
                val startNs = System.nanoTime()

                while (isRunning.get()) {
                    val read = recorder.read(pcmBuffer, 0, pcmBuffer.size)
                    if (read > 0 && !isPaused.get()) {
                        val inIdx = aCodec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = aCodec.getInputBuffer(inIdx)
                            inBuf?.clear()
                            if (isMicMuted.get()) {
                                inBuf?.put(silentBuffer, 0, read)
                            } else {
                                inBuf?.put(pcmBuffer, 0, read)
                            }
                            val ptsUs = ((System.nanoTime() - startNs) / 1000L).coerceAtLeast(0L)
                            aCodec.queueInputBuffer(inIdx, 0, read, ptsUs, 0)
                        }
                    }
                    drainAudioCodec(aCodec, info, endOfStream = false)
                }
                drainAudioCodec(aCodec, info, endOfStream = true)
            }, "StudioAudioEncoderThread").apply { start() }
        }.onFailure {
            Log.w("VideoCompositor", "Audio capture fallback to video-only MP4", it)
            audioTrackAdded = true
        }
    }

    private fun drainAudioCodec(codec: MediaCodec, info: MediaCodec.BufferInfo, endOfStream: Boolean) {
        if (endOfStream) {
            runCatching {
                val idx = codec.dequeueInputBuffer(10_000L)
                if (idx >= 0) codec.queueInputBuffer(idx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
        }
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(info, 0)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        val m = muxer
                        if (m != null && audioTrackIndex < 0) {
                            audioTrackIndex = m.addTrack(codec.outputFormat)
                            audioTrackAdded = true
                            tryStartMuxerLocked(m)
                        }
                    }
                }
                outIdx >= 0 -> {
                    val buf = codec.getOutputBuffer(outIdx)
                    if (buf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        synchronized(muxerLock) {
                            val m = muxer
                            if (m != null && muxerStarted && hasWrittenVideoSample && audioTrackIndex >= 0 && info.presentationTimeUs >= 0L) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                m.writeSampleData(audioTrackIndex, buf, info)
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun startVideoDrainThread() {
        val codec = videoEncoder ?: return
        val info = MediaCodec.BufferInfo()
        drainThread = Thread({
            while (isRunning.get()) {
                drainVideoCodec(codec, info, endOfStream = false)
                try {
                    Thread.sleep(10L)
                } catch (_: InterruptedException) {
                    break
                }
            }
            drainVideoCodec(codec, info, endOfStream = true)
        }, "StudioVideoDrainThread").apply { start() }
    }

    private fun drainVideoCodec(codec: MediaCodec, info: MediaCodec.BufferInfo, endOfStream: Boolean) {
        if (endOfStream) {
            runCatching { codec.signalEndOfInputStream() }
        }
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        val m = muxer
                        if (m != null && videoTrackIndex < 0) {
                            videoTrackIndex = m.addTrack(codec.outputFormat)
                            videoTrackAdded = true
                            tryStartMuxerLocked(m)
                        }
                    }
                }
                outIdx >= 0 -> {
                    val buf = codec.getOutputBuffer(outIdx)
                    if (buf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        synchronized(muxerLock) {
                            val m = muxer
                            if (m != null && muxerStarted && videoTrackIndex >= 0 && info.presentationTimeUs >= 0L) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                m.writeSampleData(videoTrackIndex, buf, info)
                                hasWrittenVideoSample = true
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun tryStartMuxerLocked(m: MediaMuxer) {
        if (!muxerStarted && videoTrackAdded && audioTrackAdded) {
            m.start()
            muxerStarted = true
        }
    }

    fun finishAndRelease(): File? {
        isRunning.set(false)
        runCatching { renderThread?.join(1500L) }
        runCatching { audioThread?.join(1500L) }
        runCatching { drainThread?.join(2500L) }

        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null

        runCatching {
            audioEncoder?.stop()
            audioEncoder?.release()
        }
        audioEncoder = null

        runCatching {
            videoEncoder?.stop()
            videoEncoder?.release()
        }
        videoEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        synchronized(muxerLock) {
            runCatching {
                if (muxerStarted && hasWrittenVideoSample) {
                    muxer?.stop()
                }
                muxer?.release()
            }
            muxer = null
            muxerStarted = false
        }

        return if (outputFile.exists() && outputFile.length() > 1024L && hasWrittenVideoSample) outputFile else null
    }

    fun release() {
        finishAndRelease()
    }
}

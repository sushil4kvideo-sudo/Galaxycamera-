package com.sec.android.app.camera.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaActionSound
import android.media.SoundPool
import com.example.R

class SoundPlayer(private val context: Context) {

    private var soundPool: SoundPool? = null
    private var mediaActionSound: MediaActionSound? = null
    private var shutterSoundId = 0
    private var recordStartId = 0
    private var recordStopId = 0
    private var timerId = 0
    private var timer2sId = 0

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build().apply {
                shutterSoundId = loadRawSafely(this, R.raw.burstshot_end)
                recordStartId = loadRawSafely(this, R.raw.cam_start)
                recordStopId = loadRawSafely(this, R.raw.cam_stop)
                timerId = loadRawSafely(this, R.raw.camera_timer)
                timer2sId = loadRawSafely(this, R.raw.camera_timer_2sec)
            }
        mediaActionSound = runCatching {
            MediaActionSound().apply {
                load(MediaActionSound.SHUTTER_CLICK)
                load(MediaActionSound.START_VIDEO_RECORDING)
                load(MediaActionSound.STOP_VIDEO_RECORDING)
            }
        }.getOrNull()
    }

    private fun loadRawSafely(pool: SoundPool, resId: Int): Int {
        return runCatching { pool.load(context, resId, 1) }.getOrDefault(0)
    }

    fun playShutter(enabled: Boolean) {
        if (!enabled) return
        if (shutterSoundId != 0) {
            soundPool?.play(shutterSoundId, 0.9f, 0.9f, 1, 0, 1f)
        } else {
            mediaActionSound?.play(MediaActionSound.SHUTTER_CLICK)
        }
    }

    fun playRecordStart(enabled: Boolean) {
        if (!enabled) return
        if (recordStartId != 0) {
            soundPool?.play(recordStartId, 0.9f, 0.9f, 1, 0, 1f)
        } else {
            mediaActionSound?.play(MediaActionSound.START_VIDEO_RECORDING)
        }
    }

    fun playRecordStop(enabled: Boolean) {
        if (!enabled) return
        if (recordStopId != 0) {
            soundPool?.play(recordStopId, 0.9f, 0.9f, 1, 0, 1f)
        } else {
            mediaActionSound?.play(MediaActionSound.STOP_VIDEO_RECORDING)
        }
    }

    fun playTimerTick(enabled: Boolean, urgent: Boolean) {
        if (!enabled) return
        val id = if (urgent && timer2sId != 0) timer2sId else timerId
        if (id != 0) {
            soundPool?.play(id, 0.7f, 0.7f, 1, 0, 1f)
        }
    }

    fun release() {
        soundPool?.release()
        soundPool = null
        mediaActionSound?.release()
        mediaActionSound = null
    }
}

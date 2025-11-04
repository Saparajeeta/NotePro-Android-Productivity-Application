package com.simplemobiletools.notes.pro.helpers

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.app.ActivityCompat
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.IOException

class OfflineSpeechService(private val context: Context) {

    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var audioRecord: AudioRecord? = null
    private var isListening = false
    private var recordingThread: Thread? = null

    companion object {
        private const val TAG = "SpeechService"
        private const val SAMPLE_RATE = 16000f
        private const val MODEL_DIR_NAME = "vosk-model-small-en-us-0.15"
    }

    /**
     * Initialize the Vosk model
     * @return true if initialization successful
     */
    fun initialize(): Boolean {
        return try {
            // Extract model from assets if not already extracted
            val modelDir = extractModel()

            if (!modelDir.exists()) {
                Log.e(TAG, "Model directory does not exist")
                return false
            }

            // Initialize Vosk model
            model = Model(modelDir.absolutePath)
            recognizer = Recognizer(model, SAMPLE_RATE)

            Log.d(TAG, "Speech recognition initialized successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize: ${e.message}", e)
            false
        }
    }

    /**
     * Extract Vosk model from assets to internal storage
     */
    private fun extractModel(): File {
        val modelDir = File(context.filesDir, MODEL_DIR_NAME)

        if (!modelDir.exists()) {
            Log.d(TAG, "Extracting model from assets...")
            modelDir.mkdirs()

            try {
                val assetManager = context.assets
                val modelAssets = "models/$MODEL_DIR_NAME"
                copyAssetFolder(assetManager, modelAssets, modelDir.absolutePath)
                Log.d(TAG, "Model extracted successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Error extracting model: ${e.message}", e)
            }
        }

        return modelDir
    }

    private fun copyAssetFolder(assetManager: AssetManager, srcName: String, dstName: String) {
        try {
            val files = assetManager.list(srcName) ?: return

            if (files.isEmpty()) {
                // It's a file
                copyAssetFile(assetManager, srcName, dstName)
            } else {
                // It's a folder
                File(dstName).mkdirs()
                files.forEach { file ->
                    copyAssetFolder(assetManager, "$srcName/$file", "$dstName/$file")
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Copy error: ${e.message}", e)
        }
    }

    private fun copyAssetFile(assetManager: AssetManager, srcName: String, dstName: String) {
        try {
            assetManager.open(srcName).use { input ->
                File(dstName).outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error copying file $srcName: ${e.message}", e)
        }
    }

    /**
     * Start listening to microphone and recognizing speech
     */
    fun startListening(onResult: (String) -> Unit, onPartialResult: (String) -> Unit) {
        if (isListening) {
            Log.w(TAG, "Already listening")
            return
        }

        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "No RECORD_AUDIO permission")
            return
        }

        isListening = true

        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE.toInt(),
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE.toInt(),
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        audioRecord?.startRecording()
        Log.d(TAG, "Recording started")

        // Process audio in background thread
        recordingThread = Thread {
            val buffer = ShortArray(bufferSize)

            while (isListening && audioRecord != null) {
                val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: 0

                if (readSize > 0) {
                    try {
                        if (recognizer?.acceptWaveForm(buffer, readSize) == true) {
                            // Final result
                            val result = recognizer?.result
                            result?.let { parseResult(it, onResult) }
                        } else {
                            // Partial result
                            val partial = recognizer?.partialResult
                            partial?.let { parsePartialResult(it, onPartialResult) }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Recognition error: ${e.message}", e)
                    }
                }
            }

            Log.d(TAG, "Recording thread finished")
        }
        recordingThread?.start()
    }

    /**
     * Stop listening and return final result
     */
    fun stopListening(): String {
        isListening = false

        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping recording: ${e.message}", e)
        }

        audioRecord = null

        try {
            recordingThread?.join(1000)
        } catch (e: Exception) {
            Log.e(TAG, "Error joining thread: ${e.message}", e)
        }

        val finalResult = recognizer?.finalResult ?: "{}"
        Log.d(TAG, "Final result: $finalResult")

        // Reset recognizer for next use
        try {
            recognizer?.close()
            recognizer = model?.let { Recognizer(it, SAMPLE_RATE) }
        } catch (e: Exception) {
            Log.e(TAG, "Error resetting recognizer: ${e.message}", e)
        }

        return parseResultText(finalResult)
    }

    private fun parseResult(json: String, callback: (String) -> Unit) {
        try {
            val jsonObject = JSONObject(json)
            val text = jsonObject.optString("text", "")
            if (text.isNotEmpty()) {
                callback(text)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Parse error: ${e.message}", e)
        }
    }

    private fun parsePartialResult(json: String, callback: (String) -> Unit) {
        try {
            val jsonObject = JSONObject(json)
            val partial = jsonObject.optString("partial", "")
            callback(partial)
        } catch (e: Exception) {
            Log.e(TAG, "Parse partial error: ${e.message}", e)
        }
    }

    private fun parseResultText(json: String): String {
        return try {
            val jsonObject = JSONObject(json)
            jsonObject.optString("text", "")
        } catch (e: Exception) {
            Log.e(TAG, "Parse result text error: ${e.message}", e)
            ""
        }
    }

    /**
     * Release all resources
     */
    fun release() {
        stopListening()
        try {
            recognizer?.close()
            model?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing resources: ${e.message}", e)
        }
        recognizer = null
        model = null
        Log.d(TAG, "Resources released")
    }
}

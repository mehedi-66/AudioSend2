package com.example.audiosend2

import android.Manifest
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket

class MainActivity : ComponentActivity() {

    private var streamingJob: Job? = null

    private val requestAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                startStreaming()
            } else {
                Toast.makeText(this, "Audio permission is required", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        StreamingUI()
                    }
                }
            }
        }
    }

    @Composable
    fun StreamingUI() {
        var isStreaming by remember { mutableStateOf(false) }

        Button(onClick = {
            if (!isStreaming) {
                if (checkAudioPermission()) {
                    startStreaming()
                    isStreaming = true
                } else {
                    requestAudioPermission()
                }
            } else {
                stopStreaming()
                isStreaming = false
            }
        }) {
            Text(text = if (isStreaming) "Stop Streaming" else "Start Streaming")
        }
    }

    private fun checkAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermission() {
        requestAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

//    private fun startStreaming() {
//        streamingJob = CoroutineScope(Dispatchers.IO).launch {
//            var socket: Socket? = null
//            var recorder: AudioRecord? = null
//            var audioTrack: AudioTrack? = null
//
//            try {
//                // 1. Connect to the ADB tunnel
//                socket = Socket("127.0.0.1", 8080)
//                val output = DataOutputStream(socket.getOutputStream())
//                val input = DataInputStream(socket.getInputStream())
//
//                val sampleRate = 16000
//                val bufferSize = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
//
//                // Initialize Recorder
//                recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,
//                    sampleRate,
//                    AudioFormat.CHANNEL_IN_MONO,
//                    AudioFormat.ENCODING_PCM_16BIT,
//                    bufferSize)
//
//                // Initialize AudioTrack
//                val speakerBufferSize = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
//                audioTrack = AudioTrack.Builder()
//                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
//                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
//                    .setBufferSizeInBytes(speakerBufferSize)
//                    .setTransferMode(AudioTrack.MODE_STREAM)
//                    .build()
//
//                recorder.startRecording()
//                audioTrack.play()
//
//                // 2. Launch SENDING coroutine
//                val sendJob = launch {
//                    val micBuffer = ByteArray(bufferSize)
//                    try {
//                        while (isActive) {
//                            val readMic = recorder.read(micBuffer, 0, micBuffer.size)
//                            if (readMic > 0) {
//                                output.write(micBuffer, 0, readMic)
//                                output.flush() // Forces data to PC immediately
//                            }
//                        }
//                    } catch (e: Exception) { e.printStackTrace() }
//                }
//
//                // 3. Launch RECEIVING coroutine
//                val receiveJob = launch {
//                    val speakerBuffer = ByteArray(speakerBufferSize)
//                    try {
//                        while (isActive) {
//                            val readSpeaker = input.read(speakerBuffer)
//                            if (readSpeaker > 0) {
//                                audioTrack.write(speakerBuffer, 0, readSpeaker)
//                            }
//                        }
//                    } catch (e: Exception) { e.printStackTrace() }
//                }
//
//                // Keep coroutine alive until cancelled
//                joinAll(sendJob, receiveJob)
//
//            } catch (e: Exception) {
//                e.printStackTrace()
//                withContext(Dispatchers.Main) {
//                    Toast.makeText(this@MainActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
//                }
//            } finally {
//                // IMPORTANT: Cleanup resources to prevent microphone lock-up
//                recorder?.stop()
//                recorder?.release()
//                audioTrack?.stop()
//                audioTrack?.release()
//                socket?.close()
//                // Update UI state to "Stop"
//                withContext(Dispatchers.Main) {
//                    // You may want to update a State variable here to reset the button
//                }
//            }
//        }
//    }
//private fun startStreaming() {
//    streamingJob = CoroutineScope(Dispatchers.IO).launch {
//        var socket: Socket? = null
//        var recorder: AudioRecord? = null
//        var audioTrack: AudioTrack? = null
//
//        try {
//            socket = Socket("127.0.0.1", 8080)
//
//            // WRAP IN BUFFERED STREAMS: This reduces CPU overhead for network syscalls
//            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
//            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
//
//            val sampleRate = 16000
//            val bufferSize = AudioRecord.getMinBufferSize(
//                sampleRate,
//                AudioFormat.CHANNEL_IN_MONO,
//                AudioFormat.ENCODING_PCM_16BIT
//            )
//
//            // 1. IMPROVED RECORDER: Using VOICE_COMMUNICATION for noise/echo suppression
//            recorder = AudioRecord(
//                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
//                sampleRate,
//                AudioFormat.CHANNEL_IN_MONO,
//                AudioFormat.ENCODING_PCM_16BIT,
//                bufferSize
//            )
//
//            // 2. IMPROVED AUDIOTRACK: Increased buffer size to 2x to prevent "popping" noise
//            val speakerBufferSize = AudioTrack.getMinBufferSize(
//                sampleRate,
//                AudioFormat.CHANNEL_OUT_MONO,
//                AudioFormat.ENCODING_PCM_16BIT
//            ) * 2
//
//            audioTrack = AudioTrack.Builder()
//                .setAudioAttributes(AudioAttributes.Builder()
//                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION) // Changed for clarity
//                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
//                    .build())
//                .setAudioFormat(AudioFormat.Builder()
//                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
//                    .setSampleRate(sampleRate)
//                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
//                    .build())
//                .setBufferSizeInBytes(speakerBufferSize)
//                .setTransferMode(AudioTrack.MODE_STREAM)
//                .build()
//
//            recorder.startRecording()
//            audioTrack.play()
//
//            // 3. SENDING COROUTINE
//            val sendJob = launch {
//                val micBuffer = ByteArray(bufferSize)
//                try {
//                    while (isActive) {
//                        val readMic = recorder.read(micBuffer, 0, micBuffer.size)
//                        if (readMic > 0) {
//                            output.write(micBuffer, 0, readMic)
//                            // We flush to ensure real-time delivery,
//                            // but the BufferedOutputStream handles the internal byte chunks efficiently
//                            output.flush()
//                        }
//                    }
//                } catch (e: Exception) { e.printStackTrace() }
//            }
//
//            // 4. RECEIVING COROUTINE
//            val receiveJob = launch {
//                val speakerBuffer = ByteArray(1024)
//                try {
//                    while (isActive) {
//                        val readSpeaker = input.read(speakerBuffer)
//                        if (readSpeaker > 0) {
//                            audioTrack.write(speakerBuffer, 0, readSpeaker)
//                        }
//                    }
//                } catch (e: Exception) { e.printStackTrace() }
//            }
//
//            joinAll(sendJob, receiveJob)
//
//        } catch (e: Exception) {
//            e.printStackTrace()
//            withContext(Dispatchers.Main) {
//                Toast.makeText(this@MainActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
//            }
//        } finally {
//            recorder?.stop()
//            recorder?.release()
//            audioTrack?.stop()
//            audioTrack?.release()
//            socket?.close()
//        }
//    }
//}
//private fun startStreaming() {
//    streamingJob = CoroutineScope(Dispatchers.IO).launch {
//        var socket: Socket? = null
//        var recorder: AudioRecord? = null
//        var audioTrack: AudioTrack? = null
//
//        try {
//            socket = Socket("127.0.0.1", 8080)
//            socket.tcpNoDelay = true // Vital: minimizes small packet delay
//
//            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
//            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
//
//            val sampleRate = 16000
//            val bufferSize = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
//
//            recorder = AudioRecord(
//                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
//                sampleRate,
//                AudioFormat.CHANNEL_IN_MONO,
//                AudioFormat.ENCODING_PCM_16BIT,
//                bufferSize
//            )
//
//            // --- NOISE REDUCTION HARDWARE ATTACHMENT ---
//            if (NoiseSuppressor.isAvailable()) {
//                NoiseSuppressor.create(recorder.audioSessionId).apply { enabled = true }
//            }
//            if (AcousticEchoCanceler.isAvailable()) {
//                AcousticEchoCanceler.create(recorder.audioSessionId).apply { enabled = true }
//            }
//            // Disabling Automatic Gain Control can sometimes stop that "hissing" during silence
//            if (AutomaticGainControl.isAvailable()) {
//                AutomaticGainControl.create(recorder.audioSessionId).apply { enabled = false }
//            }
//
//            val speakerBufferSize = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT) * 4
//            audioTrack = AudioTrack.Builder()
//                .setAudioAttributes(AudioAttributes.Builder()
//                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
//                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
//                .setAudioFormat(AudioFormat.Builder()
//                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
//                    .setSampleRate(sampleRate)
//                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
//                .setBufferSizeInBytes(speakerBufferSize)
//                .build()
//
//            recorder.startRecording()
//            audioTrack.play()
//
//            // SENDING: Smaller chunks are better for latency
//            val sendJob = launch {
//                val micBuffer = ShortArray(bufferSize / 2) // Use Shorts for 16-bit PCM
//                try {
//                    while (isActive) {
//                        val readCount = recorder.read(micBuffer, 0, micBuffer.size)
//                        if (readCount > 0) {
//                            for (i in 0 until readCount) {
//                                output.writeShort(micBuffer[i].toInt())
//                            }
//                            output.flush()
//                        }
//                    }
//                } catch (e: Exception) { e.printStackTrace() }
//            }
//
//            // RECEIVING: Alignment is key
//            val receiveJob = launch {
//                val speakerBuffer = ShortArray(bufferSize / 2)
//                try {
//                    while (isActive) {
//                        // Read exactly enough to fill our short array to prevent misalignment static
//                        for (i in speakerBuffer.indices) {
//                            speakerBuffer[i] = input.readShort()
//                        }
//                        audioTrack.write(speakerBuffer, 0, speakerBuffer.size)
//                    }
//                } catch (e: Exception) { e.printStackTrace() }
//            }
//
//            joinAll(sendJob, receiveJob)
//
//        } catch (e: Exception) {
//            e.printStackTrace()
//        } finally {
//            recorder?.stop()
//            recorder?.release()
//            audioTrack?.stop()
//            audioTrack?.release()
//            socket?.close()
//        }
//    }
//}
private fun startStreaming() {
    streamingJob = CoroutineScope(Dispatchers.IO).launch {
        var socket: Socket? = null
        var recorder: AudioRecord? = null
        var audioTrack: AudioTrack? = null

        try {
            socket = Socket("127.0.0.1", 8080)
            socket.tcpNoDelay = true

            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

            val sampleRate = 16000
            val bufferSize = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)

            // RECORDER with Noise Suppression
            recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize)

            // AUDIOTRACK with Jitter Buffer (4x size)
            // Increasing this size removes the "clock" ticking noise
            val speakerBufferSize = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT) * 4

            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(speakerBufferSize)
                .build()

            recorder.startRecording()
            audioTrack.play()

            // SENDING (Phone Mic -> PC)
            val sendJob = launch {
                val micBuffer = ByteArray(bufferSize)
                while (isActive) {
                    val read = recorder.read(micBuffer, 0, micBuffer.size)
                    if (read > 0) {
                        output.write(micBuffer, 0, read)
                        output.flush()
                    }
                }
            }

            // RECEIVING (PC YouTube -> Phone Speakers)
            val receiveJob = launch {
                // Large chunks help keep the stream smooth
                val speakerBuffer = ByteArray(1024)
                while (isActive) {
                    try {
                        // readFully ensures we don't play partial data which causes "clicks"
                        input.readFully(speakerBuffer)
                        audioTrack.write(speakerBuffer, 0, speakerBuffer.size)
                    } catch (e: Exception) { break }
                }
            }

            joinAll(sendJob, receiveJob)
        } catch (e: Exception) { e.printStackTrace() }
        finally {
            recorder?.release(); audioTrack?.release(); socket?.close()
        }
    }
}
    private fun stopStreaming() {
        // This will trigger the 'finally' block in the coroutine above
        streamingJob?.cancel()
        streamingJob = null
    }

}

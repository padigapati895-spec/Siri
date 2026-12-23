package com.example.security

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class VoiceCaptureResult(
    val embedding: FloatArray,
    val voicedFrameCount: Int,
    val durationMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VoiceCaptureResult) return false
        return embedding.contentEquals(other.embedding) &&
            voicedFrameCount == other.voicedFrameCount &&
            durationMs == other.durationMs
    }

    override fun hashCode(): Int {
        var result = embedding.contentHashCode()
        result = 31 * result + voicedFrameCount
        result = 31 * result + durationMs.hashCode()
        return result
    }
}

sealed interface VoiceCaptureOutcome {
    data class Captured(val result: VoiceCaptureResult) : VoiceCaptureOutcome
    data class Error(val message: String) : VoiceCaptureOutcome
}

object VoiceprintEngine {
    const val SAMPLE_RATE = 16_000
    const val FRAME_SIZE = 512
    const val HOP_SIZE = 256
    const val NUM_BANDS = 16
    const val EMBEDDING_SIZE = 24
    private const val MIN_VOICED_FRAMES = 8

    @SuppressLint("MissingPermission")
    suspend fun recordAndExtract(
        durationMs: Long = 2600L,
        onLevel: (Float) -> Unit,
        onProgress: (Float) -> Unit
    ): VoiceCaptureOutcome = withContext(Dispatchers.Default) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            return@withContext VoiceCaptureOutcome.Error("Microphone buffer could not be initialized.")
        }

        val bufferSize = max(minBuf * 2, FRAME_SIZE * 4)
        var audioRecord: AudioRecord? = null

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext VoiceCaptureOutcome.Error(
                    "Microphone is busy or unavailable. Close other voice apps and retry."
                )
            }

            val totalSamplesTarget = ((SAMPLE_RATE * durationMs) / 1000L).toInt()
            val samples = ShortArray(totalSamplesTarget)
            val chunk = ShortArray(HOP_SIZE * 2)
            var collected = 0

            audioRecord.startRecording()
            val startMs = System.currentTimeMillis()

            while (collected < totalSamplesTarget) {
                currentCoroutineContext().ensureActive()
                val remaining = totalSamplesTarget - collected
                val toRead = min(chunk.size, remaining)
                val read = audioRecord.read(chunk, 0, toRead)
                if (read > 0) {
                    System.arraycopy(chunk, 0, samples, collected, read)
                    collected += read

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = chunk[i] / 32768.0
                        sumSq += s * s
                    }
                    val rms = sqrt(sumSq / read.coerceAtLeast(1)).toFloat()
                    onLevel((rms * 7.5f).coerceIn(0f, 1f))
                    onProgress((collected.toFloat() / totalSamplesTarget.toFloat()).coerceIn(0f, 1f))
                } else if (read < 0) {
                    break
                }
            }

            val elapsedMs = System.currentTimeMillis() - startMs
            onLevel(0f)

            val extracted = extractEmbedding(samples, collected)
            // Zero out raw PCM audio immediately after feature extraction.
            samples.fill(0)
            chunk.fill(0)

            if (extracted == null) {
                VoiceCaptureOutcome.Error(
                    "Too quiet or not enough speech detected. Speak clearly closer to the mic."
                )
            } else {
                VoiceCaptureOutcome.Captured(
                    VoiceCaptureResult(
                        embedding = extracted.first,
                        voicedFrameCount = extracted.second,
                        durationMs = elapsedMs
                    )
                )
            }
        } catch (e: SecurityException) {
            VoiceCaptureOutcome.Error("Microphone permission is required for voice verification.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            VoiceCaptureOutcome.Error(e.localizedMessage ?: "Audio capture failed.")
        } finally {
            try {
                if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            } catch (_: Exception) {
            }
            try {
                audioRecord?.release()
            } catch (_: Exception) {
            }
            onLevel(0f)
        }
    }

    /**
     * Computes a compact 24-D L2-normalized acoustic voiceprint embedding from mono 16 kHz PCM:
     *  - [0..15]: Mean log spectral band energies across 16 perceptual frequency bands (100Hz–7.6kHz)
     *  - [16]: Spectral centroid mean (normalized)
     *  - [17]: Spectral centroid spread
     *  - [18]: Zero-crossing rate mean
     *  - [19]: Zero-crossing rate spread
     *  - [20]: Estimated fundamental pitch (Hz, normalized) mean from autocorrelation
     *  - [21]: Pitch spread
     *  - [22]: Spectral flatness / harmonicity ratio
     *  - [23]: Voiced energy crest ratio
     */
    private fun extractEmbedding(samples: ShortArray, length: Int): Pair<FloatArray, Int>? {
        if (length < FRAME_SIZE * 2) return null

        val hann = FloatArray(FRAME_SIZE) { i ->
            (0.5 - 0.5 * cos(2.0 * PI * i / (FRAME_SIZE - 1))).toFloat()
        }

        // Compute per-frame energies first to build an adaptive voice activity threshold.
        val frameRms = ArrayList<Double>()
        var pos = 0
        while (pos + FRAME_SIZE <= length) {
            var sq = 0.0
            for (i in 0 until FRAME_SIZE) {
                val v = samples[pos + i] / 32768.0
                sq += v * v
            }
            frameRms.add(sqrt(sq / FRAME_SIZE))
            pos += HOP_SIZE
        }
        if (frameRms.isEmpty()) return null

        val maxRms = frameRms.maxOrNull() ?: 0.0
        if (maxRms < 0.015) return null
        val vadThreshold = max(0.012, maxRms * 0.22)

        val bandBins = buildMelBandRanges()
        val bandMeans = DoubleArray(NUM_BANDS)
        val centroids = ArrayList<Double>()
        val zcrs = ArrayList<Double>()
        val pitches = ArrayList<Double>()
        val flatnessList = ArrayList<Double>()
        val crestList = ArrayList<Double>()

        val frame = DoubleArray(FRAME_SIZE)
        val mag = DoubleArray(FRAME_SIZE / 2)

        var voicedFrames = 0
        var frameIdx = 0
        pos = 0
        while (pos + FRAME_SIZE <= length && frameIdx < frameRms.size) {
            val rms = frameRms[frameIdx]
            if (rms >= vadThreshold) {
                voicedFrames++
                var peak = 1e-6
                var zcCount = 0
                var prev = samples[pos] / 32768.0

                for (i in 0 until FRAME_SIZE) {
                    val raw = samples[pos + i] / 32768.0
                    val absVal = abs(raw)
                    if (absVal > peak) peak = absVal
                    if ((raw >= 0 && prev < 0) || (raw < 0 && prev >= 0)) zcCount++
                    prev = raw
                    frame[i] = raw * hann[i]
                }

                // Compute DFT magnitude spectrum for the half-spectrum bins used by bands.
                computePowerSpectrum(frame, mag)

                // Normalize frame energy so microphone distance affects matching less.
                val bandVals = DoubleArray(NUM_BANDS)
                var totalEnergy = 1e-9
                var weightedFreq = 0.0
                var logSum = 0.0
                var binCount = 0

                for (b in 0 until NUM_BANDS) {
                    val (startBin, endBin) = bandBins[b]
                    var sum = 0.0
                    for (k in startBin..endBin) {
                        val e = mag[k]
                        sum += e
                        totalEnergy += e
                        weightedFreq += k * e
                        logSum += ln(e + 1e-9)
                        binCount++
                    }
                    bandVals[b] = sum / max(1, endBin - startBin + 1)
                }

                val frameLogRef = log10(totalEnergy / max(1, binCount) + 1e-9)
                for (b in 0 until NUM_BANDS) {
                    bandMeans[b] += log10(bandVals[b] + 1e-9) - frameLogRef
                }

                centroids.add((weightedFreq / totalEnergy) / (FRAME_SIZE / 2.0))
                zcrs.add(zcCount.toDouble() / FRAME_SIZE.toDouble())
                val geoMean = kotlin.math.exp(logSum / max(1, binCount))
                val arithMean = totalEnergy / max(1, binCount)
                flatnessList.add((geoMean / (arithMean + 1e-9)).coerceIn(0.0, 1.0))
                crestList.add((peak / (rms + 1e-6)).coerceIn(1.0, 10.0) / 10.0)

                val pitchHz = estimatePitchAutocorrelation(samples, pos, FRAME_SIZE, SAMPLE_RATE)
                if (pitchHz in 75.0..420.0) {
                    pitches.add((pitchHz - 75.0) / 345.0)
                }
            }
            pos += HOP_SIZE
            frameIdx++
        }

        if (voicedFrames < MIN_VOICED_FRAMES) return null

        val vector = FloatArray(EMBEDDING_SIZE)
        for (b in 0 until NUM_BANDS) {
            vector[b] = (bandMeans[b] / voicedFrames).toFloat()
        }
        val (cMean, cStd) = meanStd(centroids)
        val (zMean, zStd) = meanStd(zcrs)
        val (pMean, pStd) = if (pitches.isNotEmpty()) meanStd(pitches) else (0.35 to 0.1)
        val (fMean, _) = meanStd(flatnessList)
        val (crMean, _) = meanStd(crestList)

        vector[16] = (cMean * 3.0).toFloat()
        vector[17] = (cStd * 4.0).toFloat()
        vector[18] = (zMean * 4.0).toFloat()
        vector[19] = (zStd * 5.0).toFloat()
        // Slightly stronger weight on vocal pitch range to distinguish speakers.
        vector[20] = (pMean * 3.8).toFloat()
        vector[21] = (pStd * 2.2).toFloat()
        vector[22] = (fMean * 2.5).toFloat()
        vector[23] = (crMean * 2.0).toFloat()

        return normalizeL2(vector) to voicedFrames
    }

    fun averageEmbeddings(samples: List<FloatArray>): FloatArray {
        require(samples.isNotEmpty())
        val out = FloatArray(EMBEDDING_SIZE)
        for (vec in samples) {
            for (i in 0 until EMBEDDING_SIZE) {
                out[i] += vec.getOrElse(i) { 0f }
            }
        }
        for (i in 0 until EMBEDDING_SIZE) {
            out[i] /= samples.size.toFloat()
        }
        return normalizeL2(out)
    }

    /**
     * Combines cosine similarity (timbre + spectral envelope) with pitch closeness for a
     * calibrated 0..100 owner match score.
     */
    fun computeMatchScore(enrolled: FloatArray, candidate: FloatArray): Int {
        if (enrolled.size != EMBEDDING_SIZE || candidate.size != EMBEDDING_SIZE) return 0

        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in 0 until EMBEDDING_SIZE) {
            val a = enrolled[i].toDouble()
            val b = candidate[i].toDouble()
            dot += a * b
            normA += a * a
            normB += b * b
        }
        val cosine = if (normA > 0.0 && normB > 0.0) {
            (dot / (sqrt(normA) * sqrt(normB))).coerceIn(-1.0, 1.0)
        } else {
            0.0
        }

        val pitchDiff = abs(enrolled[20] - candidate[20]).toDouble()
        val pitchPenalty = (pitchDiff * 0.42).coerceIn(0.0, 0.35)

        // Map realistic same-speaker cosine range (~0.70..0.99) cleanly onto 0..100%.
        val mapped = ((cosine - 0.50) / 0.48 - pitchPenalty).coerceIn(0.0, 1.0)
        return (mapped * 100.0).toInt().coerceIn(0, 100)
    }

    private fun buildMelBandRanges(): List<Pair<Int, Int>> {
        val nyquist = SAMPLE_RATE / 2.0
        val minMel = hzToMel(100.0)
        val maxMel = hzToMel(min(7600.0, nyquist - 100.0))
        val ranges = ArrayList<Pair<Int, Int>>(NUM_BANDS)
        val maxBin = (FRAME_SIZE / 2) - 1

        for (i in 0 until NUM_BANDS) {
            val mStart = minMel + (maxMel - minMel) * (i.toDouble() / NUM_BANDS)
            val mEnd = minMel + (maxMel - minMel) * ((i + 1).toDouble() / NUM_BANDS)
            val bStart = ((melToHz(mStart) / nyquist) * maxBin).toInt().coerceIn(1, maxBin)
            val bEnd = ((melToHz(mEnd) / nyquist) * maxBin).toInt().coerceIn(bStart, maxBin)
            ranges.add(bStart to bEnd)
        }
        return ranges
    }

    private fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)
    private fun melToHz(mel: Double): Double = 700.0 * (Math.pow(10.0, mel / 2595.0) - 1.0)

    private fun computePowerSpectrum(input: DoubleArray, output: DoubleArray) {
        val n = input.size
        // Radix-2 iterative Cooley-Tukey FFT (FRAME_SIZE = 512 is a power of 2).
        val re = input.copyOf()
        val im = DoubleArray(n)

        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = kotlin.math.sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }

        for (k in output.indices) {
            output[k] = re[k] * re[k] + im[k] * im[k]
        }
    }

    private fun estimatePitchAutocorrelation(
        samples: ShortArray,
        offset: Int,
        frameSize: Int,
        sampleRate: Int
    ): Double {
        val minLag = sampleRate / 420
        val maxLag = min(frameSize - 1, sampleRate / 75)
        var bestLag = -1
        var bestCorr = 0.0
        var energy = 0.0
        for (i in 0 until frameSize) {
            val s = samples[offset + i] / 32768.0
            energy += s * s
        }
        if (energy < 1e-5) return 0.0

        for (lag in minLag..maxLag) {
            var corr = 0.0
            val count = frameSize - lag
            for (i in 0 until count) {
                corr += (samples[offset + i] / 32768.0) * (samples[offset + i + lag] / 32768.0)
            }
            val normCorr = corr / energy
            if (normCorr > bestCorr) {
                bestCorr = normCorr
                bestLag = lag
            }
        }
        return if (bestCorr > 0.35 && bestLag > 0) sampleRate.toDouble() / bestLag else 0.0
    }

    private fun meanStd(values: List<Double>): Pair<Double, Double> {
        if (values.isEmpty()) return 0.0 to 0.0
        val mean = values.sum() / values.size
        var sq = 0.0
        for (v in values) {
            val d = v - mean
            sq += d * d
        }
        return mean to sqrt(sq / values.size)
    }

    private fun normalizeL2(vec: FloatArray): FloatArray {
        var sq = 0.0
        for (v in vec) sq += v * v
        val norm = sqrt(sq).toFloat()
        if (norm < 1e-6f) return vec
        return FloatArray(vec.size) { i -> vec[i] / norm }
    }
}

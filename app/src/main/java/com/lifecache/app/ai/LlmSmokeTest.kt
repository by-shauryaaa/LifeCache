package com.lifecache.app.ai

import android.content.Context
import android.os.Debug
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Where the on-device model lives. It is copied in over adb for development (GUIDE §6 #5):
 *
 *   adb push gemma3-1b-it-int4.task /data/local/tmp/
 *   adb shell "cat /data/local/tmp/gemma3-1b-it-int4.task | run-as com.lifecache.app sh -c 'mkdir -p files/llm && cat > files/llm/gemma3-1b-it-int4.task'"
 */
object LlmModel {
    private const val DIR = "llm"

    fun dir(context: Context): File = File(context.filesDir, DIR)

    /** The largest `.task` file in the model folder, or null when none was copied in. */
    fun find(context: Context): File? =
        dir(context).listFiles { f -> f.isFile && f.extension == "task" }?.maxByOrNull { it.length() }
}

/**
 * D2.9: the Gemma go/no-go test (GUIDE §11). Three runs in a row, each one a cold load plus one
 * short cited summary. GO only if every run finishes, load ≤ 8 s and the summary ≤ 15 s.
 * Results go to Logcat (tag LcLlm) and to files/llm/smoke.log.
 */
object LlmSmokeTest {
    enum class Backend { CPU, GPU }

    data class Run(val loadMs: Long, val genMs: Long, val outTokens: Int, val pssMb: Int, val text: String) {
        val tokPerSec: Double get() = if (genMs > 0) outTokens * 1000.0 / genMs else 0.0
    }

    data class Result(val backend: Backend, val runs: List<Run>, val error: String?) {
        val go: Boolean
            get() = error == null && runs.size == RUNS &&
                runs.all { it.loadMs <= MAX_LOAD_MS && it.genMs <= MAX_GEN_MS }

        fun report(): String = buildString {
            append("${backend.name}: ${if (go) "GO" else "NO-GO"}\n")
            runs.forEachIndexed { i, r ->
                append("Run ${i + 1}: load ${r.loadMs} ms · summary ${r.genMs} ms · ${r.outTokens} tok · ")
                append("%.1f tok/s · PSS %d MB\n".format(r.tokPerSec, r.pssMb))
            }
            if (error != null) append("Stopped: $error\n")
            runs.lastOrNull()?.let { append("Last answer: ${it.text.trim().take(240)}") }
        }
    }

    const val RUNS = 3
    const val MAX_LOAD_MS = 8_000L
    const val MAX_GEN_MS = 15_000L
    private const val TAG = "LcLlm"

    /** A fixed, bounded evidence list like the real one (GUIDE §11), so runs are comparable. */
    private val PROMPT = """
        <start_of_turn>user
        You summarise one event from a person's phone data. Use only the evidence below.
        Write at most 2 sentences and under 60 words. After each claim, cite its id like [ev:3].

        Event: College presentation, Thu 3 Dec, 10:00-11:02, Seminar Hall B.
        [ev:1] 09:58 photo of the campus building, has location.
        [ev:2] 10:04-11:02 stayed at Seminar Hall B, 31 location fixes.
        [ev:3] 10:05-10:46 PowerPoint open, 41 min.
        [ev:4] 10:08-10:21 voice recording, 12 min 48 s.
        [ev:5] 10:48 WhatsApp opened 2 min after PowerPoint closed.
        <end_of_turn>
        <start_of_turn>model
    """.trimIndent() + "\n"

    suspend fun run(context: Context, backend: Backend): Result = withContext(Dispatchers.Default) {
        val model = LlmModel.find(context)
            ?: return@withContext Result(backend, emptyList(), "no model in ${LlmModel.dir(context)}")
        val runs = mutableListOf<Run>()
        var error: String? = null
        for (i in 1..RUNS) {
            val r = runCatching { once(context, model, backend) }
            r.onSuccess { runs += it; Log.i(TAG, "${backend.name} run $i: $it") }
            r.onFailure {
                error = "run $i: ${it.javaClass.simpleName}: ${it.message}"
                Log.e(TAG, "${backend.name} run $i failed", it)
            }
            if (r.isFailure) break
        }
        Result(backend, runs, error).also { log(context, model, it) }
    }

    private fun once(context: Context, model: File, backend: Backend): Run {
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(model.absolutePath)
            .setMaxTokens(512)
            .setPreferredBackend(if (backend == Backend.GPU) LlmInference.Backend.GPU else LlmInference.Backend.CPU)
            .build()
        val t0 = System.nanoTime()
        val llm = LlmInference.createFromOptions(context, options)
        try {
            val t1 = System.nanoTime()
            val text = llm.generateResponse(PROMPT)
            val t2 = System.nanoTime()
            val tokens = runCatching { llm.sizeInTokens(text) }.getOrDefault(text.length / 4)
            return Run(
                loadMs = (t1 - t0) / 1_000_000,
                genMs = (t2 - t1) / 1_000_000,
                outTokens = tokens,
                pssMb = (Debug.getPss() / 1024).toInt(),
                text = text,
            )
        } finally {
            llm.close()
        }
    }

    private fun log(context: Context, model: File, result: Result) {
        runCatching {
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            File(LlmModel.dir(context), "smoke.log").appendText(
                "[$stamp] ${model.name} (${model.length() / 1_048_576} MB)\n${result.report()}\n\n",
            )
        }
    }
}

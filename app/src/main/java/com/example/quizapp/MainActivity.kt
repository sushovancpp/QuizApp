package com.example.quizapp

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {

    // ── UI refs ──────────────────────────────────────────────────────────────
    private lateinit var questionCounter: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var typeBadge: TextView
    private lateinit var coBadge: TextView
    private lateinit var kLevelBadge: TextView
    private lateinit var questionNumber: TextView
    private lateinit var questionText: TextView

    // MCQ option cards + labels
    private lateinit var mcqContainer: LinearLayout
    private lateinit var cardA: CardView
    private lateinit var cardB: CardView
    private lateinit var cardC: CardView
    private lateinit var cardD: CardView
    private lateinit var optionA: TextView
    private lateinit var optionB: TextView
    private lateinit var optionC: TextView
    private lateinit var optionD: TextView

    // Answer / AI cards
    private lateinit var answerCard: CardView
    private lateinit var answerText: TextView
    private lateinit var aiCard: CardView
    private lateinit var aiResponseText: TextView
    private lateinit var aiLoadingSpinner: ProgressBar

    // Buttons
    private lateinit var revealBtn: Button
    private lateinit var prevBtn: Button
    private lateinit var nextBtn: Button

    // ── State ─────────────────────────────────────────────────────────────────
    private val questions = mutableListOf<Question>()
    private var currentIndex = 0
    private var selectedOption: String? = null   // "A" / "B" / "C" / "D"

    // Coroutine scope tied to Activity lifecycle
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // ── Lifecycle ─────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        val rootView = findViewById<ScrollView>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        bindViews()
        loadJson()

        if (questions.isEmpty()) {
            Toast.makeText(this, "Error loading questions", Toast.LENGTH_LONG).show()
            return
        }

        renderQuestion()
        setupOptionClicks()

        revealBtn.setOnClickListener { revealAnswer() }

        prevBtn.setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                selectedOption = null
                renderQuestion()
            }
        }

        nextBtn.setOnClickListener {
            if (currentIndex < questions.size - 1) {
                currentIndex++
                selectedOption = null
                renderQuestion()
            } else {
                Toast.makeText(this, "You've reached the last question!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    // ── Bind all view references ──────────────────────────────────────────────
    private fun bindViews() {
        questionCounter   = findViewById(R.id.questionCounter)
        progressBar       = findViewById(R.id.progressBar)
        typeBadge         = findViewById(R.id.typeBadge)
        coBadge           = findViewById(R.id.coBadge)
        kLevelBadge       = findViewById(R.id.kLevelBadge)
        questionNumber    = findViewById(R.id.questionNumber)
        questionText      = findViewById(R.id.questionText)

        mcqContainer      = findViewById(R.id.mcqContainer)
        cardA             = findViewById(R.id.cardA)
        cardB             = findViewById(R.id.cardB)
        cardC             = findViewById(R.id.cardD)   // note: corrected below
        cardC             = findViewById(R.id.cardC)
        cardD             = findViewById(R.id.cardD)
        optionA           = findViewById(R.id.optionA)
        optionB           = findViewById(R.id.optionB)
        optionC           = findViewById(R.id.optionC)
        optionD           = findViewById(R.id.optionD)

        answerCard        = findViewById(R.id.answerCard)
        answerText        = findViewById(R.id.answerText)
        aiCard            = findViewById(R.id.aiCard)
        aiResponseText    = findViewById(R.id.aiResponseText)
        aiLoadingSpinner  = findViewById(R.id.aiLoadingSpinner)

        revealBtn         = findViewById(R.id.revealBtn)
        prevBtn           = findViewById(R.id.prevBtn)
        nextBtn           = findViewById(R.id.nextBtn)
    }

    // ── Render current question ───────────────────────────────────────────────
    private fun renderQuestion() {
        val q = questions[currentIndex]

        // Header
        questionCounter.text = "${currentIndex + 1} / ${questions.size}"
        val progress = ((currentIndex + 1).toFloat() / questions.size * 100).toInt()
        progressBar.progress = progress

        // Badges
        typeBadge.text = if (q.isMCQ) "MCQ" else "LONG"
        coBadge.text   = q.co
        kLevelBadge.text = q.k_level

        // Question
        questionNumber.text = "Q.${q.q_no}"
        questionText.text   = q.question

        // Reset answer/AI panels
        answerCard.visibility = View.GONE
        aiCard.visibility     = View.GONE
        aiResponseText.text   = ""

        if (q.isMCQ) {
            mcqContainer.visibility = View.VISIBLE
            optionA.text = q.options["A"] ?: ""
            optionB.text = q.options["B"] ?: ""
            optionC.text = q.options["C"] ?: ""
            optionD.text = q.options["D"] ?: ""
            resetOptionStyles()
        } else {
            mcqContainer.visibility = View.GONE
        }
    }

    // ── MCQ tap handling ──────────────────────────────────────────────────────
    private fun setupOptionClicks() {
        listOf(cardA to "A", cardB to "B", cardC to "C", cardD to "D").forEach { (card, letter) ->
            card.setOnClickListener {
                if (!questions[currentIndex].isMCQ) return@setOnClickListener
                selectedOption = letter
                highlightSelected(letter)
            }
        }
    }

    private fun resetOptionStyles() {
        val defaultColor = 0xFF1A1D2E.toInt()
        listOf(cardA, cardB, cardC, cardD).forEach { it.setCardBackgroundColor(defaultColor) }
    }

    private fun highlightSelected(letter: String) {
        resetOptionStyles()
        val selectedColor = 0xFF252847.toInt()
        when (letter) {
            "A" -> cardA.setCardBackgroundColor(selectedColor)
            "B" -> cardB.setCardBackgroundColor(selectedColor)
            "C" -> cardC.setCardBackgroundColor(selectedColor)
            "D" -> cardD.setCardBackgroundColor(selectedColor)
        }
    }

    // ── Reveal Answer ─────────────────────────────────────────────────────────
    private fun revealAnswer() {
        val q = questions[currentIndex]
        answerCard.visibility = View.VISIBLE

        if (q.isMCQ) {
            val correctLetter = q.answer.trim().uppercase()
            val correctText   = q.options[correctLetter] ?: ""
            answerText.text   = "Correct Answer: $correctLetter — $correctText"

            // Highlight correct option green, wrong red if selected
            resetOptionStyles()
            val greenCard = when (correctLetter) { "A" -> cardA; "B" -> cardB; "C" -> cardC; else -> cardD }
            greenCard.setCardBackgroundColor(0xFF0D2B1F.toInt())

            if (selectedOption != null && selectedOption != correctLetter) {
                val wrongCard = when (selectedOption) { "A" -> cardA; "B" -> cardB; "C" -> cardC; else -> cardD }
                wrongCard.setCardBackgroundColor(0xFF2B0D0D.toInt())
            }
        } else {
            // Long question — format numbered list nicely
            val formatted = q.answer
                .split(". ")
                .mapIndexed { i, part ->
                    val clean = part.trim().trimEnd('.')
                    if (clean.isNotEmpty()) "${i + 1}. $clean" else null
                }
                .filterNotNull()
                .joinToString("\n\n")
            answerText.text = formatted.ifEmpty { q.answer }
        }
    }


    private fun buildAiPrompt(q: Question): String {
        return if (q.isMCQ) {
            """
You are a VLSI expert tutor. Explain the following MCQ question clearly and concisely.

Question: ${q.question}

Options:
A. ${q.options["A"]}
B. ${q.options["B"]}
C. ${q.options["C"]}
D. ${q.options["D"]}

Correct Answer: ${q.answer}

Please explain:
1. Why the correct answer is right
2. Why the other options are wrong (briefly)
Keep your explanation under 200 words and student-friendly.
            """.trimIndent()
        } else {
            """
You are a VLSI expert tutor. The student is studying this topic:

Question: ${q.question}

Please provide a clear, well-structured explanation in 150–250 words. Use simple language suitable for an engineering student.
            """.trimIndent()
        }
    }

    private fun callClaudeApi(prompt: String): String {
        val apiKey = "YOUR_ANTHROPIC_API_KEY"   // ← Replace with your key
        val url    = URL("https://api.anthropic.com/v1/messages")

        val connection = url.openConnection() as HttpURLConnection
        connection.apply {
            requestMethod     = "POST"
            connectTimeout    = 15_000
            readTimeout       = 30_000
            doOutput          = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-api-key", apiKey)
            setRequestProperty("anthropic-version", "2023-06-01")
        }

        val body = JSONObject().apply {
            put("model", "claude-sonnet-4-20250514")
            put("max_tokens", 512)
            put("messages", JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                }
            ))
        }

        OutputStreamWriter(connection.outputStream).use { it.write(body.toString()) }

        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val rawResponse = stream.bufferedReader().use { it.readText() }

        if (responseCode !in 200..299) {
            throw Exception("API error $responseCode: $rawResponse")
        }

        val json = JSONObject(rawResponse)
        return json
            .getJSONArray("content")
            .getJSONObject(0)
            .getString("text")
            .trim()
    }

    // ── Load JSON ─────────────────────────────────────────────────────────────
    private fun loadJson() {
        try {
            val json = assets.open("questions.json").bufferedReader().use { it.readText() }
            val arr  = JSONArray(json)

            for (i in 0 until arr.length()) {
                val obj  = arr.getJSONObject(i)
                val opts = obj.optJSONObject("options") ?: JSONObject()

                questions.add(
                    Question(
                        q_no    = obj.optString("q_no", ""),
                        question = obj.optString("question", ""),
                        type    = obj.optString("type", "MCQ"),
                        co      = obj.optString("co", ""),
                        k_level  = obj.optString("k_level", ""),
                        options = mapOf(
                            "A" to opts.optString("A", ""),
                            "B" to opts.optString("B", ""),
                            "C" to opts.optString("C", ""),
                            "D" to opts.optString("D", "")
                        ),
                        answer = obj.optString("answer", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
package com.example.quizapp

data class Question(
    val q_no: String,
    val question: String,
    val type: String,          // "MCQ" or "Long  (Text)"
    val co: String,
    val options: Map<String, String>,   // empty map for Long questions
    val answer: String,
    val k_level: String
) {
    val isMCQ: Boolean get() = type.trim().uppercase() == "MCQ"
}
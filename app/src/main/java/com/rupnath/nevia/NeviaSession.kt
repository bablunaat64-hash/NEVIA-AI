package com.rupnath.nevia

import java.util.UUID

enum class NeviaMode { AUTO, STEP }

enum class NeviaStatus { IDLE, RUNNING, WAITING_FOR_USER, PAUSED_CONFIRM, STUCK }

// Agent की याददाश्त: क्या काम चल रहा है और अब तक क्या हुआ
// सिर्फ़ main thread से बुलाएँ
object NeviaSession {
    private const val KEEP = 6
    private const val SAME_LIMIT = 3

    var sessionId: String = ""
        private set
    var mode: NeviaMode = NeviaMode.STEP
        private set
    var status: NeviaStatus = NeviaStatus.IDLE
        private set
    var goal: String = ""
        private set
    var lastActivePackage: String = ""
        private set

    private val history = ArrayDeque<String>()
    private var lastSignature = 0
    private var sameCount = 0

    fun history(): List<String> = history.toList()

    // नया काम। STEP में पिछली बातें याद रहती हैं, ताकि अगला आदेश वहीं से चले
    fun start(newGoal: String, newMode: NeviaMode) {
        val continuing = newMode == NeviaMode.STEP && mode == NeviaMode.STEP &&
            status == NeviaStatus.WAITING_FOR_USER
        if (!continuing) {
            sessionId = UUID.randomUUID().toString()
            history.clear()
        }
        goal = newGoal.trim().take(500)
        mode = newMode
        status = NeviaStatus.RUNNING
        lastSignature = 0
        sameCount = 0
        remember(NeviaAccessibilityService.lastActivePackage)
    }

    // NEVIA ख़ुद सामने आए तो पिछली app का नाम नहीं मिटता
    fun remember(packageName: String) {
        if (packageName.isNotBlank() && packageName != "com.rupnath.nevia") {
            lastActivePackage = packageName
        }
    }

    fun addStep(step: String) {
        history.addLast(step.take(200))
        while (history.size > KEEP) history.removeFirst()
    }

    // लगातार 3 बार वही screen दिखे तो true: अटक गए
    fun isStuck(signature: Int): Boolean {
        sameCount = if (signature == lastSignature) sameCount + 1 else 1
        lastSignature = signature
        if (sameCount >= SAME_LIMIT) status = NeviaStatus.STUCK
        return sameCount >= SAME_LIMIT
    }

    fun waitForUser() {
        status = NeviaStatus.WAITING_FOR_USER
    }

    fun waitForConfirm() {
        status = NeviaStatus.PAUSED_CONFIRM
    }

    fun resume() {
        status = NeviaStatus.RUNNING
        sameCount = 0
    }

    // Stop button: सब रोक दो
    fun stop() {
        status = NeviaStatus.IDLE
        goal = ""
        history.clear()
        sameCount = 0
    }
}

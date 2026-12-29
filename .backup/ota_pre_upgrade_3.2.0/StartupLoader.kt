package com.example.game.loading

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Real, device-speed-aware startup loading pipeline (0% -> 100%).
 * Every percentage point corresponds to an actual initialization step completing —
 * NO artificial sleep timers and NO fake 100% on failure.
 */
data class StartupStepSpec(
    val id: String,
    val weight: Int,
    val messageAr: String,
    val messageEn: String,
    val critical: Boolean = true
)

data class StartupProgressState(
    val percent: Int = 0,
    val currentStepId: String = "",
    val messageAr: String = "جارٍ تشغيل Zombie Survival 3D...",
    val messageEn: String = "Starting Zombie Survival 3D...",
    val completed: Boolean = false,
    val failed: Boolean = false,
    val errorReasonAr: String? = null,
    val errorReasonEn: String? = null,
    val usedSmartCache: Boolean = false,
    val elapsedMs: Long = 0L
)

object StartupLoader {
    val steps: List<StartupStepSpec> = listOf(
        StartupStepSpec("init_core", 10, "جارٍ تشغيل Zombie Survival 3D...", "Starting Zombie Survival 3D..."),
        StartupStepSpec("load_save", 12, "جارٍ تحميل ملفات اللعبة...", "Loading game save & settings..."),
        StartupStepSpec("verify_cache", 10, "جارٍ التحقق من ملفات اللعبة...", "Verifying local cache integrity..."),
        StartupStepSpec("load_campaign", 16, "جارٍ تجهيز الخرائط والمراحل...", "Preparing 8 chapters & 400 stages..."),
        StartupStepSpec("load_world", 12, "جارٍ تجهيز عالم اللعبة...", "Preparing 400 environments & biomes..."),
        StartupStepSpec("load_weapons", 10, "جارٍ تحميل الأسلحة...", "Loading weapon & gear arsenal..."),
        StartupStepSpec("load_zombies", 12, "جارٍ تجهيز الزومبي...", "Preparing 350 zombie variants..."),
        StartupStepSpec("load_characters", 8, "جارٍ تحميل الشخصيات...", "Loading characters & visuals..."),
        StartupStepSpec("check_updates", 5, "جارٍ التحقق من التحديثات...", "Checking for updates...", critical = false),
        StartupStepSpec("finalize", 5, "جارٍ تجهيز اللعبة للدخول...", "Finalizing game readiness...")
    )

    suspend fun runPipeline(
        executors: Map<String, suspend () -> Boolean>,
        cacheAlreadyValid: Boolean = false,
        onState: (StartupProgressState) -> Unit
    ): StartupProgressState = withContext(Dispatchers.Default) {
        val totalWeight = steps.sumOf { it.weight }.coerceAtLeast(1)
        val startedMs = System.currentTimeMillis()
        var doneWeight = 0

        for (step in steps) {
            val pctStart = ((doneWeight * 100) / totalWeight).coerceIn(0, 99)
            onState(
                StartupProgressState(
                    percent = pctStart,
                    currentStepId = step.id,
                    messageAr = step.messageAr,
                    messageEn = step.messageEn,
                    completed = false,
                    failed = false,
                    usedSmartCache = cacheAlreadyValid,
                    elapsedMs = System.currentTimeMillis() - startedMs
                )
            )

            val task = executors[step.id]
            val ok = try {
                if (task != null) task() else true
            } catch (e: Exception) {
                if (step.critical) {
                    val failState = StartupProgressState(
                        percent = pctStart, // NEVER advance to 100% on failure!
                        currentStepId = step.id,
                        messageAr = "تعذر إكمال التحميل: ${step.messageAr}",
                        messageEn = "Failed during: ${step.messageEn}",
                        completed = false,
                        failed = true,
                        errorReasonAr = e.localizedMessage ?: "خطأ في تحميل ملفات أساسية — تم الحفاظ على بياناتك.",
                        errorReasonEn = e.localizedMessage ?: "Core asset error — your player data is safe.",
                        usedSmartCache = cacheAlreadyValid,
                        elapsedMs = System.currentTimeMillis() - startedMs
                    )
                    onState(failState)
                    return@withContext failState
                }
                true
            }

            if (!ok && step.critical) {
                val failState = StartupProgressState(
                    percent = pctStart,
                    currentStepId = step.id,
                    messageAr = "فشل تحميل ملف أساسي (${step.id})",
                    messageEn = "Required step failed (${step.id})",
                    completed = false,
                    failed = true,
                    errorReasonAr = "تحقق من مساحة التخزين أو أعد المحاولة — لن يتم حذف بياناتك.",
                    errorReasonEn = "Check storage and retry — your player data will not be deleted.",
                    usedSmartCache = cacheAlreadyValid,
                    elapsedMs = System.currentTimeMillis() - startedMs
                )
                onState(failState)
                return@withContext failState
            }

            doneWeight += step.weight
        }

        val ready = StartupProgressState(
            percent = 100,
            currentStepId = "done",
            messageAr = "اللعبة جاهزة — جارٍ الدخول...",
            messageEn = "Ready — Entering game...",
            completed = true,
            failed = false,
            usedSmartCache = cacheAlreadyValid,
            elapsedMs = System.currentTimeMillis() - startedMs
        )
        onState(ready)
        ready
    }
}

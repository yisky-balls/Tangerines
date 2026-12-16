package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import java.util.Locale
import kotlin.math.roundToInt

enum class EvaluationTone {
    EXCELLENT,
    GOOD,
    FAIR,
    ALERT,
    EMPTY
}

data class DayInsight(
    val text: String,
    val tone: EvaluationTone
)

data class MacroDistribution(
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double,
    val proteinKcal: Double,
    val carbsKcal: Double,
    val fatKcal: Double,
    val proteinPct: Float,
    val carbsPct: Float,
    val fatPct: Float
)

data class DayEvaluation(
    val dateIso: String,
    val totalKcal: Double,
    val itemCount: Int,
    val distribution: MacroDistribution,
    val score: Int,
    val grade: String,
    val headline: String,
    val tone: EvaluationTone,
    val insights: List<DayInsight>
)

object DayEvaluationEngine {

    fun evaluate(
        dateIso: String,
        day: DailySummaryPointRow?,
        settings: AppSettings,
        latestWeightKg: Double?
    ): DayEvaluation {
        if (day == null || (day.kcal <= 0.0 && day.itemCount == 0)) {
            return DayEvaluation(
                dateIso = dateIso,
                totalKcal = 0.0,
                itemCount = 0,
                distribution = MacroDistribution(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0f, 0f, 0f),
                score = 0,
                grade = "VUOTA",
                headline = "Nessun pasto registrato",
                tone = EvaluationTone.EMPTY,
                insights = listOf(
                    DayInsight(
                        text = "Registra almeno un pasto per vedere la ripartizione macro e la valutazione.",
                        tone = EvaluationTone.EMPTY
                    )
                )
            )
        }

        val pKcal = (day.protein * 4.0).coerceAtLeast(0.0)
        val cKcal = (day.carbs * 4.0).coerceAtLeast(0.0)
        val fKcal = (day.fat * 9.0).coerceAtLeast(0.0)
        val macroSum = (pKcal + cKcal + fKcal).coerceAtLeast(1.0)

        val pPct = (pKcal / macroSum).toFloat()
        val cPct = (cKcal / macroSum).toFloat()
        val fPct = (fKcal / macroSum).toFloat()

        val distribution = MacroDistribution(
            proteinGrams = day.protein,
            carbsGrams = day.carbs,
            fatGrams = day.fat,
            proteinKcal = pKcal,
            carbsKcal = cKcal,
            fatKcal = fKcal,
            proteinPct = pPct,
            carbsPct = cPct,
            fatPct = fPct
        )

        var score = 100
        val insights = mutableListOf<DayInsight>()
        val isBulk = settings.weightGoalMode == WeightGoalMode.BULK

        // 1. Valutazione Calorie tarata su obiettivo Bulk vs Cut
        val targetKcal = settings.targetKcal?.takeIf { it > 0 }
        if (targetKcal != null) {
            val delta = day.kcal - targetKcal
            val signedPct = delta / targetKcal.toDouble()
            val pctOfTarget = ((day.kcal / targetKcal) * 100).roundToInt()
            val deltaSign = if (delta >= 0) "+${delta.roundToInt()}" else "${delta.roundToInt()}"

            if (isBulk) {
                when {
                    signedPct in -0.05..0.12 -> {
                        insights += DayInsight(
                            text = "Calorie ideali per il bulk ($deltaSign kcal · $pctOfTarget%).",
                            tone = EvaluationTone.EXCELLENT
                        )
                    }
                    signedPct in 0.12..0.24 -> {
                        score -= 6
                        insights += DayInsight(
                            text = "Surplus generoso in bulk ($deltaSign kcal rispetto a $targetKcal).",
                            tone = EvaluationTone.GOOD
                        )
                    }
                    signedPct > 0.24 -> {
                        score -= 16
                        insights += DayInsight(
                            text = "Surplus molto alto ($deltaSign kcal rispetto al target di $targetKcal).",
                            tone = EvaluationTone.FAIR
                        )
                    }
                    signedPct >= -0.14 -> {
                        score -= 14
                        insights += DayInsight(
                            text = "Leggermente sotto target per il bulk ($deltaSign kcal rispetto a $targetKcal).",
                            tone = EvaluationTone.FAIR
                        )
                    }
                    else -> {
                        score -= 28
                        insights += DayInsight(
                            text = "Deficit calorico in fase Bulk ($deltaSign kcal rispetto al target di $targetKcal).",
                            tone = EvaluationTone.ALERT
                        )
                    }
                }
            } else {
                when {
                    signedPct in -0.12..0.05 -> {
                        insights += DayInsight(
                            text = "Calorie centrate per il cut ($deltaSign kcal · $pctOfTarget%).",
                            tone = EvaluationTone.EXCELLENT
                        )
                    }
                    signedPct in -0.22..-0.12 -> {
                        score -= 8
                        insights += DayInsight(
                            text = "Deficit accentuato ($deltaSign kcal rispetto a $targetKcal).",
                            tone = EvaluationTone.GOOD
                        )
                    }
                    signedPct < -0.22 -> {
                        score -= 22
                        insights += DayInsight(
                            text = "Deficit troppo spinto ($deltaSign kcal rispetto al target di $targetKcal).",
                            tone = EvaluationTone.ALERT
                        )
                    }
                    signedPct <= 0.14 -> {
                        score -= 14
                        insights += DayInsight(
                            text = "Leggero surplus in fase Cut ($deltaSign kcal rispetto a $targetKcal).",
                            tone = EvaluationTone.FAIR
                        )
                    }
                    else -> {
                        score -= 28
                        insights += DayInsight(
                            text = "Surplus calorico elevato in Cut ($deltaSign kcal rispetto al target di $targetKcal).",
                            tone = EvaluationTone.ALERT
                        )
                    }
                }
            }
        } else {
            when {
                day.kcal < 1300.0 -> {
                    score -= 22
                    insights += DayInsight(
                        text = "Apporto calorico molto basso (${day.kcal.roundToInt()} kcal): giornata probabilmente incompleta.",
                        tone = EvaluationTone.ALERT
                    )
                }
                day.kcal > 3800.0 -> {
                    score -= 14
                    insights += DayInsight(
                        text = "Apporto calorico molto alto (${day.kcal.roundToInt()} kcal): imposta un target nelle Impostazioni per tararlo.",
                        tone = EvaluationTone.FAIR
                    )
                }
                else -> {
                    insights += DayInsight(
                        text = "Apporto calorico registrato (${day.kcal.roundToInt()} kcal). Imposta un target nelle Impostazioni per un punteggio su misura.",
                        tone = EvaluationTone.GOOD
                    )
                }
            }
        }

        // 2. Valutazione Proteine (target dedicato -> oppure g/kg dal peso reale -> oppure % kcal)
        val targetProt = settings.targetProtein?.takeIf { it > 0 }
        if (targetProt != null) {
            val ratio = day.protein / targetProt.toDouble()
            when {
                ratio >= 0.90 -> {
                    insights += DayInsight(
                        text = "Quota proteica raggiunta (${day.protein.roundToInt()}g / ${targetProt}g).",
                        tone = EvaluationTone.EXCELLENT
                    )
                }
                ratio >= 0.72 -> {
                    score -= 12
                    insights += DayInsight(
                        text = "Proteine leggermente sotto target (${day.protein.roundToInt()}g / ${targetProt}g).",
                        tone = EvaluationTone.FAIR
                    )
                }
                else -> {
                    score -= 24
                    insights += DayInsight(
                        text = "Proteine basse rispetto al target (${day.protein.roundToInt()}g / ${targetProt}g).",
                        tone = EvaluationTone.ALERT
                    )
                }
            }
        } else if (latestWeightKg != null && latestWeightKg > 30.0) {
            val gPerKg = day.protein / latestWeightKg
            val gPerKgStr = String.format(Locale.ITALIAN, "%.1f", gPerKg)
            when {
                gPerKg >= 1.6 -> {
                    insights += DayInsight(
                        text = "Ottima quota proteica (${day.protein.roundToInt()}g · $gPerKgStr g/kg).",
                        tone = EvaluationTone.EXCELLENT
                    )
                }
                gPerKg >= 1.2 -> {
                    score -= 8
                    insights += DayInsight(
                        text = "Proteine discrete (${day.protein.roundToInt()}g · $gPerKgStr g/kg).",
                        tone = EvaluationTone.GOOD
                    )
                }
                else -> {
                    score -= 22
                    insights += DayInsight(
                        text = "Proteine sotto la fascia ideale (${day.protein.roundToInt()}g · $gPerKgStr g/kg).",
                        tone = EvaluationTone.ALERT
                    )
                }
            }
        } else {
            val pPercentInt = (pPct * 100f).roundToInt()
            if (pPct >= 0.22f) {
                insights += DayInsight("Buona densità proteica ($pPercentInt% delle kcal).", EvaluationTone.EXCELLENT)
            } else {
                score -= 16
                insights += DayInsight("Densità proteica migliorabile ($pPercentInt% delle kcal).", EvaluationTone.FAIR)
            }
        }

        // 3. Valutazione Grassi & Bilanciamento Macro
        val fatPctInt = (fPct * 100f).roundToInt()
        val carbsPctInt = (cPct * 100f).roundToInt()
        when {
            fPct in 0.16f..0.33f -> {
                insights += DayInsight(
                    text = "Bilanciamento C/G equilibrato (Carbo $carbsPctInt% · Grassi $fatPctInt%).",
                    tone = EvaluationTone.EXCELLENT
                )
            }
            fPct > 0.38f -> {
                score -= 16
                insights += DayInsight(
                    text = "Quota grassi alta ($fatPctInt% delle kcal · ${day.fat.roundToInt()}g).",
                    tone = EvaluationTone.ALERT
                )
            }
            fPct > 0.33f -> {
                score -= 8
                insights += DayInsight(
                    text = "Grassi leggermente alti ($fatPctInt% delle kcal · ${day.fat.roundToInt()}g).",
                    tone = EvaluationTone.FAIR
                )
            }
            else -> {
                score -= 8
                insights += DayInsight(
                    text = "Grassi piuttosto bassi ($fatPctInt% delle kcal · ${day.fat.roundToInt()}g).",
                    tone = EvaluationTone.FAIR
                )
            }
        }

        val finalScore = score.coerceIn(0, 100)
        val (grade, tone, headline) = when {
            finalScore >= 85 -> Triple("OTTIMA", EvaluationTone.EXCELLENT, "Giornata solida e ben bilanciata")
            finalScore >= 70 -> Triple("BUONA", EvaluationTone.GOOD, "Buon equilibrio complessivo")
            finalScore >= 50 -> Triple("DISCRETA", EvaluationTone.FAIR, "Qualche margine di miglioramento")
            else -> Triple("DA RIVEDERE", EvaluationTone.ALERT, "Valori distanti dall'equilibrio ideale")
        }

        return DayEvaluation(
            dateIso = dateIso,
            totalKcal = day.kcal,
            itemCount = day.itemCount,
            distribution = distribution,
            score = finalScore,
            grade = grade,
            headline = headline,
            tone = tone,
            insights = insights
        )
    }
}

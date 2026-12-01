package com.serviseyem.ui.dialogs

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.serviseyem.ui.MainViewModel
import com.serviseyem.utils.DateFormatter
import com.serviseyem.utils.HapticFeedbackHelper
import com.serviseyem.utils.VisualThemePalette
import java.util.Calendar

data class YemeniQuizQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val funFact: String
)

/**
 * 🏆 DailyChallengeManager
 * تحدي التراث والخدمات اليمني اليومي لكسب نقاط الولاء والحفاظ على سلسلة الالتزام اليومية.
 */
object DailyChallengeManager {
    private const val PREF_NAME = "yemen_service_prefs"
    private const val KEY_LAST_DONE_DATE = "daily_challenge_last_date"
    private const val KEY_STREAK = "daily_challenge_streak"

    private val bank = listOf(
        YemeniQuizQuestion(
            id = "q_bab",
            question = "أي معلم تاريخي شهير يُعد البوابة الرئيسية لصنعاء القديمة؟",
            options = listOf("باب اليمن", "باب البحر", "قلعة القاهرة"),
            correctIndex = 0,
            funFact = "باب اليمن هو أحد أقدم معالم صنعاء القديمة المدرجة في التراث العالمي."
        ),
        YemeniQuizQuestion(
            id = "q_shibam",
            question = "بماذا تشتهر مدينة شبام حضرموت عالمياً؟",
            options = listOf("أقدم ميناء نفطي", "أول ناطحات سحاب طينية في العالم", "أكبر بحيرة مالحة"),
            correctIndex = 1,
            funFact = "تُلقب شبام حضرموت بـ مانهاتن الصحراء لبيوتها الطينية الشاهقة."
        ),
        YemeniQuizQuestion(
            id = "q_socotra",
            question = "ما الشجرة النادرة التي تنفرد بها جزيرة سقطرى اليمنية؟",
            options = listOf("شجرة دم الأخوين", "شجرة الأرز", "شجرة البلوط"),
            correctIndex = 0,
            funFact = "شجرة دم الأخوين رمز بيئي فريد لا ينمو طبيعياً إلا في أرخبيل سقطرى."
        ),
        YemeniQuizQuestion(
            id = "q_taiz",
            question = "ما اسم القلعة الشهيرة التي تطل على مدينة تعز؟",
            options = listOf("قلعة صيرة", "قلعة القاهرة", "حصن الغويزي"),
            correctIndex = 1,
            funFact = "قلعة القاهرة تقع على سفح جبل صبر وتطل على تعز القديمة."
        ),
        YemeniQuizQuestion(
            id = "q_aden",
            question = "أي معلم تاريخي مائي شهير في عدن يجمع مياه الأمطار بين الجبال؟",
            options = listOf("صهاريج عدن", "سد مأرب", "نفق حدة"),
            correctIndex = 0,
            funFact = "صهاريج عدن من أبدع المعالم الهندسية القديمة لتصريف وحفظ المياه."
        ),
        YemeniQuizQuestion(
            id = "q_coffee",
            question = "ما المدينة اليمنية التاريخية التي ارتبط اسمها بأجود أنواع القهوة عالمياً؟",
            options = listOf("المكلا", "المخا", "سيئون"),
            correctIndex = 1,
            funFact = "ميناء المخا (Mocha) كان المنطلق التاريخي للقهوة العربية الأصيلة إلى العالم."
        )
    )

    fun todayKey(): String = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd")

    fun getTodayQuestion(): YemeniQuizQuestion {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        return bank[dayOfYear % bank.size]
    }

    fun isCompletedToday(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getString(KEY_LAST_DONE_DATE, "") == todayKey()
    }

    fun getCurrentStreak(context: Context): Int {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt(KEY_STREAK, 0)
    }

    fun recordCompletionLocal(context: Context): Int {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val today = todayKey()
        if (sp.getString(KEY_LAST_DONE_DATE, "") == today) {
            return getCurrentStreak(context)
        }
        val newStreak = sp.getInt(KEY_STREAK, 0) + 1
        val currentPts = sp.getInt("user_loyalty_points", 0)
        val newTotalPts = currentPts + 25
        sp.edit()
            .putString(KEY_LAST_DONE_DATE, today)
            .putInt(KEY_STREAK, newStreak)
            .putInt("user_loyalty_points", newTotalPts)
            .apply()
        return newStreak
    }

    fun recordCompletion(context: Context, viewModel: MainViewModel): Int {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val today = todayKey()
        if (sp.getString(KEY_LAST_DONE_DATE, "") == today) {
            return getCurrentStreak(context)
        }
        val newStreak = sp.getInt(KEY_STREAK, 0) + 1
        val currentPts = maxOf(viewModel.currentUserPoints.value, sp.getInt("user_loyalty_points", 0))
        val newTotalPts = currentPts + 25
        sp.edit()
            .putString(KEY_LAST_DONE_DATE, today)
            .putInt(KEY_STREAK, newStreak)
            .putInt("user_loyalty_points", newTotalPts)
            .apply()
        viewModel._currentUserPoints.value = newTotalPts
        return newStreak
    }
}

@Composable
fun DailyChallengeDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val question = remember { DailyChallengeManager.getTodayQuestion() }
    var alreadyDone by remember { mutableStateOf(DailyChallengeManager.isCompletedToday(context)) }
    var streak by remember { mutableIntStateOf(DailyChallengeManager.getCurrentStreak(context)) }
    var selectedOption by remember { mutableIntStateOf(-1) }
    var feedbackText by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.2.dp, themeColors.accent.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏆 التحدي التراثي اليومي", color = themeColors.accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = themeColors.accent.copy(alpha = 0.18f)
                    ) {
                        Text("🔥 $streak يوم", color = themeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }

                Text(
                    text = question.question,
                    color = themeColors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 20.sp
                )

                question.options.forEachIndexed { idx, opt ->
                    val isPicked = selectedOption == idx
                    Surface(
                        onClick = {
                            if (!alreadyDone) {
                                HapticFeedbackHelper.tick(context)
                                selectedOption = idx
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPicked) themeColors.accent.copy(alpha = 0.22f) else themeColors.background,
                        border = BorderStroke(1.dp, if (isPicked) themeColors.accent else themeColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = opt,
                            color = themeColors.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                feedbackText?.let { msg ->
                    Text(
                        text = msg,
                        color = Color(0xFF10B981),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (alreadyDone) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✅ أكملت تحدي اليوم بنجاح! (${question.funFact})",
                            color = Color(0xFF10B981),
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            if (selectedOption == -1) {
                                Toast.makeText(context, "اختر إجابة أولاً", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (selectedOption == question.correctIndex) {
                                HapticFeedbackHelper.success(context)
                                streak = DailyChallengeManager.recordCompletion(context, viewModel)
                                alreadyDone = true
                                feedbackText = "🎉 إجابة صحيحة! كسبت +25 نقطة ولاء (${question.funFact})"
                            } else {
                                HapticFeedbackHelper.warning(context)
                                Toast.makeText(context, "حاول مجدداً، يمكنك اختيار الإجابة الصحيحة!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("تأكيد الإجابة (+25 نقطة) 🎁", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("إغلاق", color = themeColors.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

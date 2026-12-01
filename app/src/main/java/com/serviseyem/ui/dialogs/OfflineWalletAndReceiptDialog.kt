package com.serviseyem.ui.dialogs

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.serviseyem.ui.MainViewModel
import com.serviseyem.utils.BookingExportHelper
import com.serviseyem.utils.HapticFeedbackHelper
import com.serviseyem.utils.OfflinePaymentVoucherManager
import com.serviseyem.utils.OfflineVoucher
import com.serviseyem.utils.QrCodeBox
import com.serviseyem.utils.VisualThemePalette
import kotlinx.coroutines.launch

/**
 * 💳 OfflineWalletAndReceiptDialog
 * نافذة المحفظة أوفلاين وسندات الدفع QR + PIN وإيصالات PDF الموثقة للمعاملات المالية.
 */
@Composable
fun OfflineWalletAndReceiptDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userId by viewModel.currentUserId.collectAsState()
    val userName by viewModel.currentUserName.collectAsState()
    val transactions by viewModel.walletManager.transactionsFlow.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=إصدار QR+PIN, 1=صرف سند, 2=إيصالات PDF
    var amountInput by remember { mutableStateOf("") }
    var currencyInput by remember { mutableStateOf("YER") }
    var pinInput by remember { mutableStateOf("") }
    var activeVoucher by remember { mutableStateOf<OfflineVoucher?>(null) }

    var verifyVoucherCode by remember { mutableStateOf("") }
    var verifyPin by remember { mutableStateOf("") }
    var localVouchers by remember { mutableStateOf(OfflinePaymentVoucherManager.getAllVouchers(context)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f),
            shape = RoundedCornerShape(22.dp),
            color = themeColors.surface,
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "💳 المحفظة الذكية وسندات QR أوفلاين",
                        color = themeColors.accent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TextButton(onClick = onDismiss) {
                        Text("إغلاق ✖", color = themeColors.textSecondary, fontSize = 12.sp)
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("إصدار QR" to 0, "تأكيد سند" to 1, "إيصالات PDF" to 2).forEach { (title, idx) ->
                        val active = selectedTab == idx
                        Surface(
                            onClick = {
                                HapticFeedbackHelper.tick(context)
                                selectedTab = idx
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) themeColors.accent else themeColors.background,
                            border = BorderStroke(1.dp, if (active) themeColors.accent else themeColors.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = title,
                                color = if (active) Color.Black else themeColors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            Text(
                                "أصدر سند دفع مشفّر (QR + PIN) يعمل حتى بدون إنترنت لتسليمه لمقدم الخدمة:",
                                color = themeColors.textSecondary,
                                fontSize = 11.5.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("YER", "SAR", "USD").forEach { cur ->
                                    FilterChip(
                                        selected = currencyInput == cur,
                                        onClick = { currencyInput = cur },
                                        label = { Text(cur, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("المبلغ ($currencyInput)", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { if (it.length <= 6) pinInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("رمز الأمان السري PIN (4 أرقام على الأقل)", fontSize = 12.sp) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val amt = amountInput.toDoubleOrNull() ?: 0.0
                                    val res = OfflinePaymentVoucherManager.createOfflineVoucher(
                                        context = context,
                                        senderId = userId.ifBlank { "guest" },
                                        senderName = userName,
                                        amount = amt,
                                        currency = currencyInput,
                                        pin = pinInput
                                    )
                                    res.onSuccess { voucher ->
                                        HapticFeedbackHelper.success(context)
                                        activeVoucher = voucher
                                        localVouchers = OfflinePaymentVoucherManager.getAllVouchers(context)
                                        amountInput = ""
                                        pinInput = ""
                                        Toast.makeText(context, "✅ تم إصدار سند QR أوفلاين بنجاح", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        HapticFeedbackHelper.error(context)
                                        Toast.makeText(context, err.message ?: "خطأ في البيانات", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("🔐 توليد سند QR أوفلاين", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                            }

                            activeVoucher?.let { v ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.background),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.6f))
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("سند #${v.voucherId}", color = Color(0xFF10B981), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        QrCodeBox(
                                            data = v.toCompactQrPayload(),
                                            modifier = Modifier.size(168.dp)
                                        )
                                        Text(
                                            "القيمة: ${v.amount.toLong()} ${v.currency} • التوقيع: ${v.signature.take(10)}",
                                            color = themeColors.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            Text(
                                "أدخل رقم السند ورمز الأمان PIN للتحقق الفوري بدون إنترنت ثم المزامنة:",
                                color = themeColors.textSecondary,
                                fontSize = 11.5.sp
                            )
                            OutlinedTextField(
                                value = verifyVoucherCode,
                                onValueChange = { verifyVoucherCode = it },
                                label = { Text("رقم السند (مثال: VP-XXXX)", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = verifyPin,
                                onValueChange = { if (it.length <= 6) verifyPin = it.filter { ch -> ch.isDigit() } },
                                label = { Text("رمز التحقق (PIN)", fontSize = 12.sp) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val res = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
                                        context, verifyVoucherCode, verifyPin
                                    )
                                    res.onSuccess { redeemed ->
                                        HapticFeedbackHelper.success(context)
                                        localVouchers = OfflinePaymentVoucherManager.getAllVouchers(context)
                                        Toast.makeText(
                                            context,
                                            "✅ تم التحقق وصرف السند محلياً: ${redeemed.amount.toLong()} ${redeemed.currency}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        scope.launch {
                                            val synced = OfflinePaymentVoucherManager.syncRedeemedVouchersToCloud(
                                                context,
                                                viewModel.walletManager,
                                                "wallet_${userId.ifBlank { "default" }}"
                                            )
                                            if (synced > 0) {
                                                localVouchers = OfflinePaymentVoucherManager.getAllVouchers(context)
                                                Toast.makeText(context, "☁️ تمت مزامنة $synced سند مع المحفظة السحابية", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }.onFailure { err ->
                                        HapticFeedbackHelper.error(context)
                                        Toast.makeText(context, "❌ ${err.message}", Toast.LENGTH_LONG).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("✓ تحقق واعتمد السند", color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            if (localVouchers.isNotEmpty()) {
                                HorizontalDivider(color = themeColors.border)
                                Text("السندات المحفوظة (${localVouchers.size}):", color = themeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                localVouchers.take(10).forEach { item ->
                                    Surface(
                                        color = themeColors.background,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, themeColors.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(item.voucherId, color = themeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                Text("${item.amount.toLong()} ${item.currency} • ${item.status}", color = themeColors.textSecondary, fontSize = 11.sp)
                                            }
                                            TextButton(onClick = { verifyVoucherCode = item.voucherId }) {
                                                Text("تحديد", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            Text(
                                "إيصالات المعاملات المالية مع ختم QR الرسمي بصيغة PDF:",
                                color = themeColors.textSecondary,
                                fontSize = 11.5.sp
                            )
                            if (transactions.isEmpty()) {
                                Surface(
                                    color = themeColors.background,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "لا توجد معاملات محفظة مسجلة حالياً.",
                                        color = themeColors.textSecondary,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            } else {
                                transactions.take(20).forEach { tx ->
                                    Surface(
                                        color = themeColors.background,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, themeColors.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(tx.note.ifBlank { tx.type }, color = themeColors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                                Text("${tx.formattedAmount} • ${tx.status}", color = Color(0xFF10B981), fontSize = 11.sp)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    HapticFeedbackHelper.success(context)
                                                    BookingExportHelper.shareWalletTransactionReceipt(context, tx)
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("🧾 PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.serviseyem.roadmap

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.data.BookingEntity
import com.serviseyem.data.models.Transaction
import com.serviseyem.data.models.TransactionStatus
import com.serviseyem.data.models.TransactionType
import com.serviseyem.ui.components.isDiamondCrownTier
import com.serviseyem.ui.dialogs.DailyChallengeManager
import com.serviseyem.utils.BookingExportHelper
import com.serviseyem.utils.OfflinePaymentVoucherManager
import com.serviseyem.utils.BuiltInThemeRegistry
import com.serviseyem.utils.QrMatrixEncoder
import com.serviseyem.utils.resolveThemePalette
import com.serviseyem.widget.YemenServicesWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoadmapFeaturesTest {

    @Test
    fun `qr matrix encoder generates valid square matrices for invoice and offline voucher payloads`() {
        val invoiceMatrix = QrMatrixEncoder.encode("YS|INV|BK-1001|15000|YER|APPROVED")
        assertTrue(invoiceMatrix.size in 21..37)
        assertEquals(invoiceMatrix.size, invoiceMatrix[0].size)

        // Top-left 7x7 finder pattern must have dark outer border & dark 3x3 center
        assertTrue(invoiceMatrix[0][0])
        assertTrue(invoiceMatrix[0][6])
        assertTrue(invoiceMatrix[6][0])
        assertTrue(invoiceMatrix[3][3])
        assertFalse(invoiceMatrix[1][1])

        val voucherMatrix = QrMatrixEncoder.encode("YS|VP|VP-AABBCCDD|25000|YER|SIG123456789")
        assertTrue(voucherMatrix.size in 21..37)
        assertEquals(voucherMatrix.size, voucherMatrix[0].size)
    }

    @Test
    fun `offline payment voucher verifies pin, rejects invalid pin, and prevents double redemption`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("yemen_offline_vouchers_enc", Context.MODE_PRIVATE).edit().clear().commit()

        val created = OfflinePaymentVoucherManager.createOfflineVoucher(
            context = context,
            senderId = "user_sanaa_01",
            senderName = "أحمد اليماني",
            amount = 25000.0,
            currency = "YER",
            pin = "4829"
        )
        assertTrue(created.isSuccess)
        val voucher = created.getOrThrow()
        assertTrue(voucher.toCompactQrPayload().startsWith("YS|VP|${voucher.voucherId}|"))

        // Wrong PIN fails
        val wrongPinResult = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
            context = context,
            voucherId = voucher.voucherId,
            enteredPin = "0000"
        )
        assertTrue(wrongPinResult.isFailure)

        // Correct PIN succeeds
        val redeemedResult = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
            context = context,
            voucherId = voucher.voucherId,
            enteredPin = "4829"
        )
        assertTrue(redeemedResult.isSuccess)
        assertEquals("REDEEMED_LOCAL", redeemedResult.getOrThrow().status)

        // Second redemption attempt must fail
        val doubleRedeem = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
            context = context,
            voucherId = voucher.voucherId,
            enteredPin = "4829"
        )
        assertTrue(doubleRedeem.isFailure)
    }

    @Test
    fun `daily challenge manager tracks daily completion and awards streak once per day`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val todayQuestion = DailyChallengeManager.getTodayQuestion()
        assertTrue(todayQuestion.options.size >= 3)
        assertTrue(todayQuestion.correctIndex in todayQuestion.options.indices)
        assertFalse(DailyChallengeManager.isCompletedToday(context))

        val streakAfterFirst = DailyChallengeManager.recordCompletionLocal(context)
        assertEquals(1, streakAfterFirst)
        assertTrue(DailyChallengeManager.isCompletedToday(context))
        assertEquals(25, prefs.getInt("user_loyalty_points", 0))

        // Repeating on the same day must not double-count streak or points
        val streakSecondCall = DailyChallengeManager.recordCompletionLocal(context)
        assertEquals(1, streakSecondCall)
        assertEquals(25, prefs.getInt("user_loyalty_points", 0))
    }

    @Test
    fun `resolveThemePalette supports built-in themes and EMERALD_YEMEN default`() {
        val defaultSettings = AdminSettingsEntity() // defaults to EMERALD_YEMEN
        val defaultPalette = resolveThemePalette(defaultSettings)
        assertEquals("EMERALD_YEMEN", defaultPalette.activeId)
        assertEquals(Color(0xFF10B981), defaultPalette.primary)
        assertEquals(Color(0xFF061812), defaultPalette.background)
        assertTrue(defaultPalette.isDark)

        val royalBlue = resolveThemePalette(defaultSettings, "royal_blue")
        assertEquals("royal_blue", royalBlue.activeId)
        assertEquals(Color(0xFF3A6BFF), royalBlue.primary)
        assertEquals(Color(0xFF090E21), royalBlue.background)
        assertTrue(royalBlue.isDark)

        val goldBlack = resolveThemePalette(defaultSettings, "gold_black")
        assertEquals("gold_black", goldBlack.activeId)
        assertEquals(Color(0xFFE8B84B), goldBlack.primary)
        assertEquals(Color(0xFF0A0B0F), goldBlack.background)
        assertEquals(Color(0xFFFFFBEB), goldBlack.textPrimary)
        assertTrue(goldBlack.isDark)

        val emerald = resolveThemePalette(defaultSettings, "emerald")
        assertEquals("EMERALD_YEMEN", emerald.activeId)
        assertEquals(Color(0xFF10B981), emerald.primary)

        val purple = resolveThemePalette(defaultSettings, "royal_purple")
        assertEquals("royal_purple", purple.activeId)
        assertEquals(Color(0xFF9333EA), purple.primary)

        val ocean = resolveThemePalette(defaultSettings, "ocean")
        assertEquals("ocean", ocean.activeId)
        assertEquals(Color(0xFF0EA5E9), ocean.primary)

        val rose = resolveThemePalette(defaultSettings, "rose_gold")
        assertEquals("rose_gold", rose.activeId)
        assertEquals(Color(0xFFF43F5E), rose.primary)

        val legacyEmerald = resolveThemePalette(defaultSettings, "EMERALD_YEMEN")
        assertEquals("EMERALD_YEMEN", legacyEmerald.activeId)
        assertEquals(Color(0xFF061812), legacyEmerald.background)
        assertTrue(legacyEmerald.isDark)

        val amoled = resolveThemePalette(defaultSettings, "AMOLED_BLACK")
        assertEquals("AMOLED_BLACK", amoled.activeId)
        assertEquals(Color(0xFF000000), amoled.background)

        // Force Admin Theme test
        val forcedSettings = AdminSettingsEntity(activeThemeId = "gold_black", forceAdminTheme = true)
        val forcedResult = resolveThemePalette(forcedSettings, "royal_blue")
        assertEquals("gold_black", forcedResult.activeId) // User override overridden by forceAdminTheme

        // New 5 themes added from user screenshots (preserving all previous themes)
        assertEquals(17, BuiltInThemeRegistry.size)

        val mintBreeze = resolveThemePalette(defaultSettings, "mint_breeze")
        assertEquals("mint_breeze", mintBreeze.activeId)
        assertFalse(mintBreeze.isDark)
        assertEquals(Color(0xFF0F3D3E), mintBreeze.textPrimary)

        val sageOlive = resolveThemePalette(defaultSettings, "sage_olive")
        assertEquals("sage_olive", sageOlive.activeId)
        assertFalse(sageOlive.isDark)
        assertEquals(Color(0xFF1C3620), sageOlive.textPrimary)

        val royalNavyGold = resolveThemePalette(defaultSettings, "royal_navy_gold")
        assertEquals("royal_navy_gold", royalNavyGold.activeId)
        assertTrue(royalNavyGold.isDark)
        assertEquals(Color(0xFF101633), royalNavyGold.background)

        val petrolCyan = resolveThemePalette(defaultSettings, "petrol_cyan")
        assertEquals("petrol_cyan", petrolCyan.activeId)
        assertTrue(petrolCyan.isDark)
        assertEquals(Color(0xFF051C2C), petrolCyan.background)

        val emeraldPeacock = resolveThemePalette(defaultSettings, "emerald_peacock")
        assertEquals("emerald_peacock", emeraldPeacock.activeId)
        assertTrue(emeraldPeacock.isDark)
        assertEquals(Color(0xFF041820), emeraldPeacock.background)
    }

    @Test
    fun `booking and wallet pdf exporters generate non-empty pdf documents`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val booking = BookingEntity(
            id = "bk_test_001",
            bookingCode = "BK-2026-01",
            serviceName = "صيانة ألواح طاقة شمسية",
            customerName = "محمد الصنعاني",
            customerPhone = "777000111",
            providerName = "مؤسسة مأرب للطاقة",
            userCity = "صنعاء",
            date = "2026-11-28",
            time = "10:00 AM",
            totalAmount = 18000.0,
            status = "APPROVED",
            pinCode = "9152"
        )
        val bookingPdfResult = BookingExportHelper.exportSingleBookingInvoicePdf(context, booking)
        assertTrue(bookingPdfResult.isSuccess)
        val bookingPdfFile = bookingPdfResult.getOrThrow()
        assertTrue(bookingPdfFile.exists() && bookingPdfFile.length() > 100L)
        assertTrue(String(bookingPdfFile.readBytes().take(4).toByteArray()).startsWith("%PDF"))

        val tx = Transaction(
            id = "TXN-ROADMAP-99",
            walletId = "WLT-YE-77",
            userId = "u_77",
            amount = 35000.0,
            balanceAfter = 95000.0,
            type = TransactionType.DEPOSIT.name,
            status = TransactionStatus.COMPLETED.name,
            note = "شحن رصيد تجربة",
            currency = "YER",
            paymentMethod = "KURAINI"
        )
        val txPdfResult = BookingExportHelper.exportWalletTransactionPdf(context, tx)
        assertTrue(txPdfResult.isSuccess)
        val txPdfFile = txPdfResult.getOrThrow()
        assertTrue(txPdfFile.exists() && txPdfFile.length() > 100L)
        assertTrue(String(txPdfFile.readBytes().take(4).toByteArray()).startsWith("%PDF"))
    }

    @Test
    fun `yemen services home widget updates remote views without throwing and tier detection works`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        YemenServicesWidgetProvider.updateAppWidget(
            context = context,
            appWidgetManager = AppWidgetManager.getInstance(context),
            appWidgetId = 1
        )

        assertTrue(isDiamondCrownTier(4.9f, 10, isVip = true))
        assertTrue(isDiamondCrownTier(4.9f, 6, isVip = false))
        assertFalse(isDiamondCrownTier(4.2f, 1, isVip = false))
    }
}

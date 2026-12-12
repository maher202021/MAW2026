package com.serviseyem.roadmap

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.data.BookingEntity
import com.serviseyem.data.models.ChatLocationParser
import com.serviseyem.data.models.Transaction
import com.serviseyem.data.models.TransactionStatus
import com.serviseyem.data.models.TransactionType
import com.serviseyem.navigation.OfflineMapLifecycleManager
import com.serviseyem.ui.components.isDiamondCrownTier
import com.serviseyem.ui.dialogs.DailyChallengeManager
import com.serviseyem.utils.BookingExportHelper
import com.serviseyem.utils.OfflinePaymentVoucherManager
import com.serviseyem.utils.BuiltInThemeRegistry
import com.serviseyem.utils.QrMatrixEncoder
import com.serviseyem.utils.resolveThemePalette
import com.serviseyem.widget.YemenServicesWidgetProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `resolveThemePalette supports built-in themes and royal_burgundy_gold default`() {
        val defaultSettings = AdminSettingsEntity() // defaults to royal_burgundy_gold
        val defaultPalette = resolveThemePalette(defaultSettings)
        assertEquals("royal_burgundy_gold", defaultPalette.activeId)
        assertEquals(Color(0xFFE5B769), defaultPalette.primary)
        assertEquals(Color(0xFF2B0410), defaultPalette.background)
        assertTrue(defaultPalette.isDark)

        val emeraldSettings = AdminSettingsEntity(activeThemeId = "EMERALD_YEMEN")
        val emeraldPalette = resolveThemePalette(emeraldSettings)
        assertEquals("EMERALD_YEMEN", emeraldPalette.activeId)
        assertEquals(Color(0xFF10B981), emeraldPalette.primary)
        assertEquals(Color(0xFF061812), emeraldPalette.background)
        assertTrue(emeraldPalette.isDark)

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

        // Built-in themes registry includes all 28 themes
        assertEquals(28, BuiltInThemeRegistry.size)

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

    @Test
    fun `chat location parser parses valid coordinates and rejects zero or invalid payloads`() {
        val geo = ChatLocationParser.parseCoordinates("geo:15.369400,44.191000")
        assertEquals(15.3694, geo!!.first, 0.0001)
        assertEquals(44.1910, geo.second, 0.0001)

        val mapsUrl = ChatLocationParser.parseCoordinates("https://maps.google.com/?q=12.7855,45.0187")
        assertEquals(12.7855, mapsUrl!!.first, 0.0001)
        assertEquals(45.0187, mapsUrl.second, 0.0001)

        val rawPair = ChatLocationParser.parseCoordinates("14.5425, 49.1242")
        assertEquals(14.5425, rawPair!!.first, 0.0001)
        assertEquals(49.1242, rawPair.second, 0.0001)

        assertNull(ChatLocationParser.parseCoordinates("geo:0.0000,0.0000"))
        assertNull(ChatLocationParser.parseCoordinates("95.1234,44.1910"))
        assertNull(ChatLocationParser.parseCoordinates("not a coordinate"))
        assertEquals("geo:15.369400,44.191000", ChatLocationParser.formatGeoUri(15.3694, 44.1910))
    }

    @Test
    fun `offline map lifecycle manager rejects zero-byte archive and accepts valid tiles archive`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val valhallaDir = File(context.filesDir, OfflineMapLifecycleManager.VALHALLA_DIR).apply { mkdirs() }
        val marker = File(valhallaDir, OfflineMapLifecycleManager.MARKER_FILE)
        val archive = File(valhallaDir, OfflineMapLifecycleManager.TILES_ARCHIVE)

        // 0-byte archive + marker must NOT report offline data available
        marker.writeText("FALLBACK_LOCAL_STORED")
        archive.writeBytes(ByteArray(0))
        val manager = OfflineMapLifecycleManager.getInstance(context)
        assertFalse(manager.isOfflineDataAvailable())

        // Archive larger than MIN_VALID_ARCHIVE_BYTES + marker MUST report available
        archive.writeBytes(ByteArray(2048) { 1 })
        assertTrue(manager.isOfflineDataAvailable())

        // Cleanup
        archive.delete()
        marker.delete()
    }

    @Test
    fun `agora voice manager fails closed with error when app id or token is missing and does not spoof active call`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val voiceManager = com.serviseyem.utils.AgoraVoiceManager(context)

        // Starting call with empty token or unconfigured ID must enter ERROR state and set informative Arabic error message
        voiceManager.startCall(
            callerUid = "user_123",
            providerId = "provider_456",
            rtcToken = ""
        )
        assertEquals(com.serviseyem.utils.CallState.ERROR, voiceManager.callState.value)
        assertTrue(voiceManager.errorMessage.value?.isNotBlank() == true)

        voiceManager.destroy()
        assertEquals(com.serviseyem.utils.CallState.ENDED, voiceManager.callState.value)
    }

    @Test
    fun `chat crypto manager round trip encryption and decryption with room key succeeds across devices`() {
        val testMessage = "السلام عليكم ورحمة الله، أريد طلب صيانة طاقة شمسية في صنعاء"
        val roomKey = "channel_user123_prov456"

        val encrypted = com.serviseyem.utils.ChatCryptoManager.encrypt(testMessage, roomKey = roomKey)
        assertTrue(encrypted.startsWith("enc::gcm2:"))

        val decrypted = com.serviseyem.utils.ChatCryptoManager.decrypt(encrypted, roomKey = roomKey)
        assertEquals(testMessage, decrypted)

        // ChatMessage model getDecryptedMessage helper correctly decrypts
        val chatMsg = com.serviseyem.data.models.ChatMessage(
            id = "msg_001",
            channelId = roomKey,
            senderId = "user123",
            message = encrypted
        )
        assertEquals(testMessage, chatMsg.getDecryptedMessage())
    }

    @Test
    fun `navigation routing mirror endpoints are valid https urls`() {
        assertTrue(com.serviseyem.utils.NavConfig.ROUTING_PRIMARY_URL.startsWith("https://"))
        assertTrue(com.serviseyem.utils.NavConfig.ROUTING_FALLBACK_URL.startsWith("https://"))
    }

    @Test
    fun `chat smart suggestions and reply quote decrypt encrypted messages cleanly`() {
        val roomKey = "channel_test_99"
        val encryptedBody = com.serviseyem.utils.ChatCryptoManager.encrypt("كم سعر التركيب الكامل؟", roomKey = roomKey)
        val encryptedReply = com.serviseyem.utils.ChatCryptoManager.encrypt("العرض السابق", roomKey = roomKey)
        val chatMsg = com.serviseyem.data.models.ChatMessage(
            id = "msg_enc_02",
            channelId = roomKey,
            senderId = "client_1",
            message = encryptedBody,
            replyToText = encryptedReply
        )

        assertEquals("العرض السابق", chatMsg.getDecryptedReplyToText())
        val suggestions = com.serviseyem.ui.screens.chat.managers.ChatSmartSuggestionsEngine.generateSuggestions(
            lastMessage = chatMsg,
            isLastMessageMine = false,
            relatedEntityType = "PROVIDER"
        )
        assertTrue(suggestions.any { it.contains("الفحص") || it.contains("السعر") })
    }

    @Test
    fun `default map opens on high-res satellite and reference overlays do not poison osm bucket`() {
        val defaultSettings = AdminSettingsEntity()
        assertEquals("esri_clarity", defaultSettings.defaultMapBaseLayer)

        assertTrue(com.serviseyem.utils.OfflineTileInterceptor.CACHE_VERSION >= 4)
        assertEquals(
            "sat",
            com.serviseyem.utils.OfflineTileInterceptor.layerBucket(
                "clarity.maptiles.arcgis.com",
                "/arcgis/rest/services/World_Imagery/MapServer/tile/14/7481/10199"
            )
        )
        assertEquals(
            "esri_roads",
            com.serviseyem.utils.OfflineTileInterceptor.layerBucket(
                "services.arcgisonline.com",
                "/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/14/7481/10199"
            )
        )
        assertEquals(
            "esri_labels",
            com.serviseyem.utils.OfflineTileInterceptor.layerBucket(
                "services.arcgisonline.com",
                "/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/14/7481/10199"
            )
        )
        assertEquals(
            "osm",
            com.serviseyem.utils.OfflineTileInterceptor.layerBucket(
                "tile.openstreetmap.org",
                "/14/10199/7481.png"
            )
        )
        assertEquals(
            "topo",
            com.serviseyem.utils.OfflineTileInterceptor.layerBucket(
                "a.tile.opentopomap.org",
                "/14/10199/7481.png"
            )
        )
    }
}

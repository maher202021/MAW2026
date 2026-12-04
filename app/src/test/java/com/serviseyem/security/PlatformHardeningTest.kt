package com.serviseyem.security

import android.content.Context
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.serviseyem.data.AdminSettingsEntity
import com.serviseyem.utils.BuiltInThemeRegistry
import com.serviseyem.utils.OfflinePaymentVoucherManager
import com.serviseyem.utils.SecurityCryptoUtils
import com.serviseyem.utils.WalletManager
import com.serviseyem.utils.resolveThemePalette
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlatformHardeningTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("yemen_offline_vouchers_enc", Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    @Test
    fun `offline voucher creation seals payload and enforces pin and single redemption`() {
        val invalidAmount = OfflinePaymentVoucherManager.createOfflineVoucher(
            context = context,
            senderId = "user_1",
            senderName = "Test Sender",
            amount = 0.0,
            currency = "YER",
            pin = "4321"
        )
        assertTrue(invalidAmount.isFailure)

        val shortPin = OfflinePaymentVoucherManager.createOfflineVoucher(
            context = context,
            senderId = "user_1",
            senderName = "Test Sender",
            amount = 1500.0,
            currency = "YER",
            pin = "12"
        )
        assertTrue(shortPin.isFailure)

        val created = OfflinePaymentVoucherManager.createOfflineVoucher(
            context = context,
            senderId = "user_1",
            senderName = "Test Sender",
            amount = 2500.0,
            currency = "YER",
            pin = "9876"
        )
        assertTrue(created.isSuccess)
        val voucher = created.getOrThrow()
        assertTrue(voucher.nonce.isNotBlank())
        assertTrue(voucher.deviceSeal.isNotBlank())
        assertEquals("ISSUED", voucher.status)

        val sigModifiedAmount = OfflinePaymentVoucherManager.computeSignature(
            voucherId = voucher.voucherId,
            senderId = voucher.senderId,
            amount = 99999.0,
            currency = voucher.currency,
            createdAt = voucher.createdAt,
            pinDigest = voucher.pinDigest,
            nonce = voucher.nonce
        )
        assertNotEquals(voucher.signature, sigModifiedAmount)

        val wrongPin = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
            context = context,
            voucherId = voucher.voucherId,
            enteredPin = "0000"
        )
        assertTrue(wrongPin.isFailure)
        assertTrue(wrongPin.exceptionOrNull() is SecurityException)

        val redeemed = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
            context = context,
            voucherId = voucher.voucherId,
            enteredPin = "9876"
        )
        assertTrue(redeemed.isSuccess)
        val redeemedVoucher = redeemed.getOrThrow()
        assertEquals("REDEEMED_LOCAL", redeemedVoucher.status)
        assertTrue(redeemedVoucher.redeemedAt > 0L)

        val duplicate = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
            context = context,
            voucherId = voucher.voucherId,
            enteredPin = "9876"
        )
        assertTrue(duplicate.isFailure)
        assertTrue(duplicate.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `offline voucher rejects locally tampered json payload with SecurityException`() {
        val voucher = OfflinePaymentVoucherManager.createOfflineVoucher(
            context = context,
            senderId = "user_2",
            senderName = "Tamper Check",
            amount = 1000.0,
            currency = "YER",
            pin = "5544"
        ).getOrThrow()

        val prefs = context.getSharedPreferences("yemen_offline_vouchers_enc", Context.MODE_PRIVATE)
        val rawJson = prefs.getString("vouchers_list_json", null)
        if (!rawJson.isNullOrBlank()) {
            val tamperedJson = rawJson.replace("1000.0", "9000.0")
            assertNotEquals(rawJson, tamperedJson)
            prefs.edit().putString("vouchers_list_json", tamperedJson).apply()

            val result = OfflinePaymentVoucherManager.verifyAndRedeemOfflineVoucher(
                context = context,
                voucherId = voucher.voucherId,
                enteredPin = "5544"
            )
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is SecurityException)
        }
    }

    @Test
    fun `wallet manager authorization capture and release validate arguments before firestore`() = runBlocking {
        val walletManager = WalletManager()

        assertTrue(walletManager.authorizeAmount("", 500.0, "YER", "ORD-1").isFailure)
        assertTrue(walletManager.authorizeAmount("wallet_u1", 500.0, "YER", "").isFailure)
        assertTrue(walletManager.authorizeAmount("wallet_u1", 0.0, "YER", "ORD-1").isFailure)
        assertTrue(walletManager.authorizeAmount("wallet_u1", -100.0, "YER", "ORD-1").isFailure)
        assertTrue(walletManager.authorizeAmount("wallet_u1", Double.NaN, "YER", "ORD-1").isFailure)
        assertTrue(walletManager.authorizeAmount("wallet_u1", 10.5, "YER", "ORD-1").isFailure)

        assertTrue(walletManager.captureAmount("", "HOLD-1", "wallet_p1", 100.0, "YER").isFailure)
        assertTrue(walletManager.captureAmount("wallet_u1", "", "wallet_p1", 100.0, "YER").isFailure)
        assertTrue(walletManager.captureAmount("wallet_u1", "HOLD-1", "", 100.0, "YER").isFailure)
        assertTrue(walletManager.captureAmount("wallet_u1", "HOLD-1", "wallet_p1", 0.0, "YER").isFailure)
        assertTrue(walletManager.captureAmount("wallet_u1", "HOLD-1", "wallet_p1", 12.75, "YER").isFailure)

        assertTrue(walletManager.releaseAmount("", "HOLD-1", 100.0, "YER").isFailure)
        assertTrue(walletManager.releaseAmount("wallet_u1", "", 100.0, "YER").isFailure)
        assertTrue(walletManager.releaseAmount("wallet_u1", "HOLD-1", 0.0, "YER").isFailure)
        assertTrue(walletManager.releaseAmount("wallet_u1", "HOLD-1", 15.5, "YER").isFailure)
    }

    @Test
    fun `crypto utils round trip local and cross device gcm with unique random ivs`() {
        val secret = "بيانات سرية للاختبار Yemen#2026"
        val enc1 = SecurityCryptoUtils.encrypt(secret)
        val enc2 = SecurityCryptoUtils.encrypt(secret)

        assertTrue(enc1.startsWith("gcm:"))
        assertTrue(enc2.startsWith("gcm:"))
        assertNotEquals(enc1, enc2)
        assertEquals(secret, SecurityCryptoUtils.decrypt(enc1))
        assertEquals(secret, SecurityCryptoUtils.decrypt(enc2))

        val cross1 = SecurityCryptoUtils.encryptCrossDevice(secret)
        val cross2 = SecurityCryptoUtils.encryptCrossDevice(secret)
        assertTrue(cross1.startsWith("gcm:"))
        assertTrue(cross2.startsWith("gcm:"))
        assertNotEquals(cross1, cross2)
        assertEquals(secret, SecurityCryptoUtils.decryptCrossDevice(cross1))
        assertEquals(secret, SecurityCryptoUtils.decryptCrossDevice(cross2))
        assertEquals("", SecurityCryptoUtils.decryptCrossDevice("gcm:invalid"))
    }

    @Test
    fun `resolveThemePalette builds readable light and dark palettes across built in themes`() {
        val lightPalette = resolveThemePalette(AdminSettingsEntity(activeThemeId = "sage_olive"))
        assertFalse(lightPalette.isDark)
        assertTrue(lightPalette.background.luminance() > lightPalette.textPrimary.luminance())

        val darkPalette = resolveThemePalette(AdminSettingsEntity(activeThemeId = "royal_navy_gold"))
        assertTrue(darkPalette.isDark)
        assertTrue(darkPalette.textPrimary.luminance() > darkPalette.background.luminance())

        BuiltInThemeRegistry.forEach { spec ->
            val palette = resolveThemePalette(AdminSettingsEntity(activeThemeId = spec.id))
            val fgLum = palette.textPrimary.luminance()
            val bgLum = palette.background.luminance()
            assertTrue(
                "Expected high text contrast for ${spec.id}",
                kotlin.math.abs(fgLum - bgLum) > 0.30f
            )
        }
    }
}

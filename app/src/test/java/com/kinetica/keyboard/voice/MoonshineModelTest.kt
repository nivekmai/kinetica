package com.kinetica.keyboard.voice

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class MoonshineModelTest {
    private val bytes = "known model bytes".toByteArray()
    private val asset = MoonshineModel.Asset("test.ort", bytes.size.toLong(),
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
    @Test fun verifiedCopyPreservesBytes() {
        val output = ByteArrayOutputStream()
        MoonshineModel.copyVerified(ByteArrayInputStream(bytes), output, asset)
        assertArrayEquals(bytes, output.toByteArray())
    }
    @Test fun truncatedOversizedAndCorruptDownloadsAreRejected() {
        for (bad in listOf(bytes.dropLast(1).toByteArray(), bytes + 0, bytes.reversedArray())) {
            assertThrows(IllegalStateException::class.java) {
                MoonshineModel.copyVerified(ByteArrayInputStream(bad), ByteArrayOutputStream(), asset)
            }
        }
    }
    @Test fun cancelledVerificationCannotInstallModel() {
        assertThrows(IllegalStateException::class.java) {
            MoonshineModel.copyVerified(ByteArrayInputStream(bytes), ByteArrayOutputStream(), asset) { true }
        }
    }
    @Test fun englishOnlyModelDoesNotClaimVietnameseSupport() {
        assertTrue(MoonshineModel.supports("en-US"))
        assertTrue(MoonshineModel.supports("en_GB"))
        assertFalse(MoonshineModel.supports("vi-VN"))
    }
}

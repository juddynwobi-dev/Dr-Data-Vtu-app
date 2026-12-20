package com.example

import com.example.core.PhoneUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun normalizeAndDetectNigerianPhones() {
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("+234 803 123 4567"))
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("+23408031234567"))
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("0023408031234567"))
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("002348031234567"))
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("23408031234567"))
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("2348031234567"))
        assertEquals("08031234567", PhoneUtils.normalizeNigerianPhone("8031234567"))

        assertEquals("MTN", PhoneUtils.detectNetworkFromPhone("07025070367"))
        assertEquals("MTN", PhoneUtils.detectNetworkFromPhone("+2347026123456"))
        assertEquals("Airtel", PhoneUtils.detectNetworkFromPhone("08021234567"))
        assertEquals("GLO", PhoneUtils.detectNetworkFromPhone("08051234567"))
        assertEquals("9mobile", PhoneUtils.detectNetworkFromPhone("08091234567"))
        assertTrue(PhoneUtils.isValidNigerianPhone("+234 (702) 507-0367"))
    }
}

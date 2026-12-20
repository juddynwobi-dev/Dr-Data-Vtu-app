package com.example

import com.example.data.remote.EdgeFunctions
import com.example.data.remote.SupabaseService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualAccountParserTest {

    @Test
    fun edgeFunctionPathsMatchExactSupabaseNames() {
        assertEquals("/functions/v1/Create-Dynamic-Account", EdgeFunctions.CREATE_DYNAMIC_ACCOUNT)
        assertEquals("/functions/v1/Create-Permanent-Account", EdgeFunctions.CREATE_PERMANENT_ACCOUNT)
        assertEquals("/functions/v1/delete-user-account", EdgeFunctions.DELETE_USER_ACCOUNT)
        assertEquals("/functions/v1/Flutterwave--webhook", EdgeFunctions.FLUTTERWAVE_WEBHOOK)
        assertEquals("/functions/v1/Generate-api-key", EdgeFunctions.GENERATE_API_KEY)
        assertEquals("/functions/v1/Gsubz-VTU-Services", EdgeFunctions.GSUBZ_VTU_SERVICES)
    }

    @Test
    fun parsesFlatDynamicAccountJson() {
        val raw = """
            {"bank_name":"Wema Bank","account_number":"0123456789","account_name":"Dr Data / Ada","expires_at":"2026-12-20 17:00"}
        """.trimIndent()
        val parsed = SupabaseService.parseVirtualAccountResponse(raw, "Fallback", isDynamic = true)
        assertEquals("Flutterwave MFB", parsed.bankName)
        assertEquals("0123456789", parsed.accountNumber)
        assertEquals("Wallet topup", parsed.accountName)
        assertEquals("2026-12-20 17:00", parsed.expiresAt)
        assertNull(parsed.errorMessage)
    }

    @Test
    fun parsesNestedFlutterwaveStyleDataJson() {
        val raw = """
            {"status":"success","message":"Account generated","data":{"bank":"Sterling Bank","accountNumber":"9876543210","accountName":"Dr Data Checkout"}}
        """.trimIndent()
        val parsed = SupabaseService.parseVirtualAccountResponse(raw, "Fallback", isDynamic = false)
        assertEquals("Sterling Bank", parsed.bankName)
        assertEquals("9876543210", parsed.accountNumber)
        assertEquals("Dr Data Checkout", parsed.accountName)
        assertNull(parsed.errorMessage)
    }

    @Test
    fun parsesVirtualAccountWrapperObject() {
        val raw = """
            {"virtual_account":{"bank_name":"Moniepoint MFB","nuban":"5566778899"}}
        """.trimIndent()
        val parsed = SupabaseService.parseVirtualAccountResponse(raw, "Dr Data / User", isDynamic = false)
        assertEquals("Moniepoint MFB", parsed.bankName)
        assertEquals("5566778899", parsed.accountNumber)
        assertEquals("Dr Data / User", parsed.accountName)
        assertNull(parsed.errorMessage)
    }

    @Test
    fun surfacesExplicitServerError() {
        val raw = """{"error":"email and amount are required"}"""
        val parsed = SupabaseService.parseVirtualAccountResponse(raw, "Fallback", isDynamic = true)
        assertEquals("", parsed.accountNumber)
        assertEquals("email and amount are required", parsed.errorMessage)
    }

    @Test
    fun surfacesFailedStatusMessage() {
        val raw = """{"status":"error","message":"NIN is required to create permanent account"}"""
        val parsed = SupabaseService.parseVirtualAccountResponse(raw, "Fallback", isDynamic = false)
        assertEquals("", parsed.accountNumber)
        assertEquals("NIN is required to create permanent account", parsed.errorMessage)
    }

    @Test
    fun handlesMissingAccountNumberWithoutFaking() {
        val raw = """{"status":"success","message":"Pending verification"}"""
        val parsed = SupabaseService.parseVirtualAccountResponse(raw, "Fallback", isDynamic = false)
        assertEquals("", parsed.accountNumber)
        assertTrue(parsed.errorMessage!!.contains("Pending verification"))
    }
}

package com.example.hp.findyou.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneTest {
    @Test
    fun acceptsFormattedNumbersAndPreservesDialingPrefix() {
        mapOf(
            " 138 0013 8000 " to "13800138000",
            "＋８６　１３８－００１３－８０００" to "+8613800138000",
            "（010）8888-6666" to "01088886666",
            "0755-8888-6666" to "075588886666",
            "+86 21 8888 6666" to "+862188886666",
            "+1 (415) 555-0101" to "+14155550101",
            "+44\u00a020\u202f7946 0018" to "+442079460018",
            "+1234567" to "+1234567",
            "+123456789012345" to "+123456789012345",
        ).forEach { (input, expected) ->
            assertEquals(expected, normalizePhone(input))
            assertEquals(expected, normalizePhone(expected))
        }
    }

    @Test
    fun rejectsMalformedNumbersDialCommandsAndMultipleInputs() {
        listOf(
            "", "   ", "110", "12012345678", "1380013800", "138001380000",
            "+861380013800", "+8601088886666", "01012345", "+012345678",
            "+123456", "+1234567890123456", "++14155550101", "138+00138000",
            "(13800138000", "138()00138000", "138--00138000", "13800138000-",
            "tel:13800138000", "13800138000#", "*13800138000", "13800138000;123",
            "13800138000,123", "13800\n138000", "13800138000 13900139000",
        ).forEach { assertNull(it, normalizePhone(it)) }
    }
}

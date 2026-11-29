package com.dragon.reminder

import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.WhatsApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClientToolsTest {

    @Test
    fun egyptianLocalNumber() {
        assertEquals("201001234567", WhatsApp.normalize("0100 123 4567"))
    }

    @Test
    fun internationalPlusNumber() {
        assertEquals("966501234567", WhatsApp.normalize("+966 50 123 4567"))
    }

    @Test
    fun doubleZeroPrefix() {
        assertEquals("971501234567", WhatsApp.normalize("00971501234567"))
    }

    @Test
    fun arabicDigits() {
        assertEquals("201001234567", WhatsApp.normalize("٠١٠٠١٢٣٤٥٦٧"))
    }

    @Test
    fun tooShortIsNull() {
        assertNull(WhatsApp.normalize("123"))
        assertNull(WhatsApp.normalize(null))
    }

    @Test
    fun templateFilling() {
        val text = WhatsApp.fill("مرحباً {الاسم}، المبلغ {المبلغ} يوم {التاريخ}", "أحمد", 1500.0, "الأحد", "5:00 م")
        assertEquals("مرحباً أحمد، المبلغ 1,500 ج.م يوم الأحد", text)
    }

    @Test
    fun moneyParse() {
        assertEquals(1500.0, Money.parse("1,500"))
        assertEquals(1500.0, Money.parse("١٥٠٠"))
        assertEquals(250.5, Money.parse("250.5"))
        assertNull(Money.parse(""))
        assertNull(Money.parse("abc"))
    }

    @Test
    fun moneyFormat() {
        assertEquals("2,750.5 ج.م", Money.format(2750.5))
        assertEquals("100 ج.م", Money.format(100.0))
    }
}

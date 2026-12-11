package com.peykich.himitsu.shared

import com.peykich.himitsu.shared.CallerCheck.UNKNOWN_UID
import com.peykich.himitsu.shared.CallerCheck.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallerCheckTest {
    private val own = "com.peykich.himitsu"
    // 箱（ユーザー10）での自分の UID と、個人側（ユーザー0）での同じアプリの UID
    private val boxUid = 10 * 100_000 + 10_234
    private val personalUid = 10_234

    @Test
    fun allowsSelfFromPersonalProfile() {
        assertEquals(Verdict.Allowed, CallerCheck.verify(own, boxUid, own, personalUid))
    }

    @Test
    fun allowsWhenUidUnknown() {
        assertEquals(Verdict.Allowed, CallerCheck.verify(own, boxUid, own, UNKNOWN_UID))
    }

    @Test
    fun deniesOtherPackage() {
        assertTrue(CallerCheck.verify(own, boxUid, "com.evil.app", personalUid) is Verdict.Denied)
    }

    @Test
    fun deniesMissingPackage() {
        assertTrue(CallerCheck.verify(own, boxUid, null, personalUid) is Verdict.Denied)
    }

    @Test
    fun deniesDifferentAppId() {
        assertTrue(CallerCheck.verify(own, boxUid, own, 10_999) is Verdict.Denied)
    }

    @Test
    fun appIdIgnoresUser() {
        assertEquals(10_234, CallerCheck.appId(boxUid))
        assertEquals(10_234, CallerCheck.appId(personalUid))
    }
}

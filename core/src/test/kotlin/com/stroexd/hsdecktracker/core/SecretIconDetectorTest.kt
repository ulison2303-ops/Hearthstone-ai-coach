package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.vision.SecretIconDetector
import com.stroexd.hsdecktracker.core.vision.SecretPresenceFilter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SecretIconDetectorTest {
    private val none = intArrayOf(0x000000,0x000000)
    private val one = intArrayOf(0xffffff,0xffffff)
    private val calibration = SecretIconDetector.Calibration(
        listOf(SecretIconDetector.Template(0,none),SecretIconDetector.Template(1,one)), .15, .1
    )
    @Test fun recognizesCalibratedSamplesOnly() {
        assertNull(SecretIconDetector.detect(one,null))
        assertEquals(0,SecretIconDetector.detect(none,calibration))
        assertEquals(1,SecretIconDetector.detect(one,calibration))
        assertNull(SecretIconDetector.detect(intArrayOf(0x808080,0x808080),calibration))
    }
    @Test fun requiresFreshAgreementAndHidesImmediately() {
        val filter=SecretPresenceFilter()
        assertNull(filter.update(1))
        assertEquals(1,filter.update(1))
        assertNull(filter.update(null))
        assertNull(filter.update(1))
        assertEquals(1,filter.update(1))
        assertEquals(0,filter.update(0))
        assertNull(filter.update(1))
        filter.reset()
        assertNull(filter.update(1))
    }
}

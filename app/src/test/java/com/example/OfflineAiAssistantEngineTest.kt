package com.example

import com.example.ai.OfflineAiAssistantEngine
import com.example.data.BatterySnapshot
import com.example.data.RamSnapshot
import com.example.data.StorageSnapshot
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAiAssistantEngineTest {

    private val engine = OfflineAiAssistantEngine()
    private val sampleStorage = StorageSnapshot(
        totalBytes = 128L * 1024L * 1024L * 1024L,
        freeBytes = 42L * 1024L * 1024L * 1024L,
        usedBytes = 86L * 1024L * 1024L * 1024L
    )
    private val sampleRam = RamSnapshot(
        totalRamBytes = 8L * 1024L * 1024L * 1024L,
        availableRamBytes = 3L * 1024L * 1024L * 1024L,
        usedRamBytes = 5L * 1024L * 1024L * 1024L
    )
    private val sampleBattery = BatterySnapshot(
        levelPercent = 82,
        temperatureCelsius = 33.4f,
        voltageMv = 4120
    )

    @Test
    fun creatorIdentity_alwaysReturnsAzmainKhan() {
        val reply = engine.generateReply(
            userInput = "Who created One Find Clear?",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue(reply.contains("One Find Clear was created by Azmain Khan."))
    }

    @Test
    fun mathAndUnitConversion_evaluateAccuratelyOffline() {
        val mathReply = engine.generateReply(
            userInput = "245 * 18 + sqrt(144)",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue("Expected 4422 in $mathReply", mathReply.contains("4422"))

        val pctReply = engine.generateReply(
            userInput = "20% of 500",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue("Expected 100 in $pctReply", pctReply.contains("100"))

        val unitReply = engine.generateReply(
            userInput = "2048 MB to GB",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue("Expected 2 GB in $unitReply", unitReply.contains("2 GB"))
    }

    @Test
    fun translationAndContextFollowUp_workOffline() {
        val transReply = engine.generateReply(
            userInput = "Translate to Bengali: Technology",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue(transReply.contains("প্রযুক্তি"))

        val topicReply = engine.generateReply(
            userInput = "What is technology?",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue(topicReply.contains("Technology"))

        val followUp = engine.generateReply(
            userInput = "Tell me more",
            storage = sampleStorage,
            ram = sampleRam,
            battery = sampleBattery,
            installedApps = emptyList()
        )
        assertTrue(followUp.isNotBlank())
    }
}

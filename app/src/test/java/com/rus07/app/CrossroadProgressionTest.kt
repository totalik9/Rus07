package com.rus07.app

import com.rus07.app.data.CrossroadProgression
import com.rus07.app.data.ProgressBackupPayload
import com.rus07.app.data.model.CefrLevel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossroadProgressionTest {

    @Test
    fun freshLearnerHasOnlyA1UnlockedAndCanChallengeFirstCrossroadImmediately() {
        val passed = emptyMap<String, Int>()
        assertTrue(CrossroadProgression.isLevelUnlocked(CefrLevel.A1, passed))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.A2, passed))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.B1, passed))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.B2, passed))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.C1, passed))
        assertEquals(CefrLevel.A1, CrossroadProgression.highestUnlockedLevel(passed))

        assertTrue(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.A1_TO_A2, passed))
        assertFalse(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.A2_TO_B1, passed))
        assertFalse(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.B1_TO_B2, passed))
        assertFalse(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.B2_TO_C1, passed))
        assertFalse(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.C1_MASTERY, passed))
        assertEquals(CrossroadProgression.A1_TO_A2, CrossroadProgression.nextRequiredCrossroadId(passed))
        assertEquals(
            listOf(
                CrossroadProgression.A1_TO_A2,
                CrossroadProgression.A2_TO_B1,
                CrossroadProgression.B1_TO_B2,
                CrossroadProgression.B2_TO_C1
            ),
            CrossroadProgression.missingCrossroadsForLevel(CefrLevel.C1, passed)
        )
    }

    @Test
    fun sequentialCrossroadsUnlockLevelsOneByOne() {
        val step1 = mapOf(CrossroadProgression.A1_TO_A2 to 83)
        assertTrue(CrossroadProgression.isLevelUnlocked(CefrLevel.A2, step1))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.B1, step1))
        assertEquals(CefrLevel.A2, CrossroadProgression.highestUnlockedLevel(step1))
        assertTrue(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.A2_TO_B1, step1))
        assertFalse(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.B1_TO_B2, step1))

        val step2 = step1 + (CrossroadProgression.A2_TO_B1 to 92)
        assertTrue(CrossroadProgression.isLevelUnlocked(CefrLevel.B1, step2))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.B2, step2))

        val step3 = step2 + (CrossroadProgression.B1_TO_B2 to 83)
        assertTrue(CrossroadProgression.isLevelUnlocked(CefrLevel.B2, step3))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.C1, step3))

        val step4 = step3 + (CrossroadProgression.B2_TO_C1 to 100)
        assertTrue(CrossroadProgression.isLevelUnlocked(CefrLevel.C1, step4))
        assertEquals(CefrLevel.C1, CrossroadProgression.highestUnlockedLevel(step4))
        assertTrue(CrossroadProgression.isCrossroadAttemptable(CrossroadProgression.C1_MASTERY, step4))

        val step5 = step4 + (CrossroadProgression.C1_MASTERY to 92)
        assertNull(CrossroadProgression.nextRequiredCrossroadId(step5))
    }

    @Test
    fun outOfOrderCrossroadDoesNotBypassMissingLowerGates() {
        val skipped = mapOf(CrossroadProgression.B2_TO_C1 to 100)
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.C1, skipped))
        assertFalse(CrossroadProgression.isLevelUnlocked(CefrLevel.A2, skipped))
        assertEquals(CefrLevel.A1, CrossroadProgression.highestUnlockedLevel(skipped))
        assertEquals(CrossroadProgression.A1_TO_A2, CrossroadProgression.nextRequiredCrossroadId(skipped))
    }

    @Test
    fun backupPayloadRoundTripsAndRemainsBackwardsCompatible() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacyV2 = """{"version":2,"masteredPhrases":["Привет!"],"passedExams":{"A1":88}}"""
        val decodedLegacy = json.decodeFromString(ProgressBackupPayload.serializer(), legacyV2)
        assertTrue(decodedLegacy.passedCrossroads.isEmpty())

        val v3 = ProgressBackupPayload(
            passedCrossroads = mapOf(CrossroadProgression.A1_TO_A2 to 92, CrossroadProgression.A2_TO_B1 to 83)
        )
        val encoded = json.encodeToString(ProgressBackupPayload.serializer(), v3)
        val decoded = json.decodeFromString(ProgressBackupPayload.serializer(), encoded)
        assertEquals(v3.passedCrossroads, decoded.passedCrossroads)
    }
}

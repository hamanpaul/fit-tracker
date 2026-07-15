package com.hamanpaul.healthintegrator.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.session.Locations
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingPrefsTest {
    private val prefs = TrainingPrefs(ApplicationProvider.getApplicationContext())
    private var originalLibraryVersion = 0

    @Before fun resetBefore() = runBlocking {
        originalLibraryVersion = prefs.exerciseLibraryVersion()
        prefs.resetUserPreferences()
    }
    @After fun resetAfter() = runBlocking {
        prefs.resetUserPreferences()
        prefs.setExerciseLibraryVersion(originalLibraryVersion)
    }

    @Test fun bodyweight_and_met_defaults_then_set() = runBlocking {
        assertEquals(5.0, prefs.met(), 0.0)
        prefs.setBodyweightKg(80.0); assertEquals(80.0, prefs.bodyweightKg(), 0.0)
        prefs.setMet(6.0); assertEquals(6.0, prefs.met(), 0.0)
    }

    @Test fun locations_default_then_add() = runBlocking {
        assertTrue(prefs.locations().containsAll(Locations.DEFAULTS))
        prefs.setLocations(Locations.add(prefs.locations(), "公園"))
        assertTrue(prefs.locations().contains("公園"))
    }

    @Test fun exercise_library_version_round_trip() = runBlocking {
        prefs.setExerciseLibraryVersion(2)
        assertEquals(2, prefs.exerciseLibraryVersion())
    }

    @Test fun reset_restores_user_defaults_but_preserves_library_version() = runBlocking {
        prefs.setWeightUnit(WeightUnit.LB)
        prefs.setBodyweightKg(81.5)
        prefs.setMet(7.25)
        prefs.setLocations(listOf("公園", "公司"))
        prefs.setOnlineFullImages(true)
        prefs.setExerciseLibraryVersion(37)

        prefs.resetUserPreferences()

        assertEquals(WeightUnit.KG, prefs.weightUnit())
        assertEquals(0.0, prefs.bodyweightKg(), 0.0)
        assertEquals(5.0, prefs.met(), 0.0)
        assertEquals(Locations.DEFAULTS, prefs.locations())
        assertEquals(false, prefs.onlineFullImages())
        assertEquals(37, prefs.exerciseLibraryVersion())
    }
}
